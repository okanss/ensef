#!/bin/bash
# Probe alternative public addresses of DBpedia Spotlight and DBpedia Lookup (one request each).
for u in \
  "https://api.dbpedia-spotlight.org/en/annotate?text=Chicago%20Bulls&confidence=0.0&support=1" \
  "http://api.dbpedia-spotlight.org/en/annotate?text=Chicago%20Bulls&confidence=0.0&support=1" \
  "https://model.dbpedia-spotlight.org/en/annotate?text=Chicago%20Bulls&confidence=0.0&support=1" \
  "http://model.dbpedia-spotlight.org/en/annotate?text=Chicago%20Bulls&confidence=0.0&support=1" \
  "https://demo.dbpedia-spotlight.org/rest/annotate?text=Chicago%20Bulls&confidence=0.0&support=1" \
  "https://lookup.dbpedia.org/api/search?query=Chicago%20Bulls&maxResults=1&format=JSON" \
  "http://lookup.dbpedia.org/api/search?query=Chicago%20Bulls&maxResults=1&format=JSON" \
  "https://lookup.dbpedia.org/api/search/KeywordSearch?QueryString=Chicago%20Bulls&MaxHits=1" \
  "https://downloads.dbpedia-spotlight.org/" ; do
  code=$(curl -s -m 25 -o /tmp/ep.out -w '%{http_code}' -H 'Accept: application/json' "$u")
  echo "$code  $u"
  [ "$code" = "200" ] && head -c 160 /tmp/ep.out && echo
done
