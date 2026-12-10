"""Success Rate of ENSEF on all Facebook pages under two counting rules (reviewer question on how the 80.8% was obtained).

  name only          : the page NAME is matched (searchDBpediaABOXTBOXSeperated / freeTextMatch on the name) - outputs of 03_ensef.py
  name or type/cat.  : as in the original pipeline (ConvertUserTable.java l.2886-2985), every page is also linked to its
                       Facebook page TYPE (e.g. 'MUSICIAN/BAND') and its Facebook CATEGORIES, which are semantified with the
                       same DAKICK + DBpedia functions; a page counts as matched if its name, its type or one of its
                       categories is matched.
Endpoint: ENSEF_ENDPOINT (default public DBpedia); input run file and suffix as arguments. Output: aggregated JSON only.
"""
import os
import argparse, csv, importlib.util, json, pathlib, re, sys
import pymysql

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
spec = importlib.util.spec_from_file_location('ensef', B / 'pipeline/03_ensef.py'); E = importlib.util.module_from_spec(spec); spec.loader.exec_module(E)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--run', default=str(B / 'outputs/runs/ensef_full_all_pages.csv'))
    ap.add_argument('--tag', default='public')
    a = ap.parse_args()
    con = pymysql.connect(unix_socket=str(B / 'mysql/run/mysql.sock'), user='root', database='facebookdb2017', charset='utf8mb4')
    c = con.cursor(); c.execute('SELECT name, type, categories FROM page')        # same order as 01_export_preferences.py
    pages = c.fetchall()
    run = {r['pref_id']: r for r in csv.DictReader(open(a.run, encoding='utf-8'))}
    prefs = [p for p in csv.DictReader(open(B / 'outputs/preferences.csv', encoding='utf-8')) if p['source'] == 'page']
    assert len(prefs) == len(pages)
    memo = {}
    def matched(text):
        text = (text or '').strip()
        if not text: return False
        if text not in memo:
            r = E.run_one(text, 'full'); memo[text] = bool(r['predicted_uri'])
        return memo[text]
    n_name = n_any = n_type_only = n_cat = 0; by_type = {}
    for p, (name, ptype, cats) in zip(prefs, pages):
        nm = bool(run[p['pref_id']]['predicted_uri'])
        catnames = re.findall(r'"name""([^"]+)"', cats or '')
        tm = matched(ptype); cm = any(matched(x) for x in catnames)
        n_name += nm; n_any += (nm or tm or cm); n_cat += (nm or cm); n_type_only += (not nm and (tm or cm))
        t = by_type.setdefault(ptype or '', [0, 0, 0]); t[0] += 1; t[1] += nm; t[2] += (nm or tm or cm)
    N = len(prefs)
    out = {'run': a.run, 'endpoint': E.ENDPOINT, 'pages': N,
           'success_name_only': n_name / N, 'success_name_or_category': n_cat / N, 'success_name_or_type_or_category': n_any / N,
           'pages_matched_only_through_type_or_category': n_type_only,
           'distinct_types_or_categories_queried': len(memo), 'types_or_categories_matched': sum(memo.values()),
           'top_types': {k: {'pages': v[0], 'name_only': v[1] / v[0], 'name_or_type': v[2] / v[0]}
                         for k, v in sorted(by_type.items(), key=lambda kv: -kv[1][0])[:15]}}
    p = B / f'outputs/success_variants_{a.tag}.json'; p.write_text(json.dumps(out, indent=2)); print(json.dumps(out, indent=2)); print('written', p)

if __name__ == '__main__':
    main()
