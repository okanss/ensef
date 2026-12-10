"""ENSEF re-run: faithful re-implementation of ConvertUserTable.java (searchDBpediaABOXTBOXSeperated,
freeTextMatch, getTBOX/getABOX) against ONE fixed DBpedia SPARQL endpoint, with ablation switches.

Usage examples
  venv/bin/python -I pipeline/03_ensef.py --input gold/gold_sample_ids.csv --config full
  venv/bin/python -I pipeline/03_ensef.py --input outputs/preferences.csv --config full      # whole dataset (slow)

Configurations (ablations, reviewer R1.c / R3.4)
  full            : exact match + best match (TBox query, then ABox query) + DAKICK (if available) + hierarchy
  dbpedia_only    : as full, but DAKICK disabled
  exact_only      : only exact URI matches (no bif:contains best match)
  no_tbox_abox    : single best-match query without the TBox/ABox split (any entity)
  no_hierarchy    : as full, but no hierarchy retrieval (depth = 0)
  dakick_only     : only the DAKICK full-text match (Table 2 'Only DAKICK')

Output: outputs/runs/ensef_<config>.csv  (pref_id, name, source, predicted_uri, kind, candidates, hit_count, depth, method)
All SPARQL responses are cached in outputs/cache/sparql.sqlite, so re-runs and ablations reuse results.
"""
import argparse, csv, hashlib, json, os, pathlib, re, sqlite3, sys, threading, time, urllib.parse
from concurrent.futures import ThreadPoolExecutor
import requests

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
ENDPOINT = os.environ.get('ENSEF_ENDPOINT', 'https://dbpedia.org/sparql')   # local DBpedia 2016-10: http://localhost:8890/sparql
OUT_SUFFIX = os.environ.get('ENSEF_SUFFIX', '')   # e.g. '_dbp2016' so local-dump results never overwrite public-endpoint results
DAKICK_DB = B / 'outputs/dakick_fts.sqlite'   # full-text index built by 05_dakick_index.py (fti:match replacement)
DAKICK_ENDPOINT = DAKICK_DB.exists()
(B / 'outputs/runs').mkdir(parents=True, exist_ok=True)
(B / 'outputs/cache').mkdir(parents=True, exist_ok=True)
_TL = threading.local()   # one SQLite connection per worker thread
def _cache():
    if not hasattr(_TL, 'c'):
        _TL.c = sqlite3.connect(B / 'outputs/cache/sparql.sqlite', timeout=60)
        _TL.c.execute('CREATE TABLE IF NOT EXISTS c (k TEXT PRIMARY KEY, v TEXT, t REAL)')
    return _TL.c
PAUSE = B / 'logs/.ensef_pause'   # pause: touch this file; resume: delete it (see pipeline/ensef_ctl.sh)
def wait_if_paused():
    while PAUSE.exists(): time.sleep(5)

def sparql(query, endpoint=ENDPOINT, timeout=60, retries=3):
    k = hashlib.sha1((endpoint + query).encode()).hexdigest()
    CACHE = _cache()
    row = CACHE.execute('SELECT v FROM c WHERE k=?', (k,)).fetchone()
    if row: return json.loads(row[0])
    a = 0
    while a < retries:
        try:
            r = requests.get(endpoint, params={'query': query, 'format': 'application/sparql-results+json', 'timeout': 30000},
                             headers={'Accept': 'application/sparql-results+json', 'User-Agent': 'ENSEF-revision/1.0'}, timeout=timeout)
            if r.status_code == 200:
                res = r.json()['results']['bindings']
                CACHE.execute('INSERT OR REPLACE INTO c VALUES (?,?,?)', (k, json.dumps(res), time.time())); CACHE.commit()
                time.sleep(float(os.environ.get('ENSEF_DELAY', '0.2')))   # be polite to the public endpoint
                return res
            time.sleep(2 * (a + 1)); a += 1
        except requests.exceptions.ConnectionError:
            wait_for_endpoint(endpoint)              # endpoint down (connection refused): wait, do not count as an attempt
        except Exception:
            time.sleep(2 * (a + 1)); a += 1
    return None                                    # failure is recorded, never cached

