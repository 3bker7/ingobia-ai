package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the numbers in a picture without the OCR engine, and reads each one with the digit net.
 *
 * Why this exists: the digit reader was only ever reachable through the OCR engine's word boxes, and the OCR
 * engine needs a model file the app does not ship. So on a phone with nothing installed the picture route read
 * nothing at all, and a reader that is trained and measured but never runs is not bound to anything.
 *
 * This locates number lines by their own ink: a row of glyphs with a thin empty band above and below it, read by
 * the same code the app uses everywhere else. It knows nothing about meaning, so it never says which number is the
 * total. It hands back what it read with the confidence of its weakest glyph, and when two numbers are equally
 * likely it says so instead of picking one.
 */
public final class DigitFind {

    /** What one number found in the picture was read as, and where it sits. */
    public static final class Found {
        public final DigitLine.Read read;
        public final int left;
        public final int top;
        public final int right;
        public final int bottom;

        Found(DigitLine.Read read, int left, int top, int right, int bottom) {
            this.read = read;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        @Override public String toString() {
            return read.toString() + "[" + left + "," + top + "," + right + "," + bottom + "]";
        }
    }

    /** The best number, or the sentence saying why there is none. Never both. */
    public static final class Best {
        public final Found found;
        public final String why;
        Best(Found found, String why) { this.found = found; this.why = why == null ? "" : why; }
        public boolean ok() { return found != null; }
    }

    public static final String NO_NUMBER = "مفيش رقم واضح في الصورة — مش هخمن";
    public static final String TWO_NUMBERS = "في أكتر من رقم في الصورة ومش عارف أنهي فيهم المبلغ — قولي أنهي";

    /** How close two readings have to be before neither is taken. */
    public static final float TIE = 0.05f;

    private DigitFind() { }

    /** Every number line in the picture, best first. */
    public static List<Found> all(DigitNet net, byte[] gray, int w, int h) {
        List<Found> out = new ArrayList<Found>();
        if (net == null || gray == null || w <= 0 || h <= 0 || gray.length < w * h) return out;
        int[] band = bands(gray, w, h);
        for (int i = 0; i + 1 < band.length; i += 2) {
            int y0 = band[i];
            int y1 = band[i + 1];
            int height = y1 - y0 + 1;
            if (height < 4) continue;
            byte[] crop = new byte[w * height];
            for (int y = 0; y < height; y++) {
                System.arraycopy(gray, (y0 + y) * w, crop, y * w, w);
            }
            DigitLine.Read read = DigitLine.read(net, crop, w, height);
            if (read.refused || read.glyphs == 0) continue;
            if (!looksLikeNumber(read.western)) continue;
            out.add(new Found(read, 0, y0, w - 1, y1));
        }
        return rank(out);
    }

    /** The single number the phone is willing to put in front of him, or the reason it will not. */
    public static Best best(DigitNet net, byte[] gray, int w, int h) {
        List<Found> all = all(net, gray, w, h);
        if (all.isEmpty()) return new Best(null, NO_NUMBER);
        if (all.size() > 1 && all.get(0).read.weakest - all.get(1).read.weakest < TIE) {
            return new Best(null, TWO_NUMBERS);
        }
        return new Best(all.get(0), "");
    }

    /** A number he could be shown: digits and at most one separator, and never a separator at either end. */
    public static boolean looksLikeNumber(String western) {
        if (western == null) return false;
        String t = western.trim();
        if (t.length() < 1 || t.length() > 12) return false;
        int digits = 0;
        int dots = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= '0' && c <= '9') { digits++; continue; }
            if (c == '.') { dots++; continue; }
            return false;
        }
        if (digits == 0 || dots > 1) return false;
        return t.charAt(0) != '.' && t.charAt(t.length() - 1) != '.';
    }

    /** Rows with ink, as pairs of first and last row. A line of a number is one band. */
    static int[] bands(byte[] gray, int w, int h) {
        boolean[] ink = new boolean[h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((gray[y * w + x] & 0xff) < 170) { ink[y] = true; break; }
            }
        }
        List<Integer> out = new ArrayList<Integer>();
        int y = 0;
        while (y < h) {
            while (y < h && !ink[y]) y++;
            if (y >= h) break;
            int from = y;
            while (y < h && ink[y]) y++;
            out.add(from);
            out.add(y - 1);
        }
        int[] flat = new int[out.size()];
        for (int i = 0; i < flat.length; i++) flat[i] = out.get(i);
        return flat;
    }

    private static List<Found> rank(List<Found> in) {
        List<Found> out = new ArrayList<Found>(in);
        for (int i = 1; i < out.size(); i++) {
            Found f = out.get(i);
            int j = i - 1;
            while (j >= 0 && out.get(j).read.weakest < f.read.weakest) {
                out.set(j + 1, out.get(j));
                j--;
            }
            out.set(j + 1, f);
        }
        return out;
    }
}
