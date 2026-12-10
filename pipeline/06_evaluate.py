"""Evaluate all runs against the gold standard (reviewers R1.a, R1.d, R1.f, R2.2, R3.3).

Steps
 1. Read annotation_sheet_A.xlsx and _B.xlsx -> inter-annotator agreement (Cohen's kappa on the URI label, NIL included).
    Disagreements are written to gold/adjudication.xlsx; after the annotators resolve them (column 'final_uri'),
    the gold standard is gold/gold_final.csv. Until then agreed items only are used (reported as 'agreed subset').
 2. URIs are normalised (http/https, trailing slashes, URL-encoding, DBpedia redirects) before comparison.
 3. For every run in outputs/runs/*_gold_sample_ids.csv:
      Success Rate = items with a prediction / all items          (the paper's metric)
      Precision    = correct predictions / predictions made
      Recall       = correct predictions / items whose gold is not NIL
      F1, with 95% bootstrap confidence intervals (2,000 resamples), overall and per stratum (page / favorite)
 4. SGI recomputed from exact values, and depth of correct vs incorrect ENSEF matches (is deeper = more correct?).
 5. Error analysis table: every ENSEF error with an automatic category, for manual coding.
Outputs: outputs/eval/*.csv and outputs/eval/summary.md
"""
import glob, json, pathlib, random, re, sqlite3, time, urllib.parse
import pandas as pd, requests

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
E = B / 'outputs/eval'; E.mkdir(parents=True, exist_ok=True)
CACHE = sqlite3.connect(B / 'outputs/cache/sparql.sqlite')
CACHE.execute('CREATE TABLE IF NOT EXISTS r (k TEXT PRIMARY KEY, v TEXT)')
random.seed(20261202)
import os
REDIR = os.environ.get('ENSEF_REDIRECT_ENDPOINT', 'https://dbpedia.org/sparql')   # DBpedia redirects for URI normalisation

def norm(u):
    if not isinstance(u, str) or not u.strip(): return ''
    u = u.strip()
    if u.upper() == 'NIL': return 'NIL'
    u = urllib.parse.unquote(u.replace('https://', 'http://')).rstrip('/')
    u = u.replace('http://en.wikipedia.org/wiki/', 'http://dbpedia.org/resource/').replace(' ', '_')
    return redirect(u)

def redirect(u):
    if not u.startswith('http://dbpedia.org/resource/'): return u
    k = u if REDIR == 'https://dbpedia.org/sparql' else REDIR + '|' + u      # separate cache per endpoint
    row = CACHE.execute('SELECT v FROM r WHERE k=?', (k,)).fetchone()
    if row: return row[0]
    q = f'SELECT ?t WHERE {{ <{u}> <http://dbpedia.org/ontology/wikiPageRedirects> ?t }} LIMIT 1'
    try:
        r = requests.get(REDIR, params={'query': q, 'format': 'application/sparql-results+json'}, timeout=60)
        b = r.json()['results']['bindings']; t = b[0]['t']['value'] if b else u
        CACHE.execute('INSERT OR REPLACE INTO r VALUES (?,?)', (k, t)); CACHE.commit()
        return t
    except Exception:
        return u

def kappa(a, b):
    n = len(a); po = sum(x == y for x, y in zip(a, b)) / n
    labs = set(a) | set(b)
    pe = sum((a.count(l) / n) * (b.count(l) / n) for l in labs)
    return (po - pe) / (1 - pe) if pe < 1 else 1.0

def sheets(who):
    """Annotator sheet (400 items sent first) + addendum sheet (items 401-411, replacing the 11 sports JSON fragments;
    see 02b_gold_replace_sports.py), restricted to the 400 SCORED items of gold/gold_sample_ids.csv, in that order."""
    R = B / 'gold/returned'                                  # sheets returned by the annotators (blank originals stay in gold/)
    s = pd.read_excel(R / f'annotation_sheet_{who}.xlsx') if (R / f'annotation_sheet_{who}.xlsx').exists() else pd.read_excel(B / f'gold/annotation_sheet_{who}.xlsx')
    add = R / f'addendum_sheet_{who}.xlsx'
    if add.exists(): s = pd.concat([s, pd.read_excel(add)], ignore_index=True)
    scored = pd.read_csv(B / 'gold/gold_sample_ids.csv', dtype=str).pref_id.tolist()
    return s.set_index('pref_id').reindex(scored).reset_index()