_down_lock = threading.Lock()
def wait_for_endpoint(endpoint):
    """Block while the endpoint refuses connections (checked every 60 s); one worker checks, the others wait on the lock."""
    with _down_lock:
        t0 = time.time()
        while True:
            try:
                requests.get(endpoint, params={'query': 'ASK{?s ?p ?o}'}, timeout=30); break
            except requests.exceptions.ConnectionError:
                if time.time() - t0 < 61: print(time.strftime('%Y-%m-%d %H:%M'), 'endpoint down - waiting', file=sys.stderr, flush=True)
                time.sleep(60)
            except Exception:
                break
        if time.time() - t0 > 61: print(time.strftime('%Y-%m-%d %H:%M'), 'endpoint back - continuing', file=sys.stderr, flush=True)

# ---- normalisation copied from searchDBpediaABOXTBOXSeperated
def normalise(s):
    s = re.sub(r'\s+', '_', s)
    parts = s.split('/')
    if len(parts) > 1: s = parts[-1]
    s = re.sub(r'\s+', '_', s)
    for ch in ['(', ')', '@', '-', '&', '!', '"', '|', ';', '?', '>', '<']:
        s = s.replace(ch, '')
    return s

def iri(s):
    """Escape only the characters that are not allowed in a SPARQL IRI (and %/#), keeping non-ASCII letters as they are.
    DBpedia uses IRIs such as dbr:Goran_Bregović; percent-encoding them (Goran_Bregovi%C4%87) points to a different,
    untyped node. The original Java used the unencoded text too (its URLEncoder.encode() result was discarded)."""
    return ''.join(urllib.parse.quote(ch, safe='') if (ch in ' <>"{}|^`\\%#' or ord(ch) < 32) else ch for ch in s)

def esc(s): return s.replace('\\', '').replace("'", "\\'")

TBOX_Q = """PREFIX owl: <http://www.w3.org/2002/07/owl#> PREFIX rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> PREFIX bif:<bif:>
SELECT ?interest (COUNT(?interest) as ?typeCount) WHERE {{ ?interest ?p ?URI. ?interest rdf:type owl:Class.
FILTER(bif:contains(?URI,"'{t}'") && regex(str(?interest),"^http://dbpedia.org/")). }} GROUP BY ?interest ORDER BY DESC(?typeCount) LIMIT 5"""
ABOX_Q = """PREFIX owl: <http://www.w3.org/2002/07/owl#> PREFIX rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> PREFIX bif:<bif:>
SELECT ?interest (COUNT(?interest) as ?typeCount) WHERE {{ ?interest ?p ?URI. ?interest rdf:type ?class. ?class rdf:type owl:Class.
FILTER(bif:contains(?URI,"'{t}'") && regex(str(?interest),"^http://dbpedia.org/")). }} GROUP BY ?interest ORDER BY DESC(?typeCount) LIMIT 5"""
ANY_Q = """PREFIX bif:<bif:>
SELECT ?interest (COUNT(?interest) as ?typeCount) WHERE {{ ?interest ?p ?URI.
FILTER(bif:contains(?URI,"'{t}'") && regex(str(?interest),"^http://dbpedia.org/")). }} GROUP BY ?interest ORDER BY DESC(?typeCount) LIMIT 5"""
EXACT_Q = """ASK {{ {{ <http://dbpedia.org/ontology/{c}> a <http://www.w3.org/2002/07/owl#Class> }} UNION {{ <http://dbpedia.org/resource/{r}> ?p ?o }} }}"""
EXACT_KIND_Q = """SELECT ?cls ?res WHERE {{ OPTIONAL {{ BIND(<http://dbpedia.org/ontology/{c}> AS ?cls) <http://dbpedia.org/ontology/{c}> a <http://www.w3.org/2002/07/owl#Class> }}
OPTIONAL {{ <http://dbpedia.org/resource/{r}> <http://dbpedia.org/ontology/wikiPageRedirects>* ?res . FILTER NOT EXISTS {{ ?res <http://dbpedia.org/ontology/wikiPageRedirects> ?x }} ?res ?p ?o }} }} LIMIT 1"""
# hierarchy depth (Figure 4 property path): longest rdf:type / rdfs:subClassOf chain, Wikidata excluded
ANC_Q = """SELECT DISTINCT ?o WHERE {{ <{u}> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#type>) ?o .
FILTER(!regex(str(?o),"^http://www.wikidata.org/")) FILTER(isIRI(?o)) }}"""

