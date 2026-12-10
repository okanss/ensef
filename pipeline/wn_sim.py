"""Python port of SSTop_WN_Cosine (gov.nist.msi.ssmpi.similarity, author Jaewook Kim), as used in the original
FacebookDev code (SimilarityCalculation.java: stringSim = new SSTop_WN_Cosine()).

getSimilarity(s, t) = cosine( WordNetDef(s), WordNetDef(t) ), where
  WordNetDef(text) = lower( text + ' ' + glosses of every word of generateMultiWordString(text) ), stop words removed;
  glosses: for each part of speech, the WordNet 3.0 base form of the word (first root in sorted order, as JWI's
  WordnetStemmer.getRoots().first()), and for every sense of that lemma the gloss up to the first ';' (definition only);
  cosine: whitespace tokens, term-frequency vectors (simmetrics-style CosineSimilarity2).
WordNet 3.0 is read from wordnet/WordNet-3.0/dict (copied from the original project).
"""
import os
import functools, math, pathlib, re, threading
_LOCK = threading.Lock()   # NLTK's WordNet file reader is not thread-safe
from collections import Counter
import nltk
nltk.data.path.insert(0, os.path.join(os.environ.get('ENSEF_HOME', '.'), 'wordnet'))   # allowed root for NLTK's path checks
from nltk.corpus.reader.wordnet import WordNetCorpusReader

WN = WordNetCorpusReader(str(pathlib.Path(os.environ.get('ENSEF_HOME', '.')) / 'wordnet/WordNet-3.0/dict'), None)
POS = ['n', 'v', 'a', 'r']        # JWI PartOfSpeech.values(): NOUN, VERB, ADJECTIVE, ADVERB
STOP = [' a ', ' the ', ' and ', ' or ', ' in ', ' of ', ' to ', ' that ', ' it ', ' i ', ' you ', ' about ', ' an ', ' are ', ' as ',
        ' at ', ' be ', ' by ', ' for ', ' from ', ' how ', ' is ', ' on ', ' this ', ' was ', ' what ', ' when ', ' where ',
        ' who ', ' will ', ' into ', ' which ', ' with ']

def generate_multiword(s):
    """WordStringUtils.generateMultiWordString: a space before each capital letter, the following character copied as is."""
    out, i = [], 0
    while i < len(s):
        ch = s[i]
        if 'A' <= ch <= 'Z':
            out.append(' ' + ch); i += 1
            if i < len(s): out.append(s[i])
        else:
            out.append(ch)
        i += 1
    return ''.join(out).strip()

def remove_stopwords(t):
    t = re.sub(r"[();\"'.,]", '', t)
    for w in STOP: t = t.replace(w, ' ')       # Java String.replaceAll with a literal: non-overlapping, left to right
    return t

@functools.lru_cache(maxsize=None)
def word_gloss(word):
    parts = []
    w = word.lower()                            # JWI normalises the lookup form to lower case
    for pos in POS:
        roots = sorted(set(WN._morphy(w, pos))) if w else []
        if not roots: continue
        for syn in WN.synsets(roots[0], pos):
            if not any(l.name().lower() == roots[0] for l in syn.lemmas()): continue
            g = syn.definition()
            if ';' in g and g.index(';') > 0: g = g[:g.index(';')]
            parts.append(g + ' ')
    return ''.join(parts)

@functools.lru_cache(maxsize=None)
def wordnet_def(text):
    words = generate_multiword(text).split(' ')
    d = text + ' ' + ''.join(word_gloss(w) for w in words)
    return remove_stopwords(d.lower())

def cosine(a, b):
    ta, tb = a.split(' '), b.split(' ')        # simmetrics TokeniserWhitespace
    ta = [x for x in ta if x]; tb = [x for x in tb if x]
    fa, fb = Counter(ta), Counter(tb)
    common = sum(fa[k] * fb[k] for k in fa.keys() & fb.keys())
    na, nb = sum(v * v for v in fa.values()), sum(v * v for v in fb.values())
    return common / (math.sqrt(na) * math.sqrt(nb)) if na and nb else 0.0

def similarity(s, t):
    with _LOCK:
        return cosine(wordnet_def(s), wordnet_def(t))

if __name__ == '__main__':
    for a, b in [('basketball team', 'BasketballTeam'), ('MUSICIAN/BAND', 'Band'), ('MUSICIAN/BAND', 'MusicalArtist'),
                 ('MOVIE', 'Film'), ('TV SHOW', 'TelevisionShow'), ('MOVIE', 'BasketballTeam'), ('music', 'Song')]:
        print(f'{a!r:22} {b!r:18} {similarity(a, b):.3f}')
