"""Export the ENSEF candidate preferences from the local Facebook DB (facebookdb2017).

Output (no user identifiers):
  outputs/preferences.csv   pref_id, source, name, category, n_users
     source = 'page'      -> Facebook (group) page liked by users (table `page`, via page_fan_detailed2 as in ConvertUserTable)
     source = 'favorite'  -> free-text favorite from the user profile fields
                             (interests, movies, music, tv, sports), split exactly as in the original code
  outputs/dataset_stats.json  counts used to explain Table 1 / Sect. 5.1
"""
import os
import json, collections, pathlib
import pandas as pd, pymysql

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
OUT = B / 'outputs'; OUT.mkdir(exist_ok=True)
con = pymysql.connect(unix_socket=str(B / 'mysql/run/mysql.sock'), user='root', database='facebookdb2017', charset='utf8mb4')

stats = {}
q = lambda s: pd.read_sql(s, con)
stats['users'] = int(q('SELECT COUNT(*) n FROM user').n[0])
stats['pages'] = int(q('SELECT COUNT(*) n FROM page').n[0])
stats['page_fan_detailed_rows'] = int(q('SELECT COUNT(*) n FROM page_fan_detailed').n[0])
stats['page_fan_detailed_users'] = int(q('SELECT COUNT(DISTINCT uid) n FROM page_fan_detailed').n[0])
stats['page_fan_detailed_types'] = int(q('SELECT COUNT(DISTINCT type) n FROM page_fan_detailed').n[0])
stats['page_fan_detailed2_rows'] = int(q('SELECT COUNT(*) n FROM page_fan_detailed2').n[0])
stats['page_fan_detailed2_users'] = int(q('SELECT COUNT(DISTINCT uid) n FROM page_fan_detailed2').n[0])

# ---- pages (Facebook group pages) with number of distinct fans
pages = q("""SELECT p.page_id, p.name, p.type AS category,
                    (SELECT COUNT(DISTINCT f.uid) FROM page_fan_detailed2 f WHERE f.Page_id=p.page_id) AS n_users
             FROM page p""")
pages['source'] = 'page'
pages['pref_id'] = 'P' + pages.index.astype(str).str.zfill(6)

# ---- favorites (split exactly like seperatePreferences.java)
users = q('SELECT interests, movies, music, tv, sports FROM user')
fav_counter = collections.Counter(); fav_cat = {}; fav_pairs = 0; users_with_fav = 0
for _, r in users.iterrows():
    had = False
    for field in ['interests', 'movies', 'music', 'tv', 'sports']:
        v = r[field]
        if not isinstance(v, str) or not v: continue
        items = v.split(',') if field == 'sports' else v.split(', ')
        for it in items:
            it = it.strip()
            if not it: continue
            had = True; fav_pairs += 1
            fav_counter[it] += 1; fav_cat.setdefault(it, field)
    users_with_fav += had
favs = pd.DataFrame([{'name': k, 'category': fav_cat[k], 'n_users': v} for k, v in fav_counter.items()])
favs['source'] = 'favorite'
favs['pref_id'] = 'F' + favs.index.astype(str).str.zfill(6)
stats['favorite_user_item_pairs'] = fav_pairs
stats['favorite_distinct_items'] = len(favs)
stats['users_with_favorites'] = users_with_fav

prefs = pd.concat([pages[['pref_id', 'source', 'name', 'category', 'n_users']],
                   favs[['pref_id', 'source', 'name', 'category', 'n_users']]], ignore_index=True)
prefs.to_csv(OUT / 'preferences.csv', index=False)
stats['exported_pages'] = int((prefs.source == 'page').sum())
stats['exported_favorites'] = int((prefs.source == 'favorite').sum())
(OUT / 'dataset_stats.json').write_text(json.dumps(stats, indent=2))
print(json.dumps(stats, indent=2))
