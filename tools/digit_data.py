#!/usr/bin/env python3
"""Generate the digit reader's data, and state its own numbers.

Every crop is a number the way a bill prints it: both numeral sets, real separators, sometimes a label word or a
currency token beside it, and then degraded the way a phone camera and a thermal printer degrade it.

The held-out set is drawn from font families that are never used for training, so the accuracy reported on it is
not the same fonts remembered. Nothing here is a real photograph; the real-photo set is separate and is only ever
used for measurement, never for training.

    python3 tools/digit_data.py --train 10000 --held 3000 --out /tmp/digits
"""
import argparse, json, os, random, time
import glob
from PIL import Image, ImageDraw, ImageFont, ImageFilter

# Arabic-capable families on this box, by font file. Weights are picked per family, three where they exist.
FAMILIES = {
    "NotoNaskhArabic": "/usr/share/fonts/truetype/noto/NotoNaskhArabic-*.ttf",
    "NotoSansArabic": "/usr/share/fonts/truetype/noto/NotoSansArabic-*.ttf",
    "NotoKufiArabic": "/usr/share/fonts/truetype/noto/NotoKufiArabic-*.ttf",
    "NotoNastaliqUrdu": "/usr/share/fonts/truetype/noto/NotoNastaliqUrdu-*.ttf",
    "NotoNaskhArabicUI": "/usr/share/fonts/truetype/noto/NotoNaskhArabicUI-*.ttf",
    "NotoSansArabicUI": "/usr/share/fonts/truetype/noto/NotoSansArabicUI-*.ttf",
}
# Held out on purpose: families that never appear in training, so the held-out number is not the same fonts
# remembered. DejaVu was dropped from both: it lacks proper Arabic glyphs and rendered labels as empty boxes,
# which would have taught the reader to accept garbage.
HELD_FAMILIES = ["NotoSansArabicUI", "NotoNastaliqUrdu"]
LABELS = ["الإجمالي", "جنيه", "ج.م", "المجموع", "الإجمالى"]
AR_DEC, AR_THOU = "\u066B", "\u066C"


def families_for_training():
    out = []
    for name, pattern in FAMILIES.items():
        if name in HELD_FAMILIES:
            continue
        files = sorted(glob.glob(pattern))
        if files:
            out.append((name, files[:3]))          # three weights at most
    return out


def families_for_held():
    out = []
    for name in HELD_FAMILIES:
        files = sorted(glob.glob(FAMILIES[name]))
        if files:
            out.append((name, files[:3]))
    return out


