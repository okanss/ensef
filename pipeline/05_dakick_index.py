"""Build a full-text index over the DAKICK knowledge graph (replacement for the AllegroGraph fti:match index).

Source : raw/dakick/DAKICK_APRIL2016.nt   (April 2016 dump of the combined repository)
Scope  : only DAKICK entities (subjects in http://semantic.dakick.com/...) -> 3,012,778 unique triples, which matches
         the 3,013,764 triples reported in the paper. Facebook pages/persons stored in the same repository are EXCLUDED,
         so a preference cannot match its own Facebook page.
Indexed: literal values of the textual properties name, description, text, dc:description, foaf:nick.
Query  : phrase match; candidates ranked by the number of matching triples (COUNT), as in freeTextMatch().
Output : outputs/dakick_fts.sqlite  (FTS5 table t(subject, predicate, value)) + outputs/dakick_index_stats.json
"""
import os
import json, pathlib, re, sqlite3

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
SRC = B / 'raw/dakick/DAKICK_APRIL2016.nt'
DB = B / 'outputs/dakick_fts.sqlite'
TEXT_PREDS = {'http://semantic.dakick.com/resource/name', 'http://semantic.dakick.com/resource/description',
              'http://semantic.dakick.com/resource/text', 'http://purl.org/dc/elements/1.1/description',
              'http://xmlns.com/foaf/0.1/nick'}
LINE = re.compile(r'^<([^>]+)>\s+<([^>]+)>\s+"((?:[^"\\]|\\.)*)"')

def unescape(s):
    try: return json.loads('"' + s + '"')
    except Exception: return s.replace('\\"', '"').replace('\\\\', '\\')

if DB.exists(): DB.unlink()
con = sqlite3.connect(DB)
con.execute("CREATE VIRTUAL TABLE t USING fts5(subject UNINDEXED, predicate UNINDEXED, value, tokenize='unicode61 remove_diacritics 2')")
seen, n_dakick, n_indexed, batch = set(), 0, 0, []
with open(SRC, encoding='utf-8', errors='replace') as f:
    for line in f:
        if line in seen: continue
        seen.add(line)
        if not line.startswith('<http://semantic.dakick.com/'): continue
        n_dakick += 1
        m = LINE.match(line)
        if not m or m.group(2) not in TEXT_PREDS: continue
        batch.append((m.group(1), m.group(2).rsplit('/', 1)[-1], unescape(m.group(3))))
        if len(batch) >= 20000:
            con.executemany('INSERT INTO t VALUES (?,?,?)', batch); n_indexed += len(batch); batch = []
if batch: con.executemany('INSERT INTO t VALUES (?,?,?)', batch); n_indexed += len(batch)
con.commit()
stats = {'unique_lines_in_dump': len(seen), 'dakick_triples': n_dakick, 'indexed_text_triples': n_indexed,
         'indexed_predicates': sorted(TEXT_PREDS)}
(B / 'outputs/dakick_index_stats.json').write_text(json.dumps(stats, indent=2))
print(json.dumps(stats, indent=2))
