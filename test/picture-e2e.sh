#!/usr/bin/env bash
# End to end from image bytes: render a receipt, let the real Arabic engine read it, and check the number the app
# would show. Nothing here is a string a test made up; the only input is a PNG on disk.
#
# Needs python3 with PIL, the tesseract binary, and the ara model. When they are not on this machine the run says
# so out loud instead of passing quietly: a skipped test that looks green is the failure this repo already paid for.
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$HOME/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
MODEL="${TESSDATA_PREFIX:-test/tessdata}"
if [ ! -f "$MODEL/ara.traineddata" ]; then
  echo "picture-e2e: NOT RUN — no ara.traineddata (set TESSDATA_PREFIX to a folder that has it)"
  exit 0
fi
if ! command -v tesseract >/dev/null 2>&1; then
  echo "picture-e2e: NOT RUN — no tesseract binary on this machine"
  exit 0
fi
if ! python3 -c "import PIL" >/dev/null 2>&1; then
  echo "picture-e2e: NOT RUN — no python3 PIL for rendering"
  exit 0
fi
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
python3 - "$TMP" <<'PY'
import sys
from PIL import Image, ImageDraw, ImageFont
tmp = sys.argv[1]
font = ImageFont.truetype("/tmp/NotoNaskhArabic-Regular.ttf", 34) if __import__("os").path.exists("/tmp/NotoNaskhArabic-Regular.ttf") else None
if font is None:
    import glob
    cands = glob.glob("/usr/share/fonts/**/*Arabic*.ttf", recursive=True)
    if not cands: sys.exit("no Arabic font")
    font = ImageFont.truetype(cands[0], 34)
img = Image.new("RGB", (900, 420), "white"); d = ImageDraw.Draw(img)
lines = ["شركة الكهرباء - فاتورة استهلاك", "اسم العميل: أحمد نصر", "تاريخ القراءة 25/12/2026",
         "الاستهلاك 320 كيلوواط", "الإجمالي 240.50 جنيه", "للاستفسار 19777"]
y = 30
for t in lines:
    d.text((860, y), t, font=font, fill="black", anchor="ra"); y += 60
img.save(tmp + "/bill.png")
PY
OUT=$(TESSDATA_PREFIX="$MODEL" tesseract "$TMP/bill.png" stdout -l ara 2>/dev/null)
printf '%s\n' "$OUT" > "$TMP/ocr.txt"
RESULT=$(java -cp out-test PictureE2E < "$TMP/ocr.txt")
echo "picture-e2e: engine read the bill, decision layer said: $RESULT"
if [ "$RESULT" != "AMOUNT=24050" ]; then
  echo "picture-e2e: FAIL — expected AMOUNT=24050"
  echo "--- what the engine produced ---"; cat "$TMP/ocr.txt"
  exit 1
fi
echo "picture-e2e: PASS — a rendered bill became 240.50 through the real engine and the real decision code"
