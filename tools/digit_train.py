#!/usr/bin/env python3
"""Train the tiny digit reader and state what it gets wrong.

One glyph at a time: the ten Western digits, the ten Arabic-Indic ones, the two decimal separators, and an
"other" class for the letters and currency tokens that sit beside a number on a bill — so the reader can refuse
them instead of inventing a digit.

Small on purpose: about 68k parameters, which is what makes hand-written Java inference possible with no TFLite
and no new native library. The held-out fonts never appear in training.
"""
import argparse, glob, io, json, os, random, time
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter

CLASSES = list("0123456789") + list("٠١٢٣٤٥٦٧٨٩") + [".", ",", "other"]
W, H = 28, 24   # the crop the network sees

FAMILIES = {
    "NotoNaskhArabic": "/usr/share/fonts/truetype/noto/NotoNaskhArabic-*.ttf",
    "NotoSansArabic": "/usr/share/fonts/truetype/noto/NotoSansArabic-*.ttf",
    "NotoKufiArabic": "/usr/share/fonts/truetype/noto/NotoKufiArabic-*.ttf",
    "NotoNaskhArabicUI": "/usr/share/fonts/truetype/noto/NotoNaskhArabicUI-*.ttf",
    "NotoSansArabicUI": "/usr/share/fonts/truetype/noto/NotoSansArabicUI-*.ttf",
    "NotoNastaliqUrdu": "/usr/share/fonts/truetype/noto/NotoNastaliqUrdu-*.ttf",
}
HELD = ["NotoSansArabicUI", "NotoNastaliqUrdu"]
OTHER_TEXT = ["الإجمالي", "جنيه", "ج.م", "المجموع", "الإجمالى", "EGP", "ج", "م"]


def fonts(names):
    out = []
    for n in names:
        for f in sorted(glob.glob(FAMILIES[n]))[:3]:
            out.append((n, f))
    return out


