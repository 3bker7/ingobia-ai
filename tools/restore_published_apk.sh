#!/usr/bin/env bash
# Put the published binary back in the tree, from the site, checked against the manifest.
#
#   tools/restore_published_apk.sh
#
# Needed on 23 December after a local build overwrote ingobia-ai.apk and ReleaseTest went red: the file was right
# and the tree was wrong. Doing that by hand is a judgement call at nine in the morning; this is the same thing
# with the sha checked, and it refuses to install anything the manifest does not name.
set -e
cd "$(dirname "$0")/.."
URL="$(python3 -c "import json;print(json.load(open('version.json')).get('apk',''))")"
WANT="$(python3 -c "import json;print(json.load(open('version.json')).get('sha256',''))")"
[ -n "$URL" ] && [ -n "$WANT" ] || { echo "version.json names no apk or no sha" >&2; exit 1; }
TMP="$(mktemp)"
curl -sSL --max-time 180 -o "$TMP" "$URL"
GOT="$(sha256sum "$TMP" | cut -d' ' -f1)"
if [ "$GOT" != "$WANT" ]; then
  echo "STOP: the site served $GOT and version.json names $WANT" >&2
  echo "Nothing was installed. Either the site is behind the manifest or the manifest is ahead of the site." >&2
  rm -f "$TMP"; exit 1
fi
cp "$TMP" ingobia-ai.apk
rm -f "$TMP"
sha256sum ingobia-ai.apk
echo "restored the published binary named by version.json"
