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
import os
import argparse, csv, hashlib, json, pathlib, re, sqlite3, sys, time, urllib.parse
import requests

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
ENDPOINT = 'https://dbpedia.org/sparql'
DAKICK_DB = B / 'outputs/dakick_fts.sqlite'   # full-text index built by 05_dakick_index.py (fti:match replacement)
DAKICK_ENDPOINT = DAKICK_DB.exists()
(B / 'outputs/runs').mkdir(parents=True, exist_ok=True)
(B / 'outputs/cache').mkdir(parents=True, exist_ok=True)
CACHE = sqlite3.connect(B / 'outputs/cache/sparql.sqlite')
CACHE.execute('CREATE TABLE IF NOT EXISTS c (k TEXT PRIMARY KEY, v TEXT, t REAL)')

def sparql(query, endpoint=ENDPOINT, timeout=60, retries=3):
    k = hashlib.sha1((endpoint + query).encode()).hexdigest()
    row = CACHE.execute('SELECT v FROM c WHERE k=?', (k,)).fetchone()
    if row: return json.loads(row[0])
    for a in range(retries):
        try:
            r = requests.get(endpoint, params={'query': query, 'format': 'application/sparql-results+json', 'timeout': 30000},
                             headers={'Accept': 'application/sparql-results+json', 'User-Agent': 'ENSEF-revision/1.0'}, timeout=timeout)
            if r.status_code == 200:
                res = r.json()['results']['bindings']
                CACHE.execute('INSERT OR REPLACE INTO c VALUES (?,?,?)', (k, json.dumps(res), time.time())); CACHE.commit()
                time.sleep(0.2)                      # be polite to the public endpoint
                return res
            time.sleep(2 * (a + 1))
        except Exception:
            time.sleep(2 * (a + 1))
    return None                                    # failure is recorded, never cached

# ---- normalisation copied from searchDBpediaABOXTBOXSeperated
def normalise(s):
    s = re.sub(r'\s+', '_', s)
    parts = s.split('/')
    if len(parts) > 1: s = parts[-1]
    s = re.sub(r'\s+', '_', s)
    for ch in ['(', ')', '@', '-', '&', '!', '"', '|', ';', '?', '>', '<']:
        s = s.replace(ch, '')
    return s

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
    res = sparql(ANC_Q.format(u=u)) or []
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

_DK = sqlite3.connect(DAKICK_DB) if DAKICK_DB.exists() else None
def dakick(name):
    """freeTextMatch(): phrase match on the DAKICK text index, ranked by number of matching triples, top-1."""
    if _DK is None: return []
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
    ex = sparql(EXACT_KIND_Q.format(c=urllib.parse.quote(cap.replace('_', ''), safe=''), r=urllib.parse.quote(cap, safe='_')))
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

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--input', default=str(B / 'gold/gold_sample_ids.csv'))
    ap.add_argument('--config', default='full', choices=['full', 'dbpedia_only', 'dakick_only', 'exact_only', 'no_tbox_abox', 'no_hierarchy'])
    ap.add_argument('--limit', type=int, default=0)
    a = ap.parse_args()
    items = list(csv.DictReader(open(a.input, encoding='utf-8')))
    if a.limit: items = items[:a.limit]
    tag = pathlib.Path(a.input).stem
    outp = B / f'outputs/runs/ensef_{a.config}_{tag}.csv'
    fields = ['pref_id', 'source', 'name', 'category', 'predicted_uri', 'kind', 'hit_count', 'depth', 'method', 'candidates', 'error']
    with open(outp, 'w', newline='', encoding='utf-8') as f:
        w = csv.DictWriter(f, fieldnames=fields); w.writeheader()
        for i, it in enumerate(items, 1):
            r = run_one(it['name'], a.config)
            w.writerow({k: it.get(k, '') for k in ['pref_id', 'source', 'name', 'category']} | r)
            if i % 25 == 0: f.flush(); print(f'{i}/{len(items)}', file=sys.stderr)
    print('written', outp)

if __name__ == '__main__':
    main()