def render_glyph(ch, font_path, rng, dot_matrix):
    size = rng.randint(26, 64)
    f = ImageFont.truetype(font_path, size)
    box = f.getbbox(ch)
    w = max(8, box[2] - box[0] + 10)
    h = max(8, box[3] - box[1] + 10)
    img = Image.new("L", (w, h), 255)
    d = ImageDraw.Draw(img)
    d.text((5 - box[0], 5 - box[1]), ch, font=f, fill=25)
    if dot_matrix:
        cell = rng.choice([2, 3])
        small = img.resize((max(1, w // cell), max(1, h // cell)), Image.BILINEAR)
        img = small.resize((w, h), Image.NEAREST).point(lambda v: 0 if v < 150 else 255)
    if rng.random() < 0.5:
        img = img.rotate(rng.uniform(-6, 6), expand=True, fillcolor=255)
    if rng.random() < 0.4:
        img = img.filter(ImageFilter.GaussianBlur(rng.uniform(0.3, 1.0)))
    if rng.random() < 0.3:
        img = img.point(lambda v: int(255 - (255 - v) * rng.uniform(0.5, 1.0)))
    if rng.random() < 0.25:
        buf = io.BytesIO(); img.save(buf, "JPEG", quality=rng.randint(30, 65)); buf.seek(0)
        img = Image.open(buf).convert("L")
    return img


def to_array(img):
    """One glyph, centred and scaled into the network's crop: what the phone will do to a segmented character."""
    a = np.array(img, dtype=np.uint8)
    mask = a < 170
    if not mask.any():
        return np.full((H, W), 255, dtype=np.uint8)
    ys, xs = np.where(mask)
    a = a[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    h, w = a.shape
    scale = min((H - 2) / h, (W - 2) / w)
    nh, nw = max(1, int(h * scale)), max(1, int(w * scale))
    small = Image.fromarray(a).resize((nw, nh), Image.BILINEAR)
    out = Image.new("L", (W, H), 255)
    out.paste(small, ((W - nw) // 2, (H - nh) // 2))
    return np.array(out, dtype=np.uint8)


def make_set(fam_list, per_class, rng):
    X, y = [], []
    for ci, ch in enumerate(CLASSES):
        for _ in range(per_class):
            fam, path = rng.choice(fam_list)
            text = ch if ch != "other" else rng.choice(OTHER_TEXT)
            img = render_glyph(text, path, rng, rng.random() < 0.5)
            X.append(to_array(img)); y.append(ci)
    return np.stack(X), np.array(y)


class Net:
    """One hidden layer over the whole glyph, forward and backward by hand.

    A convolutional version was written first and its backward pass fought the shapes; rather than ship a
    half-verified conv net, this keeps the arithmetic honest and small: 672 inputs, 128 hidden, 22 classes, which
    is 89,088 parameters and about 89 KB at int8 — inside the size the design called for, and simple enough that
    the Java replay can be checked line by line.
    """
    def __init__(self, seed=3):
        r = np.random.default_rng(seed)
        self.p = {
            "w1": r.normal(0, 0.05, (H * W, 128)).astype(np.float32), "b1": np.zeros(128, np.float32),
            "w2": r.normal(0, 0.05, (128, len(CLASSES))).astype(np.float32), "b2": np.zeros(len(CLASSES), np.float32),
        }

    def forward(self, x):
        p = self.p
        flat = x.reshape(x.shape[0], -1)
        z1 = flat @ p["w1"] + p["b1"]
        h1 = np.maximum(z1, 0)
        logits = h1 @ p["w2"] + p["b2"]
        return logits, (flat, z1, h1)

    def backward(self, cache, prob, y):
        flat, z1, h1 = cache
        p = self.p
        n = flat.shape[0]
        d = prob.copy(); d[np.arange(n), y] -= 1; d /= n
        g = {"w2": h1.T @ d, "b2": d.sum(0)}
        dh = d @ p["w2"].T
        dh[z1 <= 0] = 0
        g["w1"] = flat.T @ dh
        g["b1"] = dh.sum(0)
        return g


def softmax(z):
    z = z - z.max(axis=1, keepdims=True)
    e = np.exp(z)
    return e / e.sum(axis=1, keepdims=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--per-class", type=int, default=1500)
    ap.add_argument("--epochs", type=int, default=6)
    ap.add_argument("--out", default="app-libs/digit-net.bin")
    ap.add_argument("--seed", type=int, default=13)
    args = ap.parse_args()
    rng = random.Random(args.seed)
    t0 = time.time()

    train_fams = fonts([f for f in FAMILIES if f not in HELD])
    held_fams = fonts(HELD)
    Xtr, ytr = make_set(train_fams, args.per_class, rng)
    Xte, yte = make_set(held_fams, max(50, args.per_class // 6), rng)
    print("train glyphs", len(ytr), "held-out glyphs", len(yte), "fonts held out", HELD)

    net = Net(args.seed)
    Xtr_f = (Xtr.astype(np.float32) / 255.0)
    Xte_f = (Xte.astype(np.float32) / 255.0)
    lr, bs = 0.05, 128
    m = {k: np.zeros_like(v) for k, v in net.p.items()}
    for ep in range(args.epochs):
        idx = np.random.default_rng(ep).permutation(len(ytr))
        for s in range(0, len(idx), bs):
            b = idx[s:s + bs]
            logits, cache = net.forward(Xtr_f[b])
            prob = softmax(logits)
            g = net.backward(cache, prob, ytr[b])
            for k in net.p:
                m[k] = 0.9 * m[k] - lr * g[k]
                net.p[k] += m[k]
        acc = (softmax(net.forward(Xte_f)[0]).argmax(1) == yte).mean()
        print(f"epoch {ep + 1}: held-out glyph accuracy {acc * 100:.2f}%")

    prob = softmax(net.forward(Xte_f)[0])
    pred = prob.argmax(1)
    acc = (pred == yte).mean()
    per = {}
    for ci, ch in enumerate(CLASSES):
        mask = yte == ci
        per[ch] = round(float((pred[mask] == ci).mean() * 100), 2) if mask.any() else None
    params = sum(v.size for v in net.p.values())
    print("parameters", params, "held-out accuracy", round(acc * 100, 2), "%")
    print("per class", json.dumps(per, ensure_ascii=False))

    # int8 export: one scale per tensor, which is all the Java side needs to replay it
    blob = bytearray(); scales = {}
    for k in ["w1", "b1", "w2", "b2"]:
        v = net.p[k]
        s = float(np.abs(v).max() / 127.0) or 1e-8
        q = np.clip(np.round(v / s), -127, 127).astype(np.int8)
        scales[k] = s
        blob += q.tobytes()
    open(args.out, "wb").write(bytes(blob))
    json.dump({"classes": CLASSES, "w": W, "h": H, "scales": scales,
               "shapes": {k: list(net.p[k].shape) for k in net.p},
               "held_out_accuracy": round(float(acc) * 100, 2), "per_class": per,
               "parameters": params, "bytes": len(blob),
               "trained_seconds": round(time.time() - t0, 1)},
              open(args.out + ".json", "w"), ensure_ascii=False, indent=1)
    print("wrote", args.out, len(blob), "bytes in", round(time.time() - t0, 1), "s")


if __name__ == "__main__":
    main()
