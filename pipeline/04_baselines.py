"""Baselines on the same preferences (reviewers R1.b, R3.4):

  spotlight  : DBpedia Spotlight /annotate, parameter scan over confidence x support
               (the original 2019 run used disambiguator=Document&confidence=0.0&support=1, see ConvertUserTable.java l.3207)
  lookup     : DBpedia Lookup keyword search (top-1)
  rel        : REL - Radboud Entity Linker, entity disambiguation over the whole string (top-1, Wikipedia title -> dbr:)

NOTE: these hosts are blocked in the Claude Code sandbox. Run this script from your own Terminal:
    cd $ENSEF_HOME
    venv/bin/python -I pipeline/04_baselines.py --system all
Only the preference NAME is sent to the services (never user IDs). Results are cached and the script can be resumed.
"""
import os
import argparse, csv, hashlib, json, pathlib, sqlite3, sys, time
import requests

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
CACHE = sqlite3.connect(B / 'outputs/cache/baselines.sqlite')
CACHE.execute('CREATE TABLE IF NOT EXISTS c (k TEXT PRIMARY KEY, v TEXT, t REAL)')
SPOTLIGHT = os.environ.get('SPOTLIGHT_URL', 'https://api.dbpedia-spotlight.org/en/annotate')
SPOT_TAG = 'spotlightlocal' if 'SPOTLIGHT_URL' in os.environ else 'spotlight'   # local-server results never mix with public-service results
# The local Spotlight 1.1 statistical server loads only its 'Default' disambiguator and rejects disambiguator=Document,
# so local requests omit the parameter; the public-service call keeps the 2019 setting (Document).
LOOKUP = 'https://lookup.dbpedia.org/api/search'
REL = 'https://rel.cs.ru.nl/api'
WIKI = 'https://en.wikipedia.org/w/api.php'
CONFIDENCE = [0.0, 0.2, 0.35, 0.5, 0.7]
SUPPORT = [1, 20, 100]

def cached(key, fn):
    k = hashlib.sha1(key.encode()).hexdigest()
    r = CACHE.execute('SELECT v FROM c WHERE k=?', (k,)).fetchone()
    if r: return json.loads(r[0])
    for a in range(4):
        try:
            v = fn()
            CACHE.execute('INSERT OR REPLACE INTO c VALUES (?,?,?)', (k, json.dumps(v), time.time())); CACHE.commit()
            if SPOT_TAG != 'spotlightlocal' or not key.startswith('spotlocal|'): time.sleep(0.3)   # no politeness delay for the local server
            return v
        except Exception as e:
            last = str(e); print(f'  retry {a+1}/4 for {key[:60]!r}: {last[:120]}', file=sys.stderr, flush=True); time.sleep(3 * (a + 1))
    return {'error': last}

def spotlight(text, conf, sup):
    def call():
        r = requests.post(SPOTLIGHT, data={'text': text, 'confidence': conf, 'support': sup, **({'disambiguator': 'Document'} if SPOT_TAG == 'spotlight' else {})},
                          headers={'Accept': 'application/json'}, timeout=60)
        if r.status_code != 200: raise RuntimeError(f'HTTP {r.status_code}')
        res = r.json().get('Resources') or []
        return [{'uri': x['@URI'], 'score': float(x.get('@similarityScore', 0)), 'surface': x.get('@surfaceForm', '')} for x in res]
    return cached((f'spot|{conf}|{sup}|{text}' if SPOT_TAG == 'spotlight' else f'spotlocal|{SPOTLIGHT}|{conf}|{sup}|{text}'), call)

def lookup(text):
    def call():
        r = requests.get(LOOKUP, params={'query': text, 'maxResults': 5, 'format': 'JSON'}, headers={'Accept': 'application/json'}, timeout=60)
        if r.status_code != 200: raise RuntimeError(f'HTTP {r.status_code}')
        docs = r.json().get('docs') or []
        return [{'uri': (d.get('resource') or [''])[0], 'score': float((d.get('score') or [0])[0])} for d in docs]
    return cached(f'lookup|{text}', call)

def rel(text):
    def call():
        r = requests.post(REL, json={'text': text, 'spans': [[0, len(text)]]}, timeout=90)
        if r.status_code != 200: raise RuntimeError(f'HTTP {r.status_code}')
        out = r.json() or []
        return [{'uri': 'http://dbpedia.org/resource/' + x[3], 'score': float(x[4])} for x in out if len(x) > 4]
    return cached(f'rel|{text}', call)

