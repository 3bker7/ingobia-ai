#!/bin/sh
# Publish the site from a single-commit gh-pages branch.
#
# MAIN INSTRUCTION, 21 December: the site is published from its own branch and that branch's history is thrown away
# on every release, so nothing accumulates. The code branch keeps no APK and no patch file; the base APK the patches
# are built from comes from the site itself (tools/patch_gate.py already downloads it).
#
# usage: GITHUB_TOKEN=... sh tools/publish_site.sh
set -e
cd "$(dirname "$0")/.."
: "${GITHUB_TOKEN:?set GITHUB_TOKEN}"
SITE=$(mktemp -d)
mkdir -p "$SITE/patches"
cp index.html version.json ingobia-ai.apk "$SITE/"
for v in $(python3 -c "import json;print(' '.join(x.rsplit('-',1)[1][:-4] for x in json.load(open('version.json'))['previous']))"); do
  [ -f "ingobia-ai-$v.apk" ] && cp "ingobia-ai-$v.apk" "$SITE/"
  # a version in previous that the site cannot serve is a fallback that 404s: stop, do not publish it (22 December)
  [ -f "ingobia-ai-$v.apk" ] || { echo "STOP: version.json lists $v in previous and ingobia-ai-$v.apk is not here"; exit 1; }
done
cp patches/*.bin "$SITE/patches/"
cd "$SITE"
git init -q
git -c user.email=site@ingobia -c user.name=ingobia add -A
git -c user.email=site@ingobia -c user.name=ingobia commit -q -m "site $(sed -n 's/.*"versionName": "\([^"]*\)".*/\1/p' version.json | head -1)"
git push -q --force "https://$GITHUB_TOKEN@github.com/3bker7/ingobia-ai.git" HEAD:gh-pages
echo "published $(du -sh . | cut -f1) to gh-pages"
# the site is built in a temp dir and the temp dir was never removed: twelve of them held 3 GB of the box by
# 22 December, and the box ran out of room. Clean up after a successful publish.
cd /
rm -rf "$SITE"
