"""Adjudication notes for gold/adjudication.xlsx (disagreements between annotators A and B).

For every disagreement adds: both annotators' confidence and notes, and for each proposed URI what the CURRENT public
English Wikipedia says about its page (exists?, redirect target, disambiguation page?, title, short description,
first part of the summary), plus an automatic hint. The hint only points at facts; the decision ('final_uri') is left to the
adjudicator. System predictions are deliberately NOT shown, so the adjudication stays blind to the systems.
Only DBpedia URIs are sent to the endpoint (no user data). Existing 'final_uri' values are kept.
"""
import os, pathlib, re, time, urllib.parse
import pandas as pd, requests

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
EP = os.environ.get('ENSEF_NOTES_ENDPOINT', 'https://dbpedia.org/sparql')
UA = {'User-Agent': 'generic-client/1.0'}
P = B / 'gold/adjudication.xlsx'

def sparql(q, tries=5):
    for i in range(tries):
        try:
            r = requests.get(EP, params={'query': q, 'format': 'application/sparql-results+json'}, headers=UA, timeout=60)
            r.raise_for_status(); return r.json()
        except Exception:
            time.sleep(20 * (i + 1))
    raise RuntimeError('endpoint not answering')

def clean(u):
    if not isinstance(u, str) or not u.strip() or u.strip().upper() == 'NIL': return 'NIL'
    return u.strip().replace('https://', 'http://').replace(' ', '_').rstrip('/')

WIKI = 'https://en.wikipedia.org/api/rest_v1/page/summary/'

def info(u):
    """What current English Wikipedia says about the page behind a DBpedia resource URI (dbr:X = Wikipedia page X)."""
    if u == 'NIL': return dict(exists='', redirect_to='', disambiguation='', label='', types='', abstract='')
    if not u.startswith('http://dbpedia.org/resource/'):
        return dict(exists='not a dbr: URI', redirect_to='', disambiguation='', label='', types='', abstract='')
    title = urllib.parse.unquote(u.rsplit('/resource/', 1)[1])
    for i in range(5):
        try:
            r = requests.get(WIKI + urllib.parse.quote(title, safe=''), headers=UA, timeout=30)
            if r.status_code == 404: return dict(exists='NO', redirect_to='', disambiguation='', label='', types='', abstract='')
            r.raise_for_status(); j = r.json(); break
        except Exception:
            time.sleep(10 * (i + 1))
    else:
        return dict(exists='lookup failed', redirect_to='', disambiguation='', label='', types='', abstract='')
    t = j.get('title', '').replace(' ', '_')
    ab = j.get('extract', '')
    return dict(exists='yes', redirect_to=t if t and t != title.replace(' ', '_') else '',
                disambiguation='YES' if j.get('type') == 'disambiguation' else '', label=j.get('title', ''),
                types=j.get('description', ''), abstract=(ab[:220] + '...') if len(ab) > 220 else ab)

def base(u): return re.sub(r'_\(.*\)$', '', u.rsplit('/', 1)[-1]).lower()

def hint(r, ia, ib):
    a, b = r['A'], r['B']; h = []
    for who, u, i in (('A', a, ia), ('B', b, ib)):
        if u == 'NIL': continue
        if i['exists'] == 'NO': h.append(f'{who}: no English Wikipedia page with this title (typo, renamed, or non-English page?)')
        if i['disambiguation']: h.append(f'{who}: URI is a disambiguation page (guidelines: pick one entity or NIL)')
        if '/ontology/' in u: h.append(f'{who}: a class, not an individual')
    if a == 'NIL' or b == 'NIL':
        who = 'B' if a == 'NIL' else 'A'; c = r[f'conf_{who}']
        h.append(f'NIL vs entity: {who} proposed an entity (confidence {c}); check whether the name clearly refers to it')
        if c == 'low': h.append(f'{who} itself was not sure')
    elif base(a) == base(b): h.append('same name, different qualifier (e.g. film vs series / year): which one did the user mean?')
    else: h.append('different entities')
    return '; '.join(h)

def main():
    adj = pd.read_excel(P, dtype=str).fillna('')
    sh = {w: pd.concat([pd.read_excel(B / f'gold/returned/annotation_sheet_{w}.xlsx', dtype=str)] +
                       ([pd.read_excel(B / f'gold/returned/addendum_sheet_{w}.xlsx', dtype=str)]
                        if (B / f'gold/returned/addendum_sheet_{w}.xlsx').exists() else [])).fillna('').set_index('pref_id')
          for w in 'AB'}
    rows = []
    prev = {x['pref_id']: x for x in adj.to_dict('records') if x.get('hint')}   # rows already looked up: reuse
    for _, r in adj.iterrows():
        r = r.to_dict()
        p = prev.get(r['pref_id'])
        if p and p['uri_A'] == r['uri_A'] and p['uri_B'] == r['uri_B']:
            rows.append(p); continue
        r['A'] = clean(r['uri_A']); r['B'] = clean(r['uri_B'])
        for w in 'AB':
            s = sh[w].loc[r['pref_id']]; r[f'conf_{w}'] = s.get('confidence', ''); r[f'notes_{w}'] = s.get('notes', '')
        ia, ib = info(r['A']), info(r['B'])
        for k, v in ia.items(): r[f'A_{k}'] = v
        for k, v in ib.items(): r[f'B_{k}'] = v
        r['hint'] = hint(r, ia, ib)
        rows.append(r); print(r['item_no'], '|', r['hint'][:100])
    out = pd.DataFrame(rows).drop(columns=['A', 'B'], errors='ignore')
    cols = ['item_no', 'pref_id', 'source', 'name', 'category', 'uri_A', 'conf_A', 'notes_A', 'uri_B', 'conf_B', 'notes_B', 'hint',
            'A_exists', 'A_redirect_to', 'A_disambiguation', 'A_label', 'A_types', 'A_abstract',
            'B_exists', 'B_redirect_to', 'B_disambiguation', 'B_label', 'B_types', 'B_abstract', 'final_uri']
    out = out[cols + [c for c in out.columns if c not in cols]]
    out['item_no'] = pd.to_numeric(out.item_no); out = out.sort_values('item_no')
    with pd.ExcelWriter(P, engine='openpyxl') as xw:
        out.to_excel(xw, index=False, sheet_name='adjudication')
        pd.DataFrame({'How to adjudicate': [
            'One row per item where annotators A and B disagree. Decide the single correct DBpedia URI, or NIL, and write it in final_uri.',
            'Use the annotator guidelines (current DBpedia/Wikipedia; the entity the user most likely meant; NIL if none or unclear).',
            'Columns A_* / B_* show what current English Wikipedia says about the page behind each proposed URI (dbr:X = Wikipedia page X): exists, redirect target, disambiguation page, title, short description (A_types/B_types), start of the summary. hint summarises it. They are aids, not decisions.',
            'final_uri may be A\'s URI, B\'s URI, NIL, or a third URI if both are wrong.',
            'System predictions are not shown on purpose, so the decision stays independent of the systems being evaluated.',
            'After filling final_uri, run pipeline/06_evaluate.py; it builds gold/gold_final.csv and keeps the entries in this file.']}
        ).to_excel(xw, index=False, sheet_name='instructions')
    print('written', P, len(out), 'rows')

if __name__ == '__main__':
    main()
