"""Connectivity of semantified preferences in the local DBpedia subgraph (cross-user preference pairs).

Re-implements the connectivity check of the original code (SimilarityCalculation.checkPreferencesConnection /
checkPreferencesConnectionWithTBOXCheck, which asked a Neo4j path service 'path/single' over the stored graph):
two preferences are CONNECTED if a path exists between their matched DBpedia entities in the local subgraph.

Local subgraph = union, over all matched preferences, of the hierarchy paths retrieved by ENSEF
(rdf:type | rdfs:subClassOf, Figure 4 query), as undirected edges child - parent.
Excluded nodes (as in the original filters, plus the top nodes chosen on 2026-12-04):
  Wikidata, UMBEL and YAGO classes, facebookgraphapi#Page, and owl:Thing / owl:Class / rdfs:Class
  (without this exclusion almost every pair is connected through owl:Thing).
DAKICK matches are not part of the DBpedia subgraph and are reported separately.

Pairs: cross-user pairs = pairs of distinct preferences (p, q) for which two different users u != v exist with
u liking p and v liking q (i.e. all pairs except those whose only fan is the same single user).

Output (aggregated numbers only, no user identifiers): outputs/connectivity_<tag>.json
Hierarchy queries come from the SPARQL cache filled by 03_ensef.py; uncached nodes are queried (or counted as failures).
"""
import os
import argparse, collections, csv, importlib.util, json, math, pathlib, random, sys
import pymysql

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
spec = importlib.util.spec_from_file_location('ensef', B / 'pipeline/03_ensef.py'); E = importlib.util.module_from_spec(spec); spec.loader.exec_module(E)
TOP = {'http://www.w3.org/2002/07/owl#Thing', 'http://www.w3.org/2002/07/owl#Class', 'http://www.w3.org/2000/01/rdf-schema#Class'}
EXCL_PREFIX = ('http://www.wikidata.org/', 'http://umbel.org/umbel/', 'http://dbpedia.org/class/yago/',
               'http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page')

def keep(n): return n not in TOP and not n.startswith(EXCL_PREFIX)

