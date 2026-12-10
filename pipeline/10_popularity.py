"""Success Rate of ENSEF by preference popularity (number of users who hold the preference).

Input: ENSEF (config full) on all preferences against the local DBpedia 2016-10 release
  outputs/runs/ensef_full_all_pages_dbp2016.csv, ensef_full_all_favorites_dbp2016.csv, ensef_full_sports_fixed_dbp2016.csv
Favorites are counted with the sports fix (01b_sports_fixed.py): the 372 sports JSON fragments are replaced by the 70
parsed sports. Popularity = n_users from outputs/preferences.csv (pages: distinct fans; favorites: users listing the item).
Output: outputs/popularity_breakdown.json (aggregates only) and a LaTeX table body on stdout.
"""
import os
import csv, json, pathlib, re

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.')); R = B / 'outputs/runs'
FRAG = re.compile(r'[{}\[\]]|"id"|"name"')
BINS = [('1', 1, 1), ('2--4', 2, 4), ('5--19', 5, 19), ('$\\geq$20', 20, 10**9)]
nu = {r['pref_id']: int(r['n_users'] or 0) for r in csv.DictReader(open(B / 'outputs/preferences.csv', encoding='utf-8'))}
nu |= {r['pref_id']: int(r['n_users']) for r in csv.DictReader(open(B / 'outputs/sports_fixed.csv', encoding='utf-8'))}
rd = lambda f: list(csv.DictReader(open(R / f, encoding='utf-8')))
sets = {'pages': rd('ensef_full_all_pages_dbp2016.csv'),
        'favorites': [r for r in rd('ensef_full_all_favorites_dbp2016.csv') if not (r['category'] == 'sports' and FRAG.search(r['name']))]
                     + rd('ensef_full_sports_fixed_dbp2016.csv')}
out = {}
for s, rows in sets.items():
    out[s] = {'items': len(rows), 'matched': sum(1 for r in rows if r['predicted_uri']), 'bins': {}}
    for lab, lo, hi in BINS:
        sub = [r for r in rows if lo <= nu[r['pref_id']] <= hi]
        m = sum(1 for r in sub if r['predicted_uri'])
        out[s]['bins'][lab] = {'items': len(sub), 'share': len(sub) / len(rows), 'matched': m, 'rate': m / len(sub) if sub else 0}
(B / 'outputs/popularity_breakdown.json').write_text(json.dumps(out, indent=2))
print(json.dumps(out, indent=1))
for lab, _, _ in BINS:
    p, f = out['pages']['bins'][lab], out['favorites']['bins'][lab]
    print(f"{lab} & {p['items']:,} ({100*p['share']:.1f}\\%) & {100*p['rate']:.1f}\\% & {f['items']:,} ({100*f['share']:.1f}\\%) & {100*f['rate']:.1f}\\%\\\\".replace(',', '{,}'))
p, f = out['pages'], out['favorites']
print(f"All & {p['items']:,} & {100*p['matched']/p['items']:.1f}\\% & {f['items']:,} & {100*f['matched']/f['items']:.1f}\\%\\\\".replace(',', '{,}'))
