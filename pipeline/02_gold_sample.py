"""Draw a stratified random gold-standard sample and create blind annotation sheets.

- 200 Facebook pages + 200 favorites/interests (fixed seed -> reproducible)
- two identical sheets (annotator A and B); annotators see ONLY name + category
- annotators fill: gold_uri (DBpedia resource or class URI, or NIL), kind (individual/class/NIL), notes
"""
import os
import pathlib, pandas as pd

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
SEED, N_PER_STRATUM = 20261202, 200
prefs = pd.read_csv(B / 'outputs/preferences.csv')
prefs = prefs[prefs['name'].astype(str).str.strip().str.len() > 0]
sample = (pd.concat([g.sample(n=min(N_PER_STRATUM, len(g)), random_state=SEED) for _, g in prefs.groupby('source')])
            .sample(frac=1, random_state=SEED)          # shuffle order so strata are mixed
            .reset_index(drop=True))
sample.insert(0, 'item_no', range(1, len(sample) + 1))
G = B / 'gold'; G.mkdir(exist_ok=True)
sample.to_csv(G / 'gold_sample_ids.csv', index=False)

sheet = sample[['item_no', 'pref_id', 'source', 'name', 'category']].copy()
sheet['gold_uri'] = ''           # e.g. http://dbpedia.org/resource/Chicago_Bulls  or  http://dbpedia.org/ontology/BasketballTeam
sheet['kind'] = ''               # individual | class | NIL
sheet['confidence'] = ''         # high | medium | low
sheet['notes'] = ''
for who in ['A', 'B']:
    with pd.ExcelWriter(G / f'annotation_sheet_{who}.xlsx') as xw:
        sheet.to_excel(xw, index=False, sheet_name='annotate')
        pd.DataFrame({'Guidelines': [
            'For each preference, find the single DBpedia entity that the user most likely meant.',
            'Use https://dbpedia.org/ (search) or the English Wikipedia page; a Wikipedia page X corresponds to http://dbpedia.org/resource/X.',
            'If the preference names a concrete thing (a band, a film, a team, a person, a place) -> kind = individual (dbr: resource URI).',
            'If it names a general concept or category (e.g. "basketball", "cooking", "rock music") -> use the DBpedia resource for that concept; kind = class only if it is a DBpedia ontology class (dbo:).',
            'If no DBpedia entity corresponds, or the text is unreadable/ambiguous beyond resolution -> gold_uri = NIL, kind = NIL.',
            'Use the category column as context. Do NOT run any entity-linking tool. Work independently from the other annotator.',
            'confidence: how sure you are (high/medium/low). Use notes for difficult cases.']}).to_excel(xw, index=False, sheet_name='guidelines')
print(sample.groupby('source').size().to_dict(), '->', G)
