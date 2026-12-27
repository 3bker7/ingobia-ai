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
# BEFORE ANYTHING LEAVES (main, 23 December): two keys in version.json have to agree - `patch`, the one the phone
# picks, and `patches`, the list - and the publish step used to check neither, so a release went out with `patch` still
# pointing at the patch from the version before (8.102/434, caught by the gate at 00:02 and fixed by hand). The rule
# belongs here, in the one place the files leave, not in the step that is supposed to remember to ask.
# AND THE TWO SETS NOBODY HERE WROTE (main, 23 December): a number we generate ourselves can tell us we improved;
# only a set nobody here wrote can tell us we did not break something. A regression there stops the release the
# same way a red suite does. It runs the code the build produced, not a rebuilt copy.
bash tools/external_gate.sh || { echo "STOP: an external set has a wrong action; nothing is published"; exit 1; }
# THE RECORDER'S CONDITIONS (main, 23 December): the first thing the release gate checks, before anything else.
python3 tools/recorder_gate.py --dex || { echo "STOP: the recorder's conditions do not hold; nothing is published"; exit 1; }
# THE REPO AND THE SITE MOVE TOGETHER (main, 23 December): the release that published 437 left version.json on main
# saying 435, and the only reason anyone noticed is that a person went looking. That is the fourth time two places
# that must agree were updated by different steps - the patch key, the orphan patch, the local build that overwrote
# the shipped binary, and this. So publishing commits version.json and the patches it names to main first: if that
# push fails, nothing is published, and there is no moment where the site is ahead of the repo.
echo "== writing version.json and the patches it names to main"
git add version.json patches/ 2>/dev/null || true
if git diff --cached --quiet; then
  echo "   nothing to commit: main already carries this version.json"
else
  git -c user.name=ingobia -c user.email=ingobia@users.noreply.github.com \
      commit -q -m "release: $(python3 -c "import json;d=json.load(open('version.json'));print(d['versionName']+' ('+str(d['versionCode'])+')')") published, and the manifest says so" \
    || { echo "STOP: the release commit failed; nothing is published" >&2; exit 1; }
fi
H="!f() { echo username=x-access-token; echo password=$GITHUB_TOKEN; }; f"
git -c credential.helper="$H" push origin HEAD:main \
  || { echo "STOP: version.json could not be pushed to main, so nothing is published (the site would be ahead of the repo)" >&2; exit 1; }
echo "   main carries this version.json"

python3 - <<'PYCHECK' || { echo "STOP: version.json and the files it names do not agree"; exit 1; }
import hashlib, json, os, sys
v = json.load(open('version.json', encoding='utf-8'))
code, name, sha = v.get('versionCode'), v.get('versionName'), v.get('sha256')
bad = []
def sha_of(p):
    h = hashlib.sha256()
    with open(p, 'rb') as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()
if not os.path.isfile('ingobia-ai.apk'):
    bad.append('ingobia-ai.apk is not here to publish')
elif sha_of('ingobia-ai.apk') != sha:
    bad.append('version.json sha256 is not the APK in this directory')
keys = []
if isinstance(v.get('patch'), dict):
    keys.append(('patch', v['patch']))
for i, x in enumerate(v.get('patches') or []):
    keys.append(('patches[%d]' % i, x))
if not keys:
    bad.append('version.json names no patch at all')
for where, x in keys:
    path = os.path.join('patches', str(x.get('url', '')).rsplit('/', 1)[-1])
    if not os.path.isfile(path):
        bad.append('%s: %s is not here' % (where, path))
        continue
    if sha_of(path) != x.get('sha256'):
        bad.append('%s: %s is not the file version.json records' % (where, path))
    if os.path.getsize(path) != x.get('size'):
        bad.append('%s: %s is not the size version.json records' % (where, path))
    if not x.get('fromName'):
        bad.append('%s: no fromName, so the patch gate cannot check it against the file it is made from' % where)
    if x.get('resultSha256') != sha:
        bad.append('%s: produces %s, not the file being published (%s)'
                   % (where, str(x.get('resultSha256'))[:12], str(sha)[:12]))
