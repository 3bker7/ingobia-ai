#!/usr/bin/env bash
# أمر واحد: المحاكاة الكاملة على النسخة الحيّة.
#
#   ./sim/run.sh
#
# بيعمل أربع حاجات، وبيقف بأول فشل:
#   ١- بيجيب الـAPK الحيّ من اللينك اللي بياخده هو، ويقارن الـsha256 بالـAPK اللي في الريبو.
#   ٢- بيفك assets البرنامج من الـAPK الحيّ، فالقاموس اللي بتحكم بيه المحاكاة هو قاموس النسخة نفسها.
#   ٣- بيبني كود البرنامج (الأجزاء اللي بتشتغل من غير تليفون) + المحاكاة.
#   ٤- بيشغّل الرحلات ويكتب sim/out/report.txt و sim/out/report.json و docs/SIM-REPORT-AR.md.
#
# خيارات: --offline  ماينزّلش الـAPK ويشتغل على اللي في الريبو.  --all  بيشغّل test/run.sh كمان.
set -uo pipefail
cd "$(dirname "$0")/.."

OFFLINE=0
ALL=0
STRICT=0
for a in "$@"; do
  case "$a" in
    --offline) OFFLINE=1 ;;
    --all) ALL=1 ;;
    --strict) STRICT=1 ;;
    *) echo "خيار مش معروف: $a"; exit 2 ;;
  esac
done

JDK="${JAVA_HOME:-}"
if [ -z "$JDK" ] || [ ! -x "$JDK/bin/javac" ]; then
  for c in "$HOME/jdk" /tmp/jdk /usr/lib/jvm/default-java; do
    if [ -x "$c/bin/javac" ]; then JDK="$c"; break; fi
  done
fi
if [ -z "$JDK" ] || [ ! -x "$JDK/bin/javac" ]; then
  echo "مفيش JDK. نزّل Temurin 17 وحطه في ~/jdk أو /tmp/jdk، أو اضبط JAVA_HOME."
  exit 2
fi
JAVAC="$JDK/bin/javac"
JAVA="$JDK/bin/java"

URL="https://3bker7.github.io/ingobia-ai/ingobia-ai.apk"
mkdir -p sim/out

# ---- ٠ الكود يبقى أحدث حاجة: المحاكاة لازم تشتغل على نفس الكود اللي بنى النسخة اللي على اللينك
if [ "$OFFLINE" != "1" ]; then
  git fetch -q origin 2>/dev/null && git pull -q --ff-only origin main 2>/dev/null && echo "الكود: اتحدّث لآخر كوميت على main"
fi
HEAD_SHA=$(git rev-parse --short HEAD 2>/dev/null || echo "?")
echo "الكوميت: $HEAD_SHA"

# ---- ١ النسخة الحيّة
if [ "$OFFLINE" = "1" ]; then
  cp ingobia-ai.apk sim/out/live.apk
  echo "APK: من الريبو (--offline)"
else
  echo "بينزّل النسخة الحيّة…"
  if ! curl -sSL --max-time 120 -o sim/out/live.apk "$URL"; then
    echo "FAIL: مش قادر أنزّل الـAPK الحيّ من $URL"
    exit 1
  fi
fi
LIVE_SHA=$(sha256sum sim/out/live.apk | cut -d' ' -f1)
REPO_SHA=$(sha256sum ingobia-ai.apk | cut -d' ' -f1)
VER=$(grep -o '"versionName"[^,]*' version.json | head -1 | sed 's/.*: *"//; s/"//')
VC=$(grep -o '"versionCode"[^,]*' version.json | head -1 | sed 's/.*: *//')
echo "النسخة الحيّة: $VER ($VC)  sha256=$LIVE_SHA"
MATCH="الحي هو نفسه الـAPK اللي في الريبو"
if [ "$LIVE_SHA" != "$REPO_SHA" ]; then
  MATCH="تحذير: الحي مش هو الـAPK اللي في الريبو (الحي ${LIVE_SHA:0:12}… / الريبو ${REPO_SHA:0:12}…) — يعني الباني بنى ونشر قبل ما يعمل كوميت، أو فيه نسخة أحدث على اللينك من الكود"
  echo "$MATCH"
  if [ "$STRICT" = "1" ]; then
    echo "FAIL (--strict): لازم الحي والريبو يبقوا نفس الملف."
    exit 1
  fi