def parents(u):
    res = sparql(ANC_Q.format(u=u))
    if res is None: raise RuntimeError('anc_query_failed')   # never record a silent depth of 0 when the endpoint fails
    return [b['o']['value'] for b in res if b['o']['value'] != u]

def depth(u, maxd=12):
    """Longest path (hops) from u to a root over rdf:type/rdfs:subClassOf, as traversed by the Figure 4 query."""
    memo = {}
    def d(x, seen):
        if x in memo: return memo[x]
        if len(seen) >= maxd: return 0
        ps = [p for p in parents(x) if p not in seen and not p.startswith('http://www.w3.org/2002/07/owl#Thing')]
        val = 0 if not ps else 1 + max(d(p, seen | {p}) for p in ps)
        memo[x] = val; return val
    return d(u, {u})

def rows(q):
    res = sparql(q)
    if res is None: return None
    return [(b['interest']['value'], int(b['typeCount']['value'])) for b in res]

def dakick(name):
    """freeTextMatch(): phrase match on the DAKICK text index, ranked by number of matching triples, top-1."""
    if not DAKICK_DB.exists(): return []
    if not hasattr(_TL, 'dk'): _TL.dk = sqlite3.connect(f'file:{DAKICK_DB}?mode=ro', uri=True)
    _DK = _TL.dk
    t = str(name).replace('"', '').strip()
    if len(t) <= 1: return []
    try:
        r = _DK.execute('SELECT subject, COUNT(*) n FROM t WHERE t MATCH ? GROUP BY subject ORDER BY n DESC, subject LIMIT 1',
                        ('"' + t + '"',)).fetchall()
    except sqlite3.OperationalError:
        return []
    return [(s, int(n)) for s, n in r]

def run_one(name, cfg):
    t = normalise(str(name))
    out = dict(predicted_uri='', kind='', candidates='', hit_count=0, depth=0, method='', error='')
    if len(t) <= 1: out['method'] = 'too_short'; return out
    cands, kind, method = [], '', ''
    if cfg == 'dakick_only':
        dk = dakick(str(name))
        if dk: out.update(predicted_uri=dk[0][0], kind='dakick', hit_count=dk[0][1], method='dakick', candidates=f'{dk[0][0]} ({dk[0][1]})')
        return out
    # 1) exact match (class URI or resource URI, redirects resolved)
    cap = t[:1].upper() + t[1:]
    ex = sparql(EXACT_KIND_Q.format(c=iri(cap.replace('_', '')), r=iri(cap)))
    if ex is None: out['error'] = 'exact_query_failed'
    elif ex and (ex[0].get('cls') or ex[0].get('res')):
        if ex[0].get('cls'): cands, kind = [(ex[0]['cls']['value'], 0)], 'class'
        else: cands, kind = [(ex[0]['res']['value'], 0)], 'individual'
        method = 'exact'
    # 2) best match: TBox query, then ABox query (or a single query without the split)
    if not cands and cfg != 'exact_only':
        if cfg == 'no_tbox_abox':
            r = rows(ANY_Q.format(t=esc(t))); cands, kind = (r or []), 'unknown'
        else:
            r = rows(TBOX_Q.format(t=esc(t)))
            if r: cands, kind = r, 'class'
            else:
                r2 = rows(ABOX_Q.format(t=esc(t)))
                if r2: cands, kind = r2, 'individual'
                if r is None and r2 is None: out['error'] = 'best_query_failed'
        method = 'best' if cands else method
    # 3) DAKICK + order(): combined ranking by number of matching triples (mentions)
    if cfg not in ('dbpedia_only', 'exact_only') and DAKICK_ENDPOINT:
        dk = dakick(str(name))
        if dk and (not cands or (method != 'exact' and dk[0][1] > cands[0][1])):
            cands, kind, method = dk + cands, 'dakick', 'dakick'
    if cands:
        out.update(predicted_uri=cands[0][0], kind=kind, hit_count=cands[0][1], method=method,
                   candidates=' | '.join(f'{u} ({c})' for u, c in cands[:5]))
        if cfg != 'no_hierarchy' and kind != 'dakick':
            out['depth'] = depth(cands[0][0])
    return out