# and the one patch a phone on the oldest release picks is the one from 5.74 (main's rule, 22 December)
six = [x for w, x in keys if x.get('fromCode') == 106]
if not six:
    bad.append('no patch from 5.74 (106): the phone on the oldest release would download the whole file')
elif isinstance(v.get('patch'), dict) and v['patch'].get('fromCode') != 106:
    bad.append('the single patch a phone picks is not the one from 5.74 (106)')
for b in bad:
    print('  ' + b)
if bad:
    sys.exit(1)
print('publish check: %s (%s), %d patch key(s), all pointing at the file being published' % (name, code, len(keys)))
PYCHECK
# EVERY PATCH MUST REBUILD THE FILE BEING PUBLISHED (27 December: five broken patches went live because a
# base APK from the site was not the version it claimed). The check downloads each base with a cache-buster,
# applies the local patch, and refuses the release if the result is not the APK about to be published.
python3 tools/patch_rebuild.py ingobia-ai.apk || { echo 'STOP: a patch does not rebuild the file being published'; exit 1; }
# ONE STEP CLEANS BOTH (main, 23 December): the publish decided which patches reached the site but nothing pruned
# the repo, so the files grew with every release until PatchSizeTest went red on 14 files against a window of 12. The
# prune runs here, where a release is already being made, so the repo and the site cannot drift apart on this again.
python3 tools/prune_patches.py || { echo "STOP: the patch directory cannot be brought inside its window"; exit 1; }
cp index.html version.json ingobia-ai.apk "$SITE/"
for v in $(python3 -c "import json;print(' '.join(x.rsplit('-',1)[1][:-4] for x in json.load(open('version.json'))['previous']))"); do
  [ -f "ingobia-ai-$v.apk" ] && cp "ingobia-ai-$v.apk" "$SITE/"
  # a version in previous that the site cannot serve is a fallback that 404s: stop, do not publish it (22 December)
  [ -f "ingobia-ai-$v.apk" ] || { echo "STOP: version.json lists $v in previous and ingobia-ai-$v.apk is not here"; exit 1; }
done
# EVERY RELEASE ARCHIVES ITSELF (main, 27 December): nothing ever wrote ingobia-ai-<versionName>.apk, so 8.144 was
# named in previous with no file behind it and the patch gate compared a release with the one before the one before.
# The site carries this version's own name from now on, which is what the next release builds its patch from.
VN=$(python3 -c "import json;print(json.load(open('version.json'))['versionName'])")
PREV0=$(python3 -c "import json;print(json.load(open('version.json'))['previous'][0].rsplit('/',1)[-1].replace('ingobia-ai-','').replace('.apk',''))")
python3 tools/archive_release.py "$SITE" ingobia-ai.apk "$VN" "$PREV0" || { echo "STOP: the release did not archive itself"; exit 1; }
# NO FILE ON THE SITE THAT THE MANIFEST DOES NOT NAME (main, 23 December). The site was built by copying every
# patch in patches/, so ingobia-ai-106-436 stayed reachable after the rollback to 435: a file nobody points at, still
# served, and the gate found it. Two rules instead: only the patches version.json names are published, and a patch
# built for the version being published that version.json does not name stops the publish instead of being left.
python3 - "$SITE" <<'PYPATCHES' || { echo "STOP: patches/ and version.json do not agree"; exit 1; }
import json, os, shutil, sys
site = sys.argv[1]
v = json.load(open('version.json', encoding='utf-8'))
code = v.get('versionCode')
named = []
if isinstance(v.get('patch'), dict):
    named.append(v['patch'])
named += list(v.get('patches') or [])
files = []
for x in named:
    f = str(x.get('url', '')).rsplit('/', 1)[-1]
    if f and f not in files:
        files.append(f)
