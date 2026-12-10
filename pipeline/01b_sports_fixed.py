"""Sports favorites, parsed correctly (fix of 2026-12-05).

The `sports` profile field is a JSON list such as [{"id":<page id>,"name":"Basketball"}, ...]. The original code
(seperatePreferences.java), and 01_export_preferences.py which copies it, split it on ',' and so produced fragments such as
'{"id":<page id>' and '"name":"Basketball"}' that cannot be matched. Here the JSON is parsed and the "name" values
are kept.

preferences.csv / all_favorites.csv are NOT changed (the gold sample and the online run refer to their pref_ids).
Output: outputs/sports_fixed.csv (pref_id S000000..., source, name, category='sports', n_users), no user identifiers,
        outputs/sports_fixed_stats.json.
"""
import os
import collections, csv, json, pathlib, re
import pymysql

B = pathlib.Path(os.environ.get('ENSEF_HOME', '.'))
con = pymysql.connect(unix_socket=str(B / 'mysql/run/mysql.sock'), user='root', database='facebookdb2017', charset='utf8mb4')
c = con.cursor(); c.execute("SELECT sports FROM user WHERE sports IS NOT NULL AND sports <> ''")
cnt = collections.Counter(); bad = 0; users = 0
for (v,) in c.fetchall():
    try:
        items = json.loads(v)
    except Exception:
        bad += 1; continue
    names = {(it.get('name') or '').strip() for it in items if isinstance(it, dict)}
    names.discard(''); users += 1
    for n in names: cnt[n] += 1
rows = [{'pref_id': f'S{i:06d}', 'source': 'favorite', 'name': n, 'category': 'sports', 'n_users': k}
        for i, (n, k) in enumerate(sorted(cnt.items(), key=lambda kv: (-kv[1], kv[0])))]
with open(B / 'outputs/sports_fixed.csv', 'w', newline='', encoding='utf-8') as fh:
    w = csv.DictWriter(fh, fieldnames=list(rows[0])); w.writeheader(); w.writerows(rows)
old = [r for r in csv.DictReader(open(B / 'outputs/all_favorites.csv', encoding='utf-8')) if r['category'] == 'sports']
frag = [r for r in old if re.search(r'[{}\[\]]|"id"|"name"', r['name'])]
stats = {'users_with_sports': users, 'unparseable_fields': bad, 'distinct_sports_parsed': len(rows),
         'user_sport_pairs': sum(cnt.values()), 'old_sports_items': len(old), 'old_sports_fragments': len(frag)}
(B / 'outputs/sports_fixed_stats.json').write_text(json.dumps(stats, indent=2)); print(json.dumps(stats, indent=2))
print('top:', [(r['name'], r['n_users']) for r in rows[:15]])