# ---------------------------------------------------------------------------------------------------------------
# ENSEF v2 (NEW configurations added in the revision; the original configurations above are unchanged)
#   v2_recall   : step 3 - if the name finds nothing, retry with (a) Title Case for ALL-CAPS / all-lower names,
#                 (b) fan-page noise words and symbols removed, (c) accents/Turkish letters folded to ASCII
#   v2_category : step 2 - choose among the DBpedia candidates (best-match top 5, or the targets of a disambiguation
#                 page) the one whose DBpedia ontology types are most similar to the Facebook category
#                 (WordNet gloss cosine, SSTop_WN_Cosine port in wn_sim.py); ties and zero similarity keep the original
#   v2          : both
NOISE = re.compile(r"(?i)\b(fan ?club|fan ?page|fans?|official|officiel|resmi|sayfas[ıi]|hayranlar[ıi]?|hayran|t[üu]rkiye|turkey|tr|page|club fans)\b|[♥❤★☆♡•|#!?\"“”]+")
FOLD = str.maketrans({'ı': 'i', 'İ': 'I', 'ş': 's', 'Ş': 'S', 'ğ': 'g', 'Ğ': 'G', 'ç': 'c', 'Ç': 'C', 'ö': 'o', 'Ö': 'O', 'ü': 'u', 'Ü': 'U'})
DISAMB_Q = """SELECT DISTINCT ?t WHERE {{ <{u}> <http://dbpedia.org/ontology/wikiPageDisambiguates> ?t }} LIMIT 50"""
TYPES_Q = """SELECT DISTINCT ?t WHERE {{ <{u}> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> ?t . FILTER(STRSTARTS(STR(?t), "http://dbpedia.org/ontology/")) }}"""
SKIP_CATEGORIES = {'', 'interests', 'other'}     # not informative about the kind of entity
# profile fields of favorites, written as the Facebook page type with the same meaning (fields are plural nouns)
FIELD_TEXT = {'music': 'musician band', 'movies': 'movie', 'tv': 'tv show', 'sports': 'sport'}

def name_variants(name):
    import unicodedata
    n = str(name).strip(); out = [n]
    if n.isupper() or n.islower(): out.append(n.title())
    c = re.sub(r'\s+', ' ', NOISE.sub(' ', n)).strip(' -_.,:;')
    if c: out.append(c)
    for x in list(out):
        f = unicodedata.normalize('NFKD', x.translate(FOLD)); f = ''.join(ch for ch in f if not unicodedata.combining(ch))
        out.append(f)
    seen, res = set(), []
    for x in out:
        if x and x not in seen and len(normalise(x)) > 1: seen.add(x); res.append(x)
    return res

def _local(u):
    return urllib.parse.unquote(u.rstrip('/').rsplit('/', 1)[-1]).replace('_', ' ')

