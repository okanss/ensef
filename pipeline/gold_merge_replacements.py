"""Merge the runs on the 11 replacement items (gold/gold_addendum.csv) into every gold-sample output.

For each outputs/runs/<run>_gold_sample_ids<suffix>.csv: the rows of the replaced items (old pref_ids) are removed and the
rows of <run>_gold_addendum<suffix>.csv are added; rows are written in gold-sample order. If a system was not rerun,
the new items get error='not_run_after_sports_fix'. Originals are backed up in outputs/runs/before_sports_fix/ (once).
"""
import os
import csv, glob, pathlib, shutil

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.')); R = B / 'outputs/runs'
rep = list(csv.DictReader(open(B / 'gold/sports_replacement.csv', encoding='utf-8')))
old_ids = {r['old_pref_id'] for r in rep}
gold = list(csv.DictReader(open(B / 'gold/gold_sample_ids.csv', encoding='utf-8')))
order = {g['pref_id']: i for i, g in enumerate(gold)}
new_items = [g for g in gold if g['pref_id'] in {r['new_pref_id'] for r in rep}]
bk = R / 'before_sports_fix'; bk.mkdir(exist_ok=True)
for f in sorted(glob.glob(str(R / '*_gold_sample_ids*.csv'))):
    p = pathlib.Path(f)
    if p.stem.endswith('_wn'): continue                       # derived files: regenerate with 09_wordnet_variants.py
    if not (bk / p.name).exists(): shutil.copy2(p, bk / p.name)
    rows = list(csv.DictReader(open(bk / p.name, encoding='utf-8')))
    if not rows: print(f'EMPTY     {p.name} (no rows - service never answered; left as is)'); continue
    fields = list(rows[0])
    rows = [r for r in rows if r['pref_id'] not in old_ids]
    rp = R / p.name.replace('_gold_sample_ids', '_gold_addendum')
    if rp.exists():
        add = list(csv.DictReader(open(rp, encoding='utf-8'))); status = 'merged'
    else:
        add = [{k: it.get(k, '') for k in ['pref_id', 'source', 'name', 'category']} | {'error': 'not_run_after_sports_fix'} for it in new_items]
        status = 'NOT RERUN'
    rows += [{k: a.get(k, '') for k in fields} for a in add]
    rows.sort(key=lambda r: order.get(r['pref_id'], 10**6))
    assert len(rows) == 400 and {r['pref_id'] for r in rows} == set(order), p.name
    with open(p, 'w', newline='', encoding='utf-8') as fh:
        w = csv.DictWriter(fh, fieldnames=fields); w.writeheader(); w.writerows(rows)
    m = sum(1 for r in rows if r['predicted_uri']); e = sum(1 for r in rows if r['error'])
    print(f'{status:9s} {p.name:55s} matched={m} ({100*m/400:.1f}%) errors={e}')
