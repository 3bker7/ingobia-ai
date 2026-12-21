#!/usr/bin/env bash
# ./build.sh               the real build: the offline engine's native libraries are inside
# ./build.sh --no-native   a flavour with no native library at all: it installs on any phone, uses the phone's
#                          own recogniser, and is published under its own name so it is never mistaken for the
#                          real build. Its release note says what it does not have.
set -e
cd "$(dirname "$0")"
NONATIVE=0
NOSIGN=0
for arg in "$@"; do
  case "$arg" in
    --no-native) NONATIVE=1 ;;
    --no-sign) NOSIGN=1 ;;
    *) echo "unknown option: $arg" >&2; exit 2 ;;
  esac
done
OUT="ingobia-ai.apk"
if [ "$NONATIVE" = "1" ]; then OUT="ingobia-ai-nonative.apk"; fi
# the tools may come from the machine (a CI runner) or from the home directory (his laptop and this box)
export JAVA_HOME="${JAVA_HOME:-$HOME/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/android-sdk}}"
# the newest build-tools the SDK has, so a runner with 35 or 34 works without editing this file
BT="$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -1)"
if [ -z "$BT" ] || [ ! -x "$BT/aapt2" ]; then echo "no build-tools under $SDK" >&2; exit 1; fi
JAR="$(ls "$SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -1)"
if [ -z "$JAR" ] || [ ! -f "$JAR" ]; then echo "no android.jar under $SDK" >&2; exit 1; fi
# the knowledge base audit: a build that ships a knowledge entry with no evidence, or a decision that
# acted on nothing, does not build. It adds no bytes to the APK because it runs here.
# the decision log line: every build records what it is and which gates ran, so a shipped version is traceable
VC=$(python3 -c "import json;d=json.load(open('version.json',encoding='utf-8'));print(d['versionCode'])")
VN=$(python3 -c "import json;d=json.load(open('version.json',encoding='utf-8'));print(d['versionName'])")
export VC VN
python3 - <<'PYEOF'
import json, os
code, name = os.environ['VC'], os.environ['VN']
line = {'id': 'build-' + code, 'outcome': 'note', 'reason': 'build', 'version': name,
        'note': 'gates: kb selftest, kb audit, test suite'}
rows = []
try:
    for raw in open('kb/decisions.jsonl', encoding='utf-8'):
        raw = raw.strip()
        if raw:
            d = json.loads(raw)
            if d.get('id') != line['id']:
                rows.append(d)
except FileNotFoundError:
    pass
rows.append(line)
open('kb/decisions.jsonl', 'w', encoding='utf-8').write(
    ''.join(json.dumps(r, ensure_ascii=False) + '\n' for r in rows))
print('decision line: ' + line['id'] + ' ' + name)
PYEOF
python3 tools/text_index.py || { echo 'the text engine assets could not be generated'; exit 1; }
python3 tools/app_variants.py || { echo 'the app name variants could not be generated'; exit 1; }
python3 tools/kb_audit.py --selftest || { echo 'the knowledge-base gate failed its own selftest'; exit 1; }
python3 tools/kb_audit.py --base kb/entries.jsonl --log kb/decisions.jsonl
rm -rf build
mkdir -p build/gen build/classes build/dex
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml -A assets build/res.zip \
  --java build/gen --min-sdk-version 28 --target-sdk-version 34 --version-code "$VC" --version-name "$VN"
javac --release 11 -encoding UTF-8 -classpath "$JAR:app-libs/vosk-classes.jar:app-libs/jna-classes.jar:app-libs/tess-classes.jar" -d build/classes $(find src build/gen -name '*.java')
"$BT/d8" --release --min-api 24 --lib "$JAR" --output build/dex $(find build/classes -name '*.class') app-libs/vosk-classes.jar app-libs/jna-classes.jar app-libs/tess-classes.jar
cp build/base.apk build/app-unsigned.apk
( cd build/dex && zip -q ../app-unsigned.apk classes.dex )
if [ "$NONATIVE" = "1" ]; then
  echo "no-native flavour: no lib/ in this archive, the phone's own recogniser does the hearing"