def amount_text(rng):
    """A number as a bill prints it: both sets, real separators, 1 to 99,999.99."""
    whole = rng.randint(1, 99999)
    frac = rng.choice([None, rng.randint(0, 99)])
    arabic = rng.random() < 0.5
    sep = (AR_DEC if arabic else ".") if frac is not None else ""
    thousands = rng.random() < 0.15
    body = f"{whole:,}" if thousands else str(whole)
    if arabic:
        body = body.replace(",", AR_THOU)
    text = body + (sep + (f"{frac:02d}" if arabic else str(frac)) if frac is not None else "")
    if arabic:
        text = text.translate(str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩"))
    if rng.random() < 0.10:
        label = rng.choice(LABELS)
        text = (label + " " + text) if rng.random() < 0.5 else (text + " " + label)
    return text


def render(text, font, dot_matrix, rng):
    size = rng.randint(28, 64)
    f = ImageFont.truetype(font, size)
    box = f.getbbox(text)
    w = max(24, box[2] - box[0] + 16)
    h = max(16, box[3] - box[1] + 12)
    img = Image.new("L", (w, h), 255)
    d = ImageDraw.Draw(img)
    d.text((8 - box[0], 6 - box[1]), text, font=f, fill=20)
    if dot_matrix:
        # a thermal printer: coarse grid of dots instead of smooth strokes
        cell = rng.choice([2, 3])
        small = img.resize((max(1, w // cell), max(1, h // cell)), Image.BILINEAR)
        img = small.resize((w, h), Image.NEAREST).point(lambda v: 0 if v < 150 else 255)
    return img


def degrade(img, rng):
    img = img.rotate(rng.uniform(-2.5, 2.5), expand=True, fillcolor=255)
    if rng.random() < 0.5:
        img = img.filter(ImageFilter.GaussianBlur(rng.uniform(0.4, 1.4)))
    if rng.random() < 0.25:                                  # motion blur
        img = img.filter(ImageFilter.BoxBlur(rng.uniform(0.5, 2.0)))
    px = img.load()
    w, h = img.size
    if rng.random() < 0.35:                                  # lighting ramp
        for x in range(w):
            k = 1.0 - 0.35 * (x / max(1, w))
            for y in range(h):
                px[x, y] = min(255, int(px[x, y] * k + (1 - k) * 255))
    if rng.random() < 0.25:                                  # thermal banding
        for y in range(0, h, rng.choice([3, 4, 5])):
            for x in range(w):
                px[x, y] = min(255, px[x, y] + rng.randint(0, 40))
    if rng.random() < 0.25:                                  # pixel dropout
        for _ in range(max(1, (w * h) // 200)):
            px[rng.randrange(w), rng.randrange(h)] = 255
    if rng.random() < 0.20:                                  # faded ink
        img = img.point(lambda v: int(255 - (255 - v) * rng.uniform(0.55, 1.0)))
    if rng.random() < 0.30:                                  # jpeg
        import io
        buf = io.BytesIO()
        img.convert("L").save(buf, format="JPEG", quality=rng.randint(25, 60))
        buf.seek(0)
        img = Image.open(buf).convert("L")
    return img


def build(n, families, out_dir, prefix, rng, label_file):
    made = 0
    for i in range(n):
        fam, files = rng.choice(families)
        font = rng.choice(files)
        text = amount_text(rng)
        img = render(text, font, rng.random() < 0.5, rng)
        img = degrade(img, rng)
        name = f"{prefix}-{i:06d}.png"
        img.save(os.path.join(out_dir, name))
        label_file.write(f"{name}\t{text}\t{fam}\n")
        made += 1
    return made


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--train", type=int, default=10000)
    ap.add_argument("--held", type=int, default=3000)
    ap.add_argument("--out", default="/tmp/digits")
    ap.add_argument("--seed", type=int, default=13)
    args = ap.parse_args()

    started = time.time()
    rng = random.Random(args.seed)
    os.makedirs(args.out, exist_ok=True)
    train_fams = families_for_training()
    held_fams = families_for_held()
    if not train_fams or not held_fams:
        raise SystemExit("no fonts found: train=%d held=%d" % (len(train_fams), len(held_fams)))

    with open(os.path.join(args.out, "train.tsv"), "w", encoding="utf-8") as f:
        made_train = build(args.train, train_fams, args.out, "train", rng, f)
    with open(os.path.join(args.out, "held.tsv"), "w", encoding="utf-8") as f:
        made_held = build(args.held, held_fams, args.out, "held", rng, f)

    manifest = {
        "crops": {"train": made_train, "held_out": made_held},
        "train_families": [name for name, _ in train_fams],
        "held_out_families": [name for name, _ in held_fams],
        "held_out_fonts_used_in_training": False,
        "numeral_sets": "Arabic-Indic and Western, 50/50",
        "separators": ["\u066B", "\u066C", ".", ","],
        "label_tokens_in": "about 10% of crops carry the total word or a currency token beside the number",
        "degradation": ["rotation", "gaussian blur", "box/motion blur", "jpeg q25-60", "lighting ramp",
                        "thermal banding", "pixel dropout", "faded ink"],
        "render_paths": ["vector", "dot-matrix"],
        "seed": args.seed,
        "seconds": round(time.time() - started, 1),
        "note": "synthetic. Not photographs. The real-photo set is measured separately and is never training data.",
    }
    with open(os.path.join(args.out, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=1)
    print(json.dumps(manifest, ensure_ascii=False, indent=1))


if __name__ == "__main__":
    main()
