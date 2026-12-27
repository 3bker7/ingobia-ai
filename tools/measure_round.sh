#!/usr/bin/env bash
# The measurement round, from the repo, with nothing it needs outside it.
#
# main, 27 December: «أي أداة بنقيس بيها لازم تكون في الريبو، و run.sh هو اللي بيشغّلها من مكانها — مش في /tmp ومش في
# /downloads». The probes used to live in /tmp, and a sandbox reset took them: a number nobody can re-measure is a
# number that cannot be checked. Everything here is in the repo and runs from the repo.
#
# And the encoding (main, same message): «-Dfile.encoding=UTF-8 لازم يبقى في run.sh نفسه مش في أمر بتكتبه بإيدك».
# Every java call below carries it, so a hand-typed command cannot be the reason a run differs.
#
#   bash tools/measure_round.sh fast    the probes that finish in seconds
#   bash tools/measure_round.sh held    the whole held-out set through the real path (~2 minutes)
#   bash tools/measure_round.sh all     both
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$HOME/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
JAR="$HOME/android-sdk/platforms/android-34/android.jar"
APPC="$JAR:app-libs/vosk-classes.jar:app-libs/jna-classes.jar:app-libs/tess-classes.jar"
JAVA="java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Duser.timezone=Africa/Cairo"
OUT=/tmp/measure-out
mkdir -p "$OUT"

# the app, as the APK builds it, plus the probes
APP_SRC="$(find src -name '*.java' ! -path 'src/ai/ingobia/voice/MeasureDoor.java'; if [ -d build/gen ]; then find build/gen -name '*.java'; fi)"
javac --release 11 -encoding UTF-8 -nowarn -classpath "$APPC" -d "$OUT/app" $APP_SRC 2>/dev/null \
  || { echo "STOP: the app does not compile here"; exit 1; }
# the mirror the probes read is test/ShippedPath.java: a probe that measures the path has to measure the same
# mirror the suite measures, not a copy of it
javac --release 11 -encoding UTF-8 -nowarn -classpath "$APPC:$OUT/app" -d "$OUT/probes" \
      test/ShippedPath.java $(find test/stub -name '*.java') tools/*.java tools/probes/*.java 2>/dev/null \
  || { echo "STOP: the probes do not compile against this app"; exit 1; }
CP="$OUT/probes:$OUT/app:$APPC"

fast() {
  echo "== the corpus this round is measured on"
  python3 tools/corpus_freeze.py | sed 's/^/   /'
  echo "== the four sentences (heard / what the app said)"
  $JAVA -cp "$CP" ai.ingobia.voice.CorrProbe tools/probes/data/pronoun.txt | sed 's/^/   /'
  echo "== the nine program names"
  $JAVA -cp "$CP" ai.ingobia.voice.SayProbe tools/probes/data/apps9.txt | sed 's/^/   /'
  echo "== the four cases of the one line"
  $JAVA -cp "$CP" ai.ingobia.voice.SayProbe tools/probes/data/four.txt | sed 's/^/   /'
}

held() {
  echo "== the corpus this round is measured on"
  python3 tools/corpus_freeze.py | sed 's/^/   /'
  echo "== the held-out set through the real path"
  $JAVA -cp "$CP" ai.ingobia.voice.PathHeld | grep -E "THE FULL PATH|the phone decides|of the asked" | sed 's/^/   /'
}

case "${1:-all}" in
  fast) fast ;;
  held) held ;;
  all) fast; held ;;
  *) echo "usage: bash tools/measure_round.sh [fast|held|all]"; exit 2 ;;
esac
