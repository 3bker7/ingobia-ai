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
cp "$SRC" ingobia-ai.apk
VN="$(python3 -c "import json;print(json.load(open('version.json')).get('versionName',''))")"
[ -n "$VN" ] && cp "$SRC" "ingobia-ai-$VN.apk"
sha256sum ingobia-ai.apk
echo "promoted $SRC to the published path"
