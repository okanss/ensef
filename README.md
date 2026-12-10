# ENSEF: Enrichment and Semantification Framework for social-media preferences

[![DOI](https://zenodo.org/badge/DOI/10.5281/zenodo.24758956.svg)](https://doi.org/10.5281/zenodo.24758956)

Code, ontologies and SPARQL queries that accompany the article
"ENSEF" (O. Bursa, M. O. Ünalır), submitted to *Electronics* (MDPI).

## Contents

| Folder | What it contains |
|---|---|
| `ontologies/` | The ontologies of the MOF layers (Figure 1): `Profile.owl` (M1), `MetaProfile.owl` (M2), `facebookgraphapi.owl`, and the FOAF version that was used (`foaf.rdf`). |
| `queries/` | The SPARQL queries of the matching step: `tbox.rq` (TBox best match), `abox.rq` (ABox best match), `any.rq` (unrestricted, used in an ablation), `exact.rq` / `exact_kind.rq` (exact match with redirect resolution), `anc.rq` (hierarchy retrieval, `rdf:type`/`rdfs:subClassOf` path, Wikidata excluded). `{t}`, `{c}`, `{r}` and `{u}` are placeholders for the normalized preference text, class name, resource name and URI. |
| `pipeline/` | The Python re-implementation used for the revision experiments (see below). |
| `original_java/` | The original Java source (2016–2018, Jena 2.7.2 / ARQ 2.9.2, AllegroGraph client 4.12.2, RestFB 1.22.0). Credentials, access tokens and Facebook identifiers have been replaced with `REDACTED`. Third-party libraries are not included. |

## Pipeline

| Script | Step |
|---|---|
| `01_export_preferences.py` | Export preference names and categories from the MySQL dump (no user identifiers); counts behind Table 1 (recomputed column). |
| `01b_sports_fixed.py` | Parse the `sports` profile field as JSON (the original comma split produced 372 unmatchable fragments; 70 sports). |
| `02_gold_sample.py` | Draw the stratified gold-standard sample (200 pages + 200 favorites, seed 20261202) and create the two annotation sheets. |
| `02b_gold_replace_sports.py` | Replace the 11 sampled sports fragments by new draws from the corrected favorites (addendum items 401-411). |
| `gold_merge_replacements.py` | Merge the runs on the addendum items into the gold-sample result files. |
| `03_ensef.py` | Run ENSEF and its ablations (`--config full, dbpedia_only, dakick_only, exact_only, no_tbox_abox, no_hierarchy`) and ENSEF v2 (`v2_recall`: name variants; `v2_category`: category-based candidate selection; `v2`: both). `ENSEF_ENDPOINT` selects the SPARQL endpoint (e.g. a local DBpedia 2016-10 Virtuoso), `ENSEF_SUFFIX` the output suffix, `--workers` the number of parallel workers. |
| `wn_sim.py` | WordNet gloss cosine similarity used by `v2_category` (needs NLTK and WordNet 3.0 in `$ENSEF_HOME/wordnet/WordNet-3.0/dict`). |
| `04_baselines.py` | Baselines: DBpedia Spotlight threshold scan (public service or a local Spotlight 1.1 server via `SPOTLIGHT_URL`), REL, Wikipedia search. |
| `05_dakick_index.py` | Build the DAKICK full-text index (SQLite FTS5), the stand-in for AllegroGraph `fti:match`. |
| `06_evaluate.py` | Cohen's kappa, adjudication sheet, final gold standard, precision/recall/F1 with bootstrap CIs, depth-vs-correctness, error analysis (Tables 4-7). |
| `06b_adjudication_notes.py` | Adds blind adjudication aids to the adjudication sheet (Wikipedia status of each proposed URI; no system output). |
| `07_connectivity.py` | Connectivity of the matched preferences in the retrieved DBpedia subgraph (aggregated output only). |
| `08_success_variants.py` | Alternative Success Rate counting rules tested when trying to reproduce the original values. |
| `10_popularity.py` | Success Rate by preference popularity (Table 8). |
| `make_annotator_manual.py` | Builds the annotator manual. |

Set `ENSEF_HOME` to the working directory (default: the current directory). Requirements: Python 3.12, `pandas`, `requests`, `openpyxl`, `tabulate`, `python-docx`, `reportlab`, `nltk` (ENSEF v2), `pymysql` (database export and connectivity). SPARQL responses are cached in `outputs/cache/`.

## Data

The Facebook data set (7,129 users, collected only under the permissions that users granted to the study's Facebook application through Facebook Login) contains personal information and is **not** distributed. The DAKICK dump is not redistributed here either. The scripts document exactly how each table of the article was derived from them.

## License

MIT License (`LICENSE`) for all files in this repository.

## Versions

- **v1.1** (December 2026): ENSEF v2 (category-based candidate selection and name variants), local DBpedia 2016-10 and Spotlight 1.1 support, the corrected sports parsing, the final gold-standard evaluation with adjudication, and the scripts behind Tables 1 and 3-8 of the revised article.
- **v1.0** (December 2026): first release for the Electronics revision.