def wikisearch(text):
    """Keyword-search baseline (replacement for DBpedia Lookup, which is offline): top-1 English Wikipedia search hit -> dbr:"""
    def call():
        r = requests.get(WIKI, params={'action': 'query', 'list': 'search', 'srsearch': text, 'srlimit': 5, 'format': 'json'},
                         headers={'User-Agent': 'ENSEF-revision/1.0 (research; contact via corresponding author)'}, timeout=60)
        if r.status_code != 200: raise RuntimeError(f'HTTP {r.status_code}')
        hits = r.json().get('query', {}).get('search', [])
        return [{'uri': 'http://dbpedia.org/resource/' + h['title'].replace(' ', '_'), 'score': 1.0 / (i + 1)} for i, h in enumerate(hits)]
    return cached(f'wiki|{text}', call)

PAUSE = B / 'logs/.spotlight_pause'   # pause: touch this file; resume: delete it (see pipeline/spotlight_ctl.sh)

def wait_if_paused():
    if PAUSE.exists():
        print('PAUSED', time.strftime('%Y-%m-%d %H:%M'), file=sys.stderr, flush=True)
        while PAUSE.exists(): time.sleep(5)
        print('RESUMED', time.strftime('%Y-%m-%d %H:%M'), file=sys.stderr, flush=True)

def write(name, items, fn):
    p = B / f'outputs/runs/{name}.csv'
    with open(p, 'w', newline='', encoding='utf-8') as f:
        w = csv.DictWriter(f, fieldnames=['pref_id', 'source', 'name', 'category', 'predicted_uri', 'score', 'n_candidates', 'error'])
        w.writeheader()
        for i, it in enumerate(items, 1):
            wait_if_paused()
            res = fn(it['name'])
            err = res.get('error', '') if isinstance(res, dict) else ''
            res = [] if isinstance(res, dict) else res
            # Spotlight may return several annotations for a multi-word preference: take the longest surface form,
            # then the highest similarity score (one entity per preference, as in ENSEF)
            res = sorted(res, key=lambda x: (-len(x.get('surface', '')), -x.get('score', 0)))
            w.writerow({k: it.get(k, '') for k in ['pref_id', 'source', 'name', 'category']} |
                       {'predicted_uri': res[0]['uri'] if res else '', 'score': res[0]['score'] if res else '',
                        'n_candidates': len(res), 'error': err})
            if i % 100 == 0: print(name, i, '/', len(items), file=sys.stderr, flush=True)
    print('written', p)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--input', default=str(B / 'gold/gold_sample_ids.csv'))
    ap.add_argument('--system', default='all', choices=['all', 'spotlight', 'lookup', 'rel', 'wikisearch', 'available'])
    ap.add_argument('--conf', type=float, nargs='+', default=CONFIDENCE, help='Spotlight confidence values (default: full scan)')
    ap.add_argument('--support', type=int, nargs='+', default=SUPPORT, help='Spotlight support values (default: full scan)')
    ap.add_argument('--check', action='store_true', help='test each service once with "Chicago Bulls" and exit')
    a = ap.parse_args()
    if a.check:
        for nm, fn in [('spotlight', lambda: requests.post(SPOTLIGHT, data={'text': 'Chicago Bulls', 'confidence': 0.0, 'support': 1}, headers={'Accept': 'application/json'}, timeout=30)),
                       ('lookup', lambda: requests.get(LOOKUP, params={'query': 'Chicago Bulls', 'maxResults': 1, 'format': 'JSON'}, timeout=30)),
                       ('rel', lambda: requests.post(REL, json={'text': 'Chicago Bulls', 'spans': [[0, 13]]}, timeout=30))]:
            try:
                r = fn(); print(f'{nm:10s} HTTP {r.status_code}  {r.text[:150]!r}')
            except Exception as e:
                print(f'{nm:10s} FAILED  {e}')
        return
    items = list(csv.DictReader(open(a.input, encoding='utf-8')))
    tag = pathlib.Path(a.input).stem
    if a.system in ('all', 'spotlight'):
        for c in a.conf:
            for s in a.support:
                write(f'{SPOT_TAG}_c{c}_s{s}_{tag}', items, lambda t, c=c, s=s: spotlight(t, c, s))
    if a.system in ('all', 'lookup'): write(f'lookup_{tag}', items, lookup)
    if a.system in ('all', 'rel', 'available'): write(f'rel_{tag}', items, rel)
    if a.system in ('all', 'wikisearch', 'available'): write(f'wikisearch_{tag}', items, wikisearch)

if __name__ == '__main__':
    main()
