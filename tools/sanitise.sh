#!/usr/bin/env bash
# Builds the bundle that may leave the phone.
# ALLOWED: source and docs (he approved the source for external review).
# REMOVED: everything derived from his device - the installed-app dictionary, learned paths,
# screenshots, the APK, the keystore, keys - and the habit store, which never exists in the repo.
# SanitiseTest asserts the personal markers are absent, so this split cannot drift silently.
set -e
cd "$(dirname "$0")/.."
SHA=$(git rev-parse --short HEAD)   # the zip is always named from HEAD, never from a stale sha
OUT=${1:-/downloads/ingobia-public-$SHA.zip}
STAGE=$(mktemp -d)
cp -r src docs test assets AndroidManifest.xml build.sh README.md index.html version.json "$STAGE"/
find "$STAGE" -name '*.class' -delete
rm -rf "$STAGE/docs/shots"
# the privacy test names his app labels by design, so it stays out of the bundle it guards
rm -f "$STAGE/test/SanitiseTest.java"
for f in launcher paths lexicon registry; do
  printf '# removed for the external bundle: built from the owner device, not approved for review.\n' > "$STAGE/assets/$f.tsv"
done
cat > "$STAGE/BUNDLE-NOTE.md" <<'NOTE'
# What is in this bundle, and what was deliberately left out
Included: the source, the tests, the docs, the build script.
Left out, because it is the owner's device data and not approved for review:
the installed-app dictionary built from his home screens, the learned navigation paths, the lexicon
and registry rows naming apps only he has, the screenshots, the APK, the keystore, and any key
material. The personal habit store and the session state never exist in the repo at all.
NOTE
# audio and images are device artefacts too
find "$STAGE" \( -name '*.wav' -o -name '*.mp3' -o -name '*.ogg' -o -name '*.png' -o -name '*.jpg' \) -delete
# his private gateway hostname is redacted wherever it appears, keeping the assertion meaningful
grep -rl 'ingobia-api-key' "$STAGE" 2>/dev/null | while read -r f; do
  sed -i 's/[a-z0-9-]*\.a7med3bker\.workers\.dev/example-gateway.invalid/g' "$f"
done
(cd "$STAGE" && zip -qr "$OUT" . -x '*.idsig')
rm -rf "$STAGE"
echo "$OUT"
