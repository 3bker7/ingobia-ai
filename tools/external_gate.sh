#!/usr/bin/env bash
# The two sets nobody here wrote, as a gate rather than a number somebody remembers to take.
#
#   tools/external_gate.sh
#
# main's rule, 23 December: every release runs both sets, and a regression there blocks the release the same way a
# red suite does. A number we generate ourselves can tell us we improved; only a set nobody here wrote can tell us we
# did not break something.
#
#   data/corpus/foreign-eg.tsv     816 Egyptian commands, Kandil7/egyptian-voice-commands, MIT
#   data/corpus/foreign-blind.tsv  151 rows of that dataset's own eval and test splits, never tuned on
#
# Both are read through the shipped path (tools/ForeignOut) and scored by tools/foreign_score.py, which carries every
# exception in writing. The gate fails on any wrong action; questions are not failures - an honest question is the
# safe answer - but the count is printed so it can be watched.
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$HOME/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/android-sdk}}"
JAR="$(ls "$SDK"/platforms/*/android.jar 2>/dev/null | sort -V | tail -1)"
[ -f "$JAR" ] || { echo "no android.jar under $SDK" >&2; exit 1; }
LIBS="$JAR:app-libs/vosk-classes.jar:app-libs/jna-classes.jar:app-libs/tess-classes.jar"
if [ ! -d build/classes ]; then
  echo "build/classes is missing: run ./build.sh first (the gate measures the code the build produces)" >&2
  exit 1
fi
OUTDIR="build/external-gate"
# NO NUMBER WITHOUT THE COMMIT IT CAME FROM (main, 31 December): «كل رقم البوابة بيطبعه لازم يبدأ بهاش الكوميت اللي اتبنى
# منه، ولو الهاش مش HEAD → البوابة تفشل ومتطبعش رقم خالص. الرقم بلا هاش مش رقم.» Two days running a gate number came out
# of classes older than the commit it was reported for. Every class directory the gate reads is checked here, before a
# single count is printed, and the check exits non-zero with both hashes when the stamp is missing, dirty or not HEAD.
python3 tools/test_build_stamp.py || {
  echo "STOP: the hash guard cannot fail; no number is printed with it" >&2; exit 1; }
python3 tools/build_stamp.py --check build/classes || {
  echo "EXTERNAL GATE: FAIL - build/classes is not HEAD's code; nothing is measured and no number is printed" >&2; exit 1; }
if [ -d out-test ]; then
  python3 tools/build_stamp.py --check out-test || {
    echo "EXTERNAL GATE: FAIL - out-test is not HEAD's code; nothing is measured and no number is printed" >&2; exit 1; }
fi
HASH="$(git rev-parse --short=7 HEAD)"
mkdir -p "$OUTDIR"
javac --release 11 -encoding UTF-8 -nowarn -cp "build/classes:$LIBS" -d "$OUTDIR" test/ShippedPath.java tools/ForeignOut.java
python3 tools/build_stamp.py --write "$OUTDIR" >/dev/null
echo "EXTERNAL GATE @ $HASH (git rev-parse HEAD, $(date +%H:%M))"
# THE COUNTER'S OWN TESTS RUN BEFORE IT COUNTS (main, 31 December): the tool that measures the hour read the clock
# shape «٩:٠٠ م» as nine, so a wrong line counted as a hit. A counter nobody measures is a number nobody can trust.
python3 tools/test_hour_in.py || { echo "STOP: the hour counter reads a shape wrong; nothing is measured with it" >&2; exit 1; }
# AND THE SCORER ITSELF (main, 31 December): the «not measured» line said `continue` and took the row out of the three
# columns too - 816 read 808, natural-eg read 46. The test holds both halves: an unreadable row still counts, and a
# wrong action with no line is still wrong, so «not measured» can never be a way to make this gate green.
python3 tools/test_foreign_score.py || { echo "STOP: the scorer drops rows out of the columns; nothing is measured with it" >&2; exit 1; }
# the mutation gate leaves the tree the way it found it, refuses a dirty tree, and stamps its number with the
# commit: a run cut off by SIGTERM once left an injected mutation in Volume.java, and the next run measured it
python3 tools/test_mutation_gate.py || { echo "STOP: the mutation gate can leave a mutated tree behind; no mutation number from it counts" >&2; exit 1; }
fail=0
# THE THIRD SET, WRITTEN HERE (main, 31 December): the two sets nobody here wrote do not carry the forms people
# actually speak - «للنوم»، «بالغدا»، «عالتمرين»، the common misspellings, the feminine address - so a fix that only
# worked on the bare word passed both of them and moved no number. This set covers those forms, lives in its own file,
# and is scored and printed on its own: never mixed into the other two, and its numbers are reported separately.
for set in foreign-eg foreign-blind natural-eg; do
  java -Dfile.encoding=UTF-8 -cp "$OUTDIR:build/classes:$LIBS" ForeignOut "data/corpus/$set.tsv" > "$OUTDIR/$set.out"
  echo "== $set @ $HASH"
  { echo "# built from $HASH (git rev-parse HEAD); every number below belongs to this commit"; \
    python3 tools/foreign_score.py "$OUTDIR/$set.out"; } > "$OUTDIR/$set.txt"
  grep -E "^TOTAL" "$OUTDIR/$set.txt"
  wrong="$(grep -E "^TOTAL" "$OUTDIR/$set.txt" | awk '{print $NF}')"
  if [ "$wrong" != "0" ]; then
    echo "EXTERNAL GATE: FAIL - $set has $wrong wrong action(s); the release stops here" >&2
    sed -n '/wrong:/,$p' "$OUTDIR/$set.txt" | head -10 >&2
    fail=1
  fi
done
if [ "$fail" != "0" ]; then exit 1; fi
echo "EXTERNAL GATE: PASS - zero wrong actions on both sets nobody here wrote"
