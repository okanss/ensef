"""Replace the sports JSON fragments in the gold standard (fix of 2026-12-05).

11 favorites drawn by 02_gold_sample.py are fragments of the sports JSON list (e.g. '{"id":<page id>',
'"name":"Golf"}'; see 01b_sports_fixed.py). Each is replaced by a fresh random draw (same seed as 02_gold_sample.py) from
the CORRECTED favorite population: all favorites without the fragments, plus the 70 parsed sports (outputs/sports_fixed.csv),
excluding items already in the sample. The favorite stratum thus stays a uniform random sample of the corrected population.

The annotation sheets already sent to the annotators (400 items) are NOT changed. The annotators also receive
addendum sheets with the 11 replacement items, numbered 401-411, so they review 411 items in total; the 11 fragment items
are dropped from the scored gold standard, which has 400 items (389 original + 11 replacements, item_no 401-411).

Outputs: gold/gold_sample_ids.csv (the 400 scored items), gold/gold_addendum.csv (the 11 replacements),
gold/addendum_sheet_A.xlsx, gold/addendum_sheet_B.xlsx, gold/sports_replacement.csv (old -> new).
Backup of the original sample: gold/before_sports_fix/.
"""
import os
import pathlib, shutil
import pandas as pd

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.')); G = B / 'gold'
SEED = 20261202
FRAG = r'[{}\[\]]|"id"|"name"'
bk = G / 'before_sports_fix'; bk.mkdir(exist_ok=True)
for f in ['gold_sample_ids.csv', 'annotation_sheet_A.xlsx', 'annotation_sheet_B.xlsx']:
    if not (bk / f).exists(): shutil.copy2(G / f, bk / f)
orig = pd.read_csv(bk / 'gold_sample_ids.csv')           # always start from the original sample (idempotent)
bad = orig[(orig.category == 'sports') & orig.name.astype(str).str.contains(FRAG, regex=True)]
favs = pd.read_csv(B / 'outputs/all_favorites.csv')
favs = favs[~((favs.category == 'sports') & favs.name.astype(str).str.contains(FRAG, regex=True))]
pop = pd.concat([favs, pd.read_csv(B / 'outputs/sports_fixed.csv')], ignore_index=True)
pop = pop[pop['name'].astype(str).str.strip().str.len() > 0]
pop = pop[~pop.pref_id.isin(orig.pref_id) & ~pop.name.isin(orig.name)]
new = pop.sample(n=len(bad), random_state=SEED).reset_index(drop=True)
new.insert(0, 'item_no', range(401, 401 + len(new)))
new = new[list(orig.columns)]
log = pd.DataFrame({'old_item_no': bad.item_no.values, 'old_pref_id': bad.pref_id.values, 'old_name': bad['name'].values,
                    'new_item_no': new.item_no.values, 'new_pref_id': new.pref_id.values, 'new_name': new['name'].values,
                    'new_category': new.category.values})
scored = pd.concat([orig[~orig.pref_id.isin(bad.pref_id)], new], ignore_index=True)
scored.to_csv(G / 'gold_sample_ids.csv', index=False)
new.to_csv(G / 'gold_addendum.csv', index=False)
log.to_csv(G / 'sports_replacement.csv', index=False)

sheet = new[['item_no', 'pref_id', 'source', 'name', 'category']].copy()
for c in ['gold_uri', 'kind', 'confidence', 'notes']: sheet[c] = ''
guide = pd.read_excel(bk / 'annotation_sheet_A.xlsx', sheet_name='guidelines')
for who in ['A', 'B']:
    with pd.ExcelWriter(G / f'addendum_sheet_{who}.xlsx') as xw:
        sheet.to_excel(xw, index=False, sheet_name='annotate'); guide.to_excel(xw, index=False, sheet_name='guidelines')
print(log.to_string(index=False))
print('scored gold standard:', len(scored), scored.source.value_counts().to_dict(),
      '| sports fragments left:', int(((scored.category == 'sports') & scored.name.astype(str).str.contains(FRAG, regex=True)).sum()))