fi

# ---- ٢ أصول النسخة الحيّة
rm -rf sim/out/apk
mkdir -p sim/out/apk
if ! unzip -o -q sim/out/live.apk 'assets/*' -d sim/out/apk; then
  echo "FAIL: مش قادر أفك assets من الـAPK"
  exit 1
fi
if [ ! -f sim/out/apk/assets/apps.json ]; then
  echo "FAIL: الـAPK مفيهوش assets/apps.json — النسخة دي مش هتشتغل"
  exit 1
fi

# ---- ٣ البناء: كود البرنامج اللي بيشتغل من غير تليفون + المحاكاة + الأجزاء البديلة من أندرويد
# the android classes the pure files still import (an AccessibilityNodeInfo parameter, a Context): the app builds
# them against android.jar, so the simulation must too, or the build fails on files the app compiles fine
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
AJAR="$(ls "$SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -1)"
if [ -z "$AJAR" ]; then
  echo "FAIL: مفيش android.jar — المحاكاة بتبني بنفس الكلاسpath بتاع التطبيق"
  exit 1
fi
PURE=$(grep -o 'src/ai/ingobia/voice/[A-Za-z0-9]*\.java' test/run.sh | sort -u)
STUB=$(find sim/stub -name '*.java')
rm -rf sim/out/classes
mkdir -p sim/out/classes
if ! $JAVAC -encoding UTF-8 -nowarn -classpath "$AJAR" -d sim/out/classes $PURE $STUB sim/Sim.java src/ai/ingobia/voice/Contacts.java src/ai/ingobia/voice/Say.java 2> sim/out/javac.log; then
  echo "FAIL: الكود مابنيش. الأخطاء:"
  head -20 sim/out/javac.log
  exit 1
fi

# ---- ٤ التشغيل
$JAVA -Dfile.encoding=UTF-8 -cp sim/out/classes ai.ingobia.voice.Sim . "$VER" "$LIVE_SHA" > sim/out/run.log 2>&1
RC=$?
tail -60 sim/out/run.log

# ---- تقرير بالعربي في docs، من نفس المخرَج
{
  echo "# تقرير المحاكاة — Ingobia AI $VER"
  echo
  echo "أمر واحد: \`./sim/run.sh\`. الكوميت \`$HEAD_SHA\`، النسخة الحيّة \`${LIVE_SHA:0:16}…\`."
  echo
  echo "$MATCH"
  echo
  echo '```'
  sed -n '1,400p' sim/out/report.txt 2>/dev/null || tail -200 sim/out/run.log
  echo '```'
  echo
  echo "اللي المحاكاة مابتغطيهوش: أي حاجة محتاجة التليفون نفسه — الصوت من المايك، محرك الكلام، خدمة الوصول"
  echo "على واتساب الحقيقي، الإشعارات، والاتصال الفعلي. دي مكتوبة في نهاية التقرير كسؤال للتليفون."
} > docs/SIM-REPORT-AR.md

if [ "$ALL" = "1" ]; then
  echo
  echo "وبعدين الاختبارات القديمة:"
  JAVA_HOME="$JDK" ./test/run.sh > sim/out/unit.log 2>&1
  echo "  test/run.sh → exit $?  (sim/out/unit.log)"
fi

if [ "$RC" != "0" ]; then
  echo
  echo "المحاكاة فيها فشل. التقرير الكامل: sim/out/report.txt"
  exit 1
fi
echo
echo "كل حاجة عدت."