def gold():
    A = sheets('A'); Bb = sheets('B')
    A['g'] = A.gold_uri.map(norm); Bb['g'] = Bb.gold_uri.map(norm)
    done = (A.g != '') & (Bb.g != '')
    k = kappa(list(A.g[done]), list(Bb.g[done])) if done.any() else float('nan')
    agree = done & (A.g == Bb.g)
    dis = A[done & ~agree][['item_no', 'pref_id', 'source', 'name', 'category']].copy()
    dis['uri_A'] = A.gold_uri[done & ~agree]; dis['uri_B'] = Bb.gold_uri[done & ~agree]; dis['final_uri'] = ''
    final_p = B / 'gold/gold_final.csv'
    adj_p = B / 'gold/adjudication.xlsx'
    if len(dis):                                             # keep decisions and notes already entered in adjudication.xlsx
        same = adj_p.exists() and set(pd.read_excel(adj_p, dtype=str).pref_id) == set(dis.pref_id)
        if same: pass                                        # unchanged disagreements: leave the file (notes, decisions) as it is
        elif adj_p.exists():
            old = pd.read_excel(adj_p, dtype=str)
            extra = [c for c in old.columns if c not in dis.columns or c == 'final_uri']
            dis = dis.drop(columns=['final_uri']).merge(old[['pref_id'] + extra], on='pref_id', how='left')
            dis['final_uri'] = dis['final_uri'].fillna('') if 'final_uri' in dis else ''
        if not same: dis.to_excel(adj_p, index=False)
    g = A[agree][['pref_id', 'source', 'name']].copy(); g['gold'] = A.g[agree]
    if adj_p.exists():
        adj = pd.read_excel(adj_p)
        adj = adj[adj.final_uri.notna() & (adj.final_uri.astype(str).str.strip() != '')]
        if len(adj):
            ga = adj[['pref_id', 'source', 'name']].copy(); ga['gold'] = adj.final_uri.map(norm)
            g = pd.concat([g, ga])
    g.to_csv(final_p, index=False)
    info = {'annotated_by_both': int(done.sum()), 'agreement_raw': float(agree.sum() / max(done.sum(), 1)),
            'cohen_kappa': k, 'disagreements': int(len(dis)), 'gold_items_used': int(len(g)),
            'gold_nil_share': float((g.gold == 'NIL').mean()) if len(g) else float('nan')}
    return g, info

def metrics(df):
    pred = df.pred != ''; corr = pred & (df.pred == df.gold); nonnil = df.gold != 'NIL'
    sr = pred.mean(); p = corr.sum() / max(pred.sum(), 1); r = corr.sum() / max(nonnil.sum(), 1)
    f = 2 * p * r / (p + r) if p + r else 0.0
    return sr, p, r, f

def boot(df, reps=2000):
    vals = [metrics(df.sample(len(df), replace=True, random_state=random.randint(0, 10**9))) for _ in range(reps)]
    q = lambda i: (pd.Series([v[i] for v in vals]).quantile(.025), pd.Series([v[i] for v in vals]).quantile(.975))
    return [q(i) for i in range(4)]

def main():
    g, info = gold()
    (E / 'agreement.json').write_text(json.dumps(info, indent=2))
    rows = []; ensef_full = None
    for f in sorted(glob.glob(str(B / 'outputs/runs/*_gold_sample_ids*.csv'))):   # public and _dbp2016 runs
        if pathlib.Path(f).stem.endswith('_wn'): continue                            # WordNet variants: separate files
        if pathlib.Path(f).stat().st_size == 0: continue                              # empty output (run never produced rows)
        run = pd.read_csv(f, dtype=str).fillna('')
        name = pathlib.Path(f).stem.replace('_gold_sample_ids', '')
        d = g.merge(run[['pref_id', 'predicted_uri'] + [c for c in ['depth', 'kind', 'method'] if c in run]], on='pref_id', how='left').fillna('')
        d['pred'] = d.predicted_uri.map(norm)
        if name == 'ensef_full': ensef_full = d
        for stratum, sub in [('all', d), ('page', d[d.source == 'page']), ('favorite', d[d.source == 'favorite'])]:
            if not len(sub): continue
            sr, p, r, f1 = metrics(sub); ci = boot(sub)
            rows.append(dict(run=name, stratum=stratum, n=len(sub), success_rate=sr, precision=p, recall=r, f1=f1,
                             sr_ci=f'[{ci[0][0]:.3f}, {ci[0][1]:.3f}]', p_ci=f'[{ci[1][0]:.3f}, {ci[1][1]:.3f}]',
                             r_ci=f'[{ci[2][0]:.3f}, {ci[2][1]:.3f}]', f1_ci=f'[{ci[3][0]:.3f}, {ci[3][1]:.3f}]'))
    res = pd.DataFrame(rows); res.to_csv(E / 'results.csv', index=False)
    md = ['# Evaluation summary', '', '## Gold standard', '```', json.dumps(info, indent=2), '```', '', '## Results (gold sample)', res.round(3).to_markdown(index=False)]
    if ensef_full is not None and 'depth' in ensef_full:
        d = ensef_full[ensef_full.pred != ''].copy(); d['depth'] = pd.to_numeric(d.depth, errors='coerce')
        d['correct'] = d.pred == d.gold
        md += ['', '## Depth vs correctness (ENSEF full)', d.groupby('correct').depth.describe().round(2).to_markdown()]
        err = ensef_full[(ensef_full.pred != ensef_full.gold) & ~((ensef_full.pred == '') & (ensef_full.gold == 'NIL'))].copy()   # no prediction on a NIL item is correct
        err['category'] = err.apply(lambda x: 'missed (no prediction)' if x.pred == '' else
                                    ('false positive on NIL' if x.gold == 'NIL' else
                                     ('class vs individual' if ('/ontology/' in x.pred) != ('/ontology/' in x.gold) else 'wrong entity')), axis=1)
        err[['pref_id', 'source', 'name', 'gold', 'pred', 'kind', 'method', 'category']].to_csv(E / 'error_analysis.csv', index=False)
        md += ['', '## Error categories (ENSEF full)', err.category.value_counts().to_markdown()]
    (E / 'summary.md').write_text('\n'.join(md))
    print('\n'.join(md))

if __name__ == '__main__':
    main()