def category_pick(uris, category):
    if str(B / 'pipeline') not in sys.path: sys.path.insert(0, str(B / 'pipeline'))   # python -I does not add the script folder
    import warnings; warnings.filterwarnings('ignore', message='The multilingual')
    import wn_sim
    cat = re.sub(r'[/_]+', ' ', (category or '').lower()).strip(); cat = FIELD_TEXT.get(cat, cat)
    best = None
    for i, u in enumerate(uris):
        if u.startswith('http://dbpedia.org/ontology/'): types = [u]
        else:
            res = sparql(TYPES_Q.format(u=u))
            if res is None: raise RuntimeError('types_query_failed')
            types = [b['t']['value'] for b in res]
        sim = max((wn_sim.similarity(cat, _local(t)) for t in types), default=0.0)
        if best is None or sim > best[0]: best = (sim, i, u)
    return best

PAREN_Q = """SELECT DISTINCT ?s WHERE {{ ?s <http://www.w3.org/2000/01/rdf-schema#label> ?l . ?l bif:contains '"{w}"' .
FILTER(STRSTARTS(STR(?s), "http://dbpedia.org/resource/{p}_(")) }} LIMIT 60"""
SIZE_Q = """SELECT (COUNT(*) AS ?n) WHERE {{ <{u}> ?p ?o }}"""
SWITCH_MIN, SWITCH_MARGIN = 0.3, 0.1     # leave an exact match only for a candidate that fits the category clearly better

