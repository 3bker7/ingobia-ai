#!/usr/bin/env bash
# Put a build at the published path, on purpose.
#
#   tools/promote_build.sh build/ingobia-ai.apk
#
# A build writes into build/ and never here (main, 23 December): before that rule, any local build replaced the
# artifact version.json names, and the file in the tree could stop being the file on the site without anyone
# deciding it. This is that decision, made once, with the sha printed and checked against the manifest.
set -e
cd "$(dirname "$0")/.."
SRC="${1:-build/ingobia-ai.apk}"
[ -f "$SRC" ] || { echo "no build at $SRC" >&2; exit 1; }
REAL="$(sha256sum "$SRC" | cut -d' ' -f1)"
DECLARED="$(python3 - <<'PY'
import json
try:
    print(json.load(open('version.json')).get('sha256', ''))
except Exception:
    print('')
PY
)"
if [ -n "$DECLARED" ] && [ "$REAL" != "$DECLARED" ]; then
  echo "STOP: this build is $REAL and version.json names $DECLARED." >&2
  echo "A release names its own binary: write the new sha into version.json first, or promote the build the" >&2
  echo "manifest already names. Promoting a binary the manifest does not name is how a site serves the wrong file." >&2
  exit 1
fi
# THE BINARY MUST BE THIS TREE'S BINARY (26 December): a manifest that names the sha of a build made from a
# different tree is how 466 shipped 465's Home.java with every gate green. The source's own Arabic strings are
# the proof: a literal the source carries and the binary does not is a binary that is not this tree's.
python3 tools/apk_proof.py "$SRC" || {
  echo "STOP: this binary does not carry the Arabic text this tree carries. It was not built from these files." >&2
  exit 1
}
# THE NUMBER INSIDE THE BINARY IS THE NUMBER IN THE MANIFEST (main, 27 December). 473 was published as a file
# whose manifest said 8.141 and whose insides said 8.140: every hash check passed, because the hash was taken
# from the file itself. A phone on 472 then could not update, and a phone on 471 was told 8.141 and given 8.140.
AAPT2="${ANDROID_HOME:-$HOME/android-sdk}/build-tools/34.0.0/aapt2"
if [ -x "$AAPT2" ]; then
  BADGE="$("$AAPT2" dump badging "$SRC" 2>/dev/null | head -1)"
  APK_CODE="$(echo "$BADGE" | sed -n "s/.*versionCode='\([0-9]*\)'.*/\1/p")"
  APK_NAME="$(echo "$BADGE" | sed -n "s/.*versionName='\([^']*\)'.*/\1/p")"
  VJ_CODE="$(python3 -c "import json;print(json.load(open('version.json')).get('versionCode',''))")"
  VJ_NAME="$(python3 -c "import json;print(json.load(open('version.json')).get('versionName',''))")"
  if [ "$APK_CODE" != "$VJ_CODE" ] || [ "$APK_NAME" != "$VJ_NAME" ]; then
    echo "STOP: the binary says $APK_CODE ($APK_NAME) and version.json says $VJ_CODE ($VJ_NAME)." >&2
    echo "A manifest that names a version the file does not carry is a phone that cannot update: it is told" >&2
    echo "there is nothing newer, or given the version it already has. Rebuild after the manifest is written." >&2
    exit 1
  fi
  echo "the binary itself says $APK_CODE ($APK_NAME), and version.json agrees"
fi
cp "$SRC" ingobia-ai.apk
VN="$(python3 -c "import json;print(json.load(open('version.json')).get('versionName',''))")"
[ -n "$VN" ] && cp "$SRC" "ingobia-ai-$VN.apk"
sha256sum ingobia-ai.apk
echo "promoted $SRC to the published path"
