#!/bin/bash
# List versions/files of the Spotlight model artifact on the Databus and test the English model download.
curl -s -L -m 60 -H 'Accept: text/turtle' https://databus.dbpedia.org/dbpedia/spotlight/spotlight-model > /tmp/sm.ttl
echo "versions:"; grep -oE 'spotlight-model/[0-9][0-9.\-]+' /tmp/sm.ttl | sort -u | tail -5
v=$(grep -oE 'spotlight-model/[0-9][0-9.\-]+' /tmp/sm.ttl | sort -u | tail -1)
echo "latest: $v"
curl -s -L -m 60 -H 'Accept: text/turtle' "https://databus.dbpedia.org/dbpedia/spotlight/$v" > /tmp/smv.ttl
echo "files (en):"; grep -oE '<[^>]*_en[^>]*>' /tmp/smv.ttl | sort -u | head -8
echo "downloadURLs:"; grep -iE 'downloadURL' /tmp/smv.ttl | grep -i '_en' | head -5
u=$(grep -iE 'downloadURL' /tmp/smv.ttl | grep -i '_en' | grep -oE 'https?://[^> ]+' | head -1)
echo "test: $u"; [ -n "$u" ] && curl -s -I -L -m 40 "$u" | grep -iE '^HTTP|content-length' | head -6