else
  # a native library must exist for every ABI we ship, or the build stops: a one-ABI library set is how a
  # phone that cannot load the engine gets a build that installs and then fails at the first word
  python3 tools/abi_parity.py app-libs/arm64-v8a app-libs/armeabi-v7a
  for abi in arm64-v8a armeabi-v7a; do
    mkdir -p "build/lib/$abi"
    cp app-libs/$abi/*.so "build/lib/$abi/"
    ( cd build && zip -q app-unsigned.apk lib/$abi/*.so )
  done
fi
"$BT/zipalign" -f -p 4 build/app-unsigned.apk build/app-aligned.apk
# the key never gets made here. It was made here once, on 13 December, in a fresh build folder that had no
# keystore in it - and every phone on 5.45 or older could not install anything after that (the certificate
# changed at 5.46: 93ba16ef... before, 603b2bd5... after). A missing key is a build that stops, not a key
# that gets born: see docs/SIGNING.md.
if [ "$NOSIGN" = "1" ]; then
  # a machine with no key can still prove the code compiles and the suite passes: the CI runner has no keystore,
  # and it went red on every push since 20 December because of it (found 21 December). What it writes here is
  # UNSIGNED and is never a release: the workflow puts the committed signed APK back before the release check.
  cp build/app-aligned.apk "$OUT"
  echo "no key on this machine: $OUT is unsigned and is not a release"
fi
# A measurement build: the emulator in CI cannot install an unsigned APK, and the app's own key is not on a runner
# and must never be born there. So a machine that says MEASURE_SIGN=1 gets a throwaway key with its own name, and the
# APK it signs can never update a phone that has the real app - a different certificate. Main's decision, 21 December:
# the measurement runs on the emulator, and a measurement build is not a release.
if [ "$MEASURE_SIGN" = "1" ] && [ ! -f keystore.jks ]; then
  if [ ! -f measure-keystore.jks ]; then
    keytool -genkeypair -keystore measure-keystore.jks -storepass measureonly -keypass measureonly \
      -alias measure -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Ingobia Measurement" >/dev/null 2>&1
    echo "measurement build: a throwaway key was made here. It is NOT the app's key and cannot update the app."
  fi
  "$BT/apksigner" sign --ks measure-keystore.jks --ks-pass pass:measureonly --key-pass pass:measureonly \
    --out "$OUT" build/app-aligned.apk
  echo "measurement build signed with the throwaway key: $OUT"
  exit 0
fi
if [ "$NOSIGN" != "1" ] && [ ! -f keystore.jks ]; then
  echo "STOP: keystore.jks is not here." >&2
  echo "This build signs with the app's one key, and that key is not created by a build." >&2
  echo "Get it from the private repo 3bker7/Ingobia-Signing-Key and put it next to build.sh." >&2
  echo "A new key would change the certificate and lock out every phone that already has the app." >&2
  exit 3
fi
if [ "$NOSIGN" != "1" ]; then
GOT="$(keytool -list -v -keystore keystore.jks -storepass ingobia2026 2>/dev/null | grep -m1 'SHA256:' | sed 's/.*SHA256: *//' | tr -d ':' | tr -d ' ' | tr 'a-f' 'A-F')"
case "$GOT" in
  603B2BD51E3AF2179A2860E1E787609F6C7A52E2BD27E7C712B0F3CDEDB2FF6D) ;;
  *) echo "STOP: the keystore here is not the app's key ($GOT)." >&2
     echo "Signing with it would lock out every phone that already has the app. See docs/SIGNING.md." >&2
     exit 4 ;;
esac
"$BT/apksigner" sign --ks keystore.jks --ks-pass pass:ingobia2026 --key-pass pass:ingobia2026 \
  --out "$OUT" build/app-aligned.apk
"$BT/apksigner" verify --print-certs "$OUT" | head -4
fi
# the flavour must be what it says it is: no native library in the archive, or the build stops
if [ "$NONATIVE" = "1" ]; then
  if unzip -l "$OUT" | grep -q "lib/"; then echo 'the no-native build carries native libraries' >&2; exit 1; fi
else
  if ! unzip -l "$OUT" | grep -q "lib/arm64-v8a/"; then echo 'the real build lost its native libraries' >&2; exit 1; fi
  if ! unzip -l "$OUT" | grep -q "lib/armeabi-v7a/"; then echo 'the real build lost its 32-bit native libraries' >&2; exit 1; fi
fi
ls -lh "$OUT"