def run_v2(name, category, cfg):
    recall, catrank = cfg in ('v2_recall', 'v2'), cfg in ('v2_category', 'v2')
    out = None
    if recall:                                    # step 3: an exact match of any cleaned variant beats a keyword match
        r0 = run_one(str(name), 'exact_only')
        if r0['error']: raise RuntimeError(r0['error'])
        for v in ([] if r0['predicted_uri'] else name_variants(name)[1:]):
            r = run_one(v, 'exact_only')
            if r['error']: raise RuntimeError(r['error'])
            if r['predicted_uri']:
                out = r; out['method'] = 'exact+variant'; out['candidates'] = f'[{v}] ' + out['candidates']
                if out['kind'] != 'dakick': out['depth'] = depth(out['predicted_uri'])
                break
    if out is None:
        out = run_one(str(name), 'full')
        if recall and not out['predicted_uri'] and not out['error']:
            for v in name_variants(name)[1:]:
                r = run_one(v, 'full')
                if r['predicted_uri']:
                    out = r; out['method'] += '+variant'; out['candidates'] = f'[{v}] ' + out['candidates']; break
    cat = (category or '').strip().lower()
    if catrank and out['predicted_uri'] and out['kind'] != 'dakick' and cat not in SKIP_CATEGORIES:
        cur = out['predicted_uri']
        uris = [c.rsplit(' (', 1)[0] for c in re.sub(r'^\[[^\]]*\] ', '', out['candidates']).split(' | ')]
        uris = [u for u in uris if u.startswith('http://dbpedia.org/')]
        is_disamb = False
        if out['method'].startswith('exact'):
            d = sparql(DISAMB_Q.format(u=cur))
            if d is None: raise RuntimeError('disamb_query_failed')
            if d: uris = [b['t']['value'] for b in d]; is_disamb = True
            nm = normalise(str(name)); nm = nm[:1].upper() + nm[1:]
            for p in dict.fromkeys([cur.rsplit('/', 1)[1] if cur.startswith('http://dbpedia.org/resource/') else '', iri(nm)]):
                if not p or '(' in p: continue
                w = esc(urllib.parse.unquote(p).replace('_', ' ').replace('"', ''))
                pr = sparql(PAREN_Q.format(w=w, p=p.replace('"', '')))
                if pr is None: raise RuntimeError('paren_query_failed')
                uris += [b['s']['value'] for b in pr if b['s']['value'] not in uris and not b['s']['value'].endswith('(disambiguation)')]
        if len(uris) > 1 or is_disamb:
            sims = {}
            for u in dict.fromkeys(uris + ([cur] if not is_disamb else [])):
                sims[u] = category_pick([u], category)[0]
            top = max(sims[u] for u in uris)
            tied = [u for u in uris if abs(sims[u] - top) < 1e-9]
            if len(tied) > 1:                      # tie: prefer the richer (more described, usually more popular) entity
                cnt = {}
                for u in tied:
                    c = sparql(SIZE_Q.format(u=u))
                    if c is None: raise RuntimeError('size_query_failed')
                    cnt[u] = int(c[0]['n']['value']) if c else 0
                best = max(tied, key=lambda u: (cnt[u], -uris.index(u)))
            else:
                best = tied[0]
            base = 0.0 if is_disamb else sims.get(cur, 0.0)
            if best != cur and sims[best] > 0 and (is_disamb or (sims[best] >= SWITCH_MIN and sims[best] >= base + SWITCH_MARGIN)):
                out['predicted_uri'] = best; out['method'] += ('+disamb' if is_disamb else '') + '+category'
                out['kind'] = 'class' if best.startswith('http://dbpedia.org/ontology/') else 'individual'
                out['depth'] = depth(best)
            out['candidates'] += f' || category sim {sims.get(out["predicted_uri"], 0):.3f} (was {base:.3f})'
    return out

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--input', default=str(B / 'gold/gold_sample_ids.csv'))
    ap.add_argument('--config', default='full', choices=['full', 'dbpedia_only', 'dakick_only', 'exact_only', 'no_tbox_abox', 'no_hierarchy', 'v2_recall', 'v2_category', 'v2'])
    ap.add_argument('--limit', type=int, default=0)
    ap.add_argument('--workers', type=int, default=1, help='parallel items (each item still runs its queries in order)')
    ap.add_argument('--resume', action='store_true', help='keep finished rows of an earlier run of the same output; redo rows that had an error')
    a = ap.parse_args()
    items = list(csv.DictReader(open(a.input, encoding='utf-8')))
    if a.limit: items = items[:a.limit]
    tag = pathlib.Path(a.input).stem
    outp = B / f'outputs/runs/ensef_{a.config}_{tag}{OUT_SUFFIX}.csv'
    fields = ['pref_id', 'source', 'name', 'category', 'predicted_uri', 'kind', 'hit_count', 'depth', 'method', 'candidates', 'error']
    keep = []
    if a.resume and outp.exists():
        keep = [r for r in csv.DictReader(open(outp, encoding='utf-8')) if r.get('error') == '']   # a truncated last line has error=None and is redone
    done = {r['pref_id'] for r in keep}
    todo = [it for it in items if it['pref_id'] not in done]
    print(f'{len(done)} rows kept, {len(todo)} to run, {a.workers} workers', file=sys.stderr, flush=True)
    lock = threading.Lock(); n = [len(done)]; t0 = time.time()
    with open(outp, 'w', newline='', encoding='utf-8') as f:
        w = csv.DictWriter(f, fieldnames=fields); w.writeheader(); w.writerows(keep); f.flush()
        def job(it):
            wait_if_paused()
            try: r = run_v2(it['name'], it.get('category', ''), a.config) if a.config.startswith('v2') else run_one(it['name'], a.config)
            except Exception as e: r = dict(predicted_uri='', kind='', candidates='', hit_count=0, depth=0, method='', error=f'exception: {e}'[:200])
            with lock:
                w.writerow({k: it.get(k, '') for k in ['pref_id', 'source', 'name', 'category']} | r)
                n[0] += 1
                if n[0] % 25 == 0:
                    f.flush(); rate = (n[0] - len(done)) / max(time.time() - t0, 1) * 3600
                    print(f'{n[0]}/{len(items)}  ({rate:.0f} items/h)' + ('  PAUSED' if PAUSE.exists() else ''), file=sys.stderr, flush=True)
        with ThreadPoolExecutor(a.workers) as ex:
            for fut in [ex.submit(job, it) for it in todo]: fut.result()
    print('written', outp)

if __name__ == '__main__':
    main()