def user_sets():
    """pref_id -> frozenset of user indices (held in memory only)."""
    con = pymysql.connect(unix_socket=str(B / 'mysql/run/mysql.sock'), user='root', database='facebookdb2017', charset='utf8mb4')
    c = con.cursor()
    prefs = list(csv.DictReader(open(B / 'outputs/preferences.csv', encoding='utf-8')))
    pages = [p for p in prefs if p['source'] == 'page']; favs = {p['name']: p['pref_id'] for p in prefs if p['source'] == 'favorite'}
    c.execute('SELECT page_id, name FROM page')               # same query/order as 01_export_preferences.py
    rows = c.fetchall()
    assert len(rows) == len(pages) and all((r[1] or '') == (p['name'] or '') or str(r[1]) == p['name'] for r, p in zip(rows, pages)), 'page order changed'
    pid = {r[0]: p['pref_id'] for r, p in zip(rows, pages)}
    uidx = {}
    U = collections.defaultdict(set)
    c.execute('SELECT DISTINCT Page_id, uid FROM page_fan_detailed2')
    for page_id, uid in c.fetchall():
        if page_id in pid: U[pid[page_id]].add(uidx.setdefault(uid, len(uidx)))
    c.execute('SELECT uid, interests, movies, music, tv, sports FROM user')
    for uid, *fields in c.fetchall():
        for field, v in zip(['interests', 'movies', 'music', 'tv', 'sports'], fields):
            if not isinstance(v, str) or not v: continue
            for it in (v.split(',') if field == 'sports' else v.split(', ')):
                it = it.strip()
                if it in favs: U[favs[it]].add(uidx.setdefault(uid, len(uidx)))
    return {k: frozenset(v) for k, v in U.items()}

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--runs', nargs='+', default=[str(B / 'outputs/runs/ensef_full_all_pages.csv'), str(B / 'outputs/runs/ensef_full_all_favorites.csv')])
    ap.add_argument('--tag', default='all')
    ap.add_argument('--sources', type=int, default=2000, help='BFS sources sampled for the path-length distribution')
    a = ap.parse_args()
    random.seed(20261204)
    U = user_sets()
    items = [r for f in a.runs for r in csv.DictReader(open(f, encoding='utf-8'))]
    n_all = len(items)
    dbp = [r for r in items if r['predicted_uri'].startswith('http://dbpedia.org/')]
    n_dakick = sum(1 for r in items if r['kind'] == 'dakick')
    # ---- build the local subgraph from the hierarchy paths
    adj = collections.defaultdict(set); seen = set(); failed = 0
    todo = [r['predicted_uri'] for r in dbp]
    for u in todo: adj[u]
    while todo:
        x = todo.pop()
        if x in seen: continue
        seen.add(x)
        try: ps = E.parents(x)
        except RuntimeError: failed += 1; continue
        for p in ps:
            if keep(p):
                adj[x].add(p); adj[p].add(x)
                if p not in seen: todo.append(p)
    # ---- connected components (BFS)
    comp = {}; sizes = []
    for s in adj:
        if s in comp: continue
        cid = len(sizes); comp[s] = cid; q = [s]; n = 0
        while q:
            x = q.pop(); n += 1
            for y in adj[x]:
                if y not in comp: comp[y] = cid; q.append(y)
        sizes.append(n)
    # ---- cross-user pair counts
    single = lambda r: (next(iter(U[r['pref_id']])) if len(U.get(r['pref_id'], ())) == 1 else None)
    def cross_pairs(rs):
        k = collections.Counter(single(r) for r in rs if single(r) is not None)
        return math.comb(len(rs), 2) - sum(math.comb(v, 2) for v in k.values())
    by_comp = collections.defaultdict(list)
    for r in dbp: by_comp[comp[r['predicted_uri']]].append(r)
    total_dbp = cross_pairs(dbp)
    connected = sum(cross_pairs(rs) for rs in by_comp.values())
    total_all = cross_pairs(items)
    # ---- shortest path length distribution (undirected hops between the matched entities)
    dist_hist = collections.Counter(); srcs = random.sample(dbp, min(a.sources, len(dbp)))
    for r in srcs:
        s = r['predicted_uri']; d = {s: 0}; frontier = [s]
        while frontier:
            nxt = []
            for x in frontier:
                for y in adj[x]:
                    if y not in d: d[y] = d[x] + 1; nxt.append(y)
            frontier = nxt
        us = U.get(r['pref_id'], frozenset())
        for t in dbp:
            if t is r or (len(us) == 1 and U.get(t['pref_id'], frozenset()) == us): continue
            dist_hist[d.get(t['predicted_uri'], -1)] += 1
    conn_d = {k: v for k, v in dist_hist.items() if k >= 0}; nc = sum(conn_d.values())
    mean = sum(k * v for k, v in conn_d.items()) / nc if nc else None
    med = None; acc = 0
    for k in sorted(conn_d):
        acc += conn_d[k]
        if acc * 2 >= nc: med = k; break
    out = {
        'runs': a.runs, 'preferences': n_all, 'matched_dbpedia': len(dbp), 'matched_dakick_not_in_subgraph': n_dakick,
        'preferences_with_users': sum(1 for r in items if U.get(r['pref_id'])),
        'subgraph_nodes': len(adj), 'subgraph_edges': sum(len(v) for v in adj.values()) // 2, 'hierarchy_query_failures': failed,
        'components': len(sizes), 'largest_components': sorted(sizes, reverse=True)[:10],
        'cross_user_pairs_all_preferences': total_all, 'cross_user_pairs_dbpedia_matched': total_dbp,
        'connected_cross_user_pairs': connected,
        'connected_share_of_dbpedia_matched_pairs': connected / total_dbp if total_dbp else None,
        'connected_share_of_all_pairs': connected / total_all if total_all else None,
        'path_length_sample': {'bfs_sources': len(srcs), 'histogram_hops': dict(sorted(dist_hist.items())),
                               'connected_mean_hops': mean, 'connected_median_hops': med},
    }
    p = B / f'outputs/connectivity_{a.tag}.json'; p.write_text(json.dumps(out, indent=2)); print(json.dumps(out, indent=2)); print('written', p)

if __name__ == '__main__':
    main()
