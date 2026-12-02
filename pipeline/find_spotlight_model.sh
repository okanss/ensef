#!/bin/bash
# Ask the DBpedia Databus for the download URLs of the English Spotlight model and test whether they respond.
Q='PREFIX dcat: <http://www.w3.org/ns/dcat#> PREFIX dct: <http://purl.org/dc/terms/> PREFIX databus: <https://dataid.dbpedia.org/databus#>
SELECT ?file ?url ?size WHERE { ?ds databus:artifact <https://databus.dbpedia.org/dbpedia/spotlight/spotlight-model> . ?ds dcat:distribution ?d . ?d databus:file ?file . ?d dcat:downloadURL ?url . OPTIONAL { ?d dcat:byteSize ?size } FILTER(CONTAINS(STR(?file), "_en")) } ORDER BY DESC(?file) LIMIT 5'
curl -s -m 60 -G https://databus.dbpedia.org/sparql --data-urlencode "query=$Q" -H 'Accept: text/csv' | tee /tmp/spotlight_model_urls.csv
echo "--- testing first URL"
url=$(sed -n '2p' /tmp/spotlight_model_urls.csv | cut -d, -f2 | tr -d '"')
[ -n "$url" ] && curl -s -I -L -m 30 "$url" | grep -iE '^HTTP|content-length|location' | head -6
echo "--- spotlight jar (Maven Central)"
curl -s -m 30 "https://repo1.maven.org/maven2/org/dbpedia/spotlight/rest/maven-metadata.xml" | head -c 400; echo
