#!/bin/bash
# Probe alternative sources: Spotlight jar/model mirrors and a Wikipedia-search keyword baseline.
for u in \
  "https://databus.dbpedia.org/dbpedia/spotlight/spotlight-model" \
  "https://api.github.com/repos/dbpedia-spotlight/dbpedia-spotlight-model/releases/latest" \
  "https://github.com/dbpedia-spotlight/dbpedia-spotlight-model/releases" \
  "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=Chicago%20Bulls&srlimit=1&format=json" \
  "https://dbpedia.org/sparql?query=ASK%7B%7D" ; do
  code=$(curl -s -L -m 25 -o /tmp/alt.out -w '%{http_code}' -A 'ENSEF-revision/1.0' "$u")
  echo "$code  $u"
  [ "$code" = "200" ] && head -c 200 /tmp/alt.out | tr '\n' ' ' && echo
done
echo "RAM: $(sysctl -n hw.memsize | awk '{print $1/1073741824 " GB"}')"