here = sorted(f for f in os.listdir('patches') if f.endswith('.bin'))
suffix = '-%s.bin' % code
orphans = [f for f in here if f.endswith(suffix) and f not in files]
if orphans:
    print('  a patch built for %s that version.json does not name: %s' % (code, ', '.join(orphans)))
    sys.exit(1)
left = [f for f in here if f not in files]
for f in files:
    shutil.copy(os.path.join('patches', f), os.path.join(site, 'patches', f))
print('patches published: %d named, %d left behind (%s)' % (len(files), len(left), ', '.join(left) if left else 'none'))
PYPATCHES
# THE CHECK THAT RAN FROM THE WRONG DIRECTORY (23 December): `cd "$SITE"` came before the manifest comparison, so
# `python3 tools/manifest_sync.py` looked for the tool inside the temp directory and died there - after the site had
# already been pushed. The check that decides whether a publish finished must not depend on where the shell is
# standing, so the repo path is captured and used absolutely.
REPO="$(pwd)"
cd "$SITE"
git init -q
git -c user.email=site@ingobia -c user.name=ingobia add -A
git -c user.email=site@ingobia -c user.name=ingobia commit -q -m "site $(sed -n 's/.*"versionName": "\([^"]*\)".*/\1/p' version.json | head -1)"
git push -q --force "https://$GITHUB_TOKEN@github.com/3bker7/ingobia-ai.git" HEAD:gh-pages
# AND IT IS REALLY THERE (main, 27 December): the archive and previous[0] are checked from the published branch, with
# retries, before this step is called done. A manifest that names a file nobody can download is a dead fallback.
REPO_FOR_VERIFY="$REPO" python3 - "$VN" <<'PYVERIFY' || { echo "STOP: the site does not serve the archive this release names"; exit 1; }
import json, sys, time, urllib.request
vn = sys.argv[1]
base = 'https://raw.githubusercontent.com/3bker7/ingobia-ai/gh-pages/'
def head(url, want_sha=None, tries=8):
    import hashlib
    for i in range(tries):
        try:
            r = urllib.request.Request(url + '?x=%d' % int(time.time() * 1000))
            with urllib.request.urlopen(r, timeout=40) as h:
                blob = h.read()
            if h.status == 200 and len(blob) > 1000000:
                if want_sha and hashlib.sha256(blob).hexdigest() != want_sha:
                    time.sleep(3); continue
                return len(blob)
        except Exception:
            pass
        time.sleep(3)
    return 0
import hashlib, os
want = [('ingobia-ai-%s.apk' % vn, None)]
try:
    v = json.loads(urllib.request.urlopen(base + 'version.json?x=%d' % int(time.time() * 1000), timeout=20).read().decode())
    p0 = v['previous'][0].rsplit('/', 1)[-1]
    local = os.path.join(os.environ.get('REPO_FOR_VERIFY', '.'), p0)
    want.append((p0, hashlib.sha256(open(local, 'rb').read()).hexdigest() if os.path.isfile(local) else None))
except Exception as e:
    print('  the published manifest could not be read (%s)' % e.__class__.__name__)
bad = 0
for name, sh in want:
    n = head(base + name, sh)
    print('  %s %s' % (name, ('%d bytes%s' % (n, ', sha matches' if sh else '')) if n else 'NOT SERVED OR WRONG BYTES'))
    if not n:
        bad += 1
sys.exit(1 if bad else 0)
PYVERIFY
# AND PROVE IT AFTERWARDS: the site is what a phone reads, so the comparison runs against the live manifest and
# waits for the CDN. A publish that leaves the two disagreeing is a publish that did not finish.
python3 "$REPO/tools/manifest_sync.py" --wait 180 || { echo "STOP: the site and the repo disagree about what a phone installs" >&2; exit 1; }
echo "published $(du -sh . | cut -f1) to gh-pages"
# the site is built in a temp dir and the temp dir was never removed: twelve of them held 3 GB of the box by
# 22 December, and the box ran out of room. Clean up after a successful publish.
cd /
rm -rf "$SITE"
