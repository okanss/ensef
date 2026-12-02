# ENSEF: Enrichment and Semantification Framework for social-media preferences

[![DOI](https://zenodo.org/badge/DOI/10.5281/zenodo.24758957.svg)](https://doi.org/10.5281/zenodo.24758957)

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
| `01_export_preferences.py` | Export preference names and categories from the MySQL dump (no user identifiers). |
| `02_gold_sample.py` | Draw the stratified gold-standard sample (200 pages + 200 favorites, seed 20261202) and create the two annotation sheets. |
| `03_ensef.py` | Run ENSEF and its ablations (`--config full, dbpedia_only, dakick_only, exact_only, no_tbox_abox, no_hierarchy`). |
| `04_baselines.py` | Baselines: DBpedia Spotlight threshold scan, REL, Wikipedia search. |
| `05_dakick_index.py` | Build the DAKICK full-text index (SQLite FTS5), the stand-in for AllegroGraph `fti:match`. |
| `06_evaluate.py` | Cohen's kappa, adjudication, precision/recall/F1 with bootstrap CIs, depth-vs-correctness, error analysis. |
| `make_annotator_manual.py` | Builds the annotator manual. |

Set `ENSEF_HOME` to the working directory (default: the current directory). Requirements: Python 3.12, `pandas`, `requests`, `openpyxl`, `tabulate`, `python-docx`, `reportlab`. SPARQL responses are cached in `outputs/cache/`.

## Data

The Facebook data set (7,129 users, collected only under the permissions that users granted to the study's Facebook application through Facebook Login) contains personal information and is **not** distributed. The DAKICK dump is not redistributed here either. The scripts document exactly how each table of the article was derived from them.

## License

MIT License (`LICENSE`) for all files in this repository.
