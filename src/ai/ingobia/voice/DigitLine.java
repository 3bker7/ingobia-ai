package ai.ingobia.voice;

/**
 * Reads one printed number out of a small grey crop: split the line into glyphs, ask the digit net about each one,
 * and hand back the number with the weakest glyph's confidence attached.
 *
 * The point is not to be clever about a whole page. It is to read the number that sits in a region the Arabic
 * reader has already pointed at, so the two readings can be compared: the engine's word says what the number is
 * for, this says what the digits are. A glyph the net is not sure about is marked as doubt and the whole read is
 * refused, because a wrong digit in an amount is the one mistake that costs him money.
 */
public final class DigitLine {

    /** Below this the glyph is not taken on its own. */
    public static final float SURE = 0.50f;

    /** What a crop was read as, and what to say about it. */
    public static final class Read {
        public final String text;      // exactly what the glyphs were classified as, both numeral sets
        public final String western;   // the same, in Western digits, separators normalised
        public final float weakest;    // the lowest probability among the glyphs
        public final int glyphs;
        public final boolean refused;
        public final String reason;

        Read(String text, float weakest, int glyphs, boolean refused, String reason) {
            this.text = text;
            this.western = Digits.toWestern(text);
            this.weakest = weakest;
            this.glyphs = glyphs;
            this.refused = refused;
            this.reason = reason;
        }

        @Override public String toString() {
            return text + (refused ? " (refused: " + reason + ")" : "");
        }
    }

    private DigitLine() {
    }

    /** One grey crop, width times height, one byte per pixel. */
    public static Read read(DigitNet net, byte[] gray, int w, int h) {
        if (net == null) {
            throw new IllegalArgumentException("no net");
        }
        if (gray == null || w <= 0 || h <= 0 || gray.length < w * h) {
            return new Read("", 0f, 0, true, "empty crop");
        }
        int[][] boxes = segment(gray, w, h);
        if (boxes.length == 0) {
            return new Read("", 0f, 0, true, "no ink");
        }
        StringBuilder out = new StringBuilder();
        float weakest = 1f;
        boolean doubt = false;
        String reason = "";
        for (int[] box : boxes) {
            byte[] crop = toCrop(gray, w, h, box[0], box[1], box[2], box[3]);
            DigitNet.Guess guess = net.predict(crop);
            out.append(guess.label);
            if (guess.prob < weakest) {
                weakest = guess.prob;
            }
            if ("other".equals(guess.label)) {
                doubt = true;
                reason = "a mark the net calls none of the digits";
            } else if (guess.prob < SURE) {
                doubt = true;
                reason = "a glyph it is not sure of (" + guess.toString() + ")";
            }
        }
        return new Read(out.toString(), weakest, boxes.length, doubt, reason);
    }

    /**
     * Split the line into glyphs by the valleys between them.
     *
     * A printed number is a row of marks with a thin empty column between each pair. Connected marks alone are not
     * enough: a degraded print breaks one glyph into three pieces, and a dot beside a five is a mark of its own.
     * The column profile sees the number the way it was printed.
     */
    static int[][] segment(byte[] gray, int w, int h) {
        int[] ink = new int[w];
        for (int x = 0; x < w; x++) {
            int n = 0;
            for (int y = 0; y < h; y++) {
                if ((gray[y * w + x] & 0xff) < 170) {
                    n++;
                }
            }
            ink[x] = n;
        }
        int max = 0;
        for (int x = 0; x < w; x++) {
            if (ink[x] > max) {
                max = ink[x];
            }
        }
        if (max == 0) {
            return new int[0][];
        }
        int valley = Math.max(1, Math.round(max * 0.06f));
        java.util.List<int[]> kept = new java.util.ArrayList<int[]>();
        int x = 0;
        while (x < w) {
            while (x < w && ink[x] <= valley) {
                x++;
            }
            if (x >= w) {
                break;
            }
            int from = x;
            while (x < w && ink[x] > valley) {
                x++;
            }
            int to = x - 1;
            int minY = Integer.MAX_VALUE;
            int maxY = -1;
            for (int yy = 0; yy < h; yy++) {
                for (int xx = from; xx <= to; xx++) {
                    if ((gray[yy * w + xx] & 0xff) < 170) {
                        if (yy < minY) { minY = yy; }
                        if (yy > maxY) { maxY = yy; }
                    }
                }
            }
            if (maxY < minY) {
                continue;
            }
            int width = to - from + 1;
            int height = maxY - minY + 1;
            if (width <= 1 && height <= 2) {
                continue;
            }
            kept.add(new int[] {from, minY, to, maxY});
        }
        return kept.toArray(new int[0][]);
    }

    /**
     * The same crop the training run makes: the ink's own box, scaled by one factor for both sides, centred on a
     * white 28 by 24 field. A glyph stretched to fill the field would lose the shape that tells a ٧ from a 1.
     */
    static byte[] toCrop(byte[] gray, int w, int h, int x0, int y0, int x1, int y1) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if ((gray[y * w + x] & 0xff) < 170) {
                    if (x < minX) { minX = x; }
                    if (y < minY) { minY = y; }
                    if (x > maxX) { maxX = x; }
                    if (y > maxY) { maxY = y; }
                }
            }
        }
        byte[] out = new byte[DigitNet.IN];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) 255;
        }
        if (maxX < minX || maxY < minY) {
            return out;
        }
        int gw = maxX - minX + 1;
        int gh = maxY - minY + 1;
        float scale = Math.min((DigitNet.H - 2f) / gh, (DigitNet.W - 2f) / gw);
        int nh = Math.max(1, (int) (gh * scale));
        int nw = Math.max(1, (int) (gw * scale));
        int offX = (DigitNet.W - nw) / 2;
        int offY = (DigitNet.H - nh) / 2;
        for (int ty = 0; ty < nh; ty++) {
            for (int tx = 0; tx < nw; tx++) {
                // bilinear, sampled at the centre of the target pixel, the way the Python resize does it
                float sx = (tx + 0.5f) * gw / nw - 0.5f;
                float sy = (ty + 0.5f) * gh / nh - 0.5f;
                int xa = (int) Math.floor(sx);
                int ya = (int) Math.floor(sy);
                float fx = sx - xa;
                float fy = sy - ya;
                int xb = Math.min(gw - 1, Math.max(0, xa + 1));
                int yb = Math.min(gh - 1, Math.max(0, ya + 1));
                xa = Math.min(gw - 1, Math.max(0, xa));
                ya = Math.min(gh - 1, Math.max(0, ya));
                int p00 = gray[(minY + ya) * w + (minX + xa)] & 0xff;
                int p10 = gray[(minY + ya) * w + (minX + xb)] & 0xff;
                int p01 = gray[(minY + yb) * w + (minX + xa)] & 0xff;
                int p11 = gray[(minY + yb) * w + (minX + xb)] & 0xff;
                float top = p00 + (p10 - p00) * fx;
                float bottom = p01 + (p11 - p01) * fx;
                float v = top + (bottom - top) * fy;
                int value = Math.round(v);
                if (value < 0) { value = 0; }
                if (value > 255) { value = 255; }
                out[(offY + ty) * DigitNet.W + (offX + tx)] = (byte) value;
            }
        }
        return out;
    }
}
