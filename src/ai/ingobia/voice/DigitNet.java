package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The trained digit net, replayed in Java from the int8 blob the training run exports.
 *
 * One hidden layer over the whole glyph: 672 inputs (28 by 24), 128 hidden, 23 classes. The Python side is
 * tools/digit_train.py and the export is app-libs/digit-net.bin plus its .json, which carries the class names and
 * one scale per tensor. Replaying int8 as float here is deliberate: the whole model is 89,111 parameters, so the
 * arithmetic is cheap and it can be read line by line against the Python forward pass. A faster quantised path
 * would save microseconds and cost the ability to check the replay at all.
 */
public final class DigitNet {

    public static final int W = 28;
    public static final int H = 24;
    public static final int IN = W * H;
    public static final int HIDDEN = 128;

    /** What one glyph was read as, and how sure the net was. */
    public static final class Guess {
        public final int index;
        public final String label;
        public final float prob;
        public final float second;

        Guess(int index, String label, float prob, float second) {
            this.index = index;
            this.label = label;
            this.prob = prob;
            this.second = second;
        }

        @Override public String toString() {
            return label + " " + Math.round(prob * 100f) + "%";
        }
    }

    private final float[] w1;      // IN by HIDDEN, row-major
    private final float[] b1;      // HIDDEN
    private final float[] w2;      // HIDDEN by classes, row-major
    private final float[] b2;      // classes
    private final String[] classes;

    DigitNet(byte[] blob, float[] scales, String[] classes) {
        if (classes == null || classes.length == 0) {
            throw new IllegalArgumentException("no classes");
        }
        this.classes = classes.clone();
        int n = this.classes.length;
        int need = IN * HIDDEN + HIDDEN + HIDDEN * n + n;
        if (blob == null || blob.length != need) {
            throw new IllegalArgumentException("blob is " + (blob == null ? 0 : blob.length)
                    + " bytes, expected " + need);
        }
        if (scales == null || scales.length != 4) {
            throw new IllegalArgumentException("need four scales");
        }
        int at = 0;
        w1 = dequant(blob, at, IN * HIDDEN, scales[0]); at += IN * HIDDEN;
        b1 = dequant(blob, at, HIDDEN, scales[1]);      at += HIDDEN;
        w2 = dequant(blob, at, HIDDEN * n, scales[2]);  at += HIDDEN * n;
        b2 = dequant(blob, at, n, scales[3]);
    }

    private static float[] dequant(byte[] blob, int from, int count, float scale) {
        float[] out = new float[count];
        for (int i = 0; i < count; i++) {
            out[i] = blob[from + i] * scale;
        }
        return out;
    }

    public String[] classes() {
        return classes.clone();
    }

    /**
     * One glyph, already centred and scaled into the 28 by 24 crop, pixels 0..255 as the training set had them.
     * The division by 255 is the same one tools/digit_train.py does, in the same place.
     */
    public Guess predict(byte[] gray) {
        if (gray == null || gray.length != IN) {
            throw new IllegalArgumentException("glyph must be " + IN + " pixels, got "
                    + (gray == null ? 0 : gray.length));
        }
        float[] x = new float[IN];
        for (int i = 0; i < IN; i++) {
            x[i] = (gray[i] & 0xff) / 255f;
        }
        return predictFloats(x);
    }

    Guess predictFloats(float[] x) {
        int n = classes.length;
        float[] hidden = new float[HIDDEN];
        for (int j = 0; j < HIDDEN; j++) {
            float sum = b1[j];
            for (int i = 0; i < IN; i++) {
                sum += x[i] * w1[i * HIDDEN + j];
            }
            hidden[j] = sum > 0f ? sum : 0f;
        }
        float[] logits = new float[n];
        for (int k = 0; k < n; k++) {
            float sum = b2[k];
            for (int j = 0; j < HIDDEN; j++) {
                sum += hidden[j] * w2[j * n + k];
            }
            logits[k] = sum;
        }
        float max = logits[0];
        for (int k = 1; k < n; k++) {
            if (logits[k] > max) {
                max = logits[k];
            }
        }
        float total = 0f;
        for (int k = 0; k < n; k++) {
            logits[k] = (float) Math.exp(logits[k] - max);
            total += logits[k];
        }
        int best = 0;
        float second = 0f;
        for (int k = 0; k < n; k++) {
            logits[k] /= total;
            if (logits[k] > logits[best]) {
                best = k;
            }
        }
        for (int k = 0; k < n; k++) {
            if (k != best && logits[k] > second) {
                second = logits[k];
            }
        }
        return new Guess(best, classes[best], logits[best], second);
    }

    /**
     * The .json beside the blob: class names, one scale per tensor. It is a small fixed shape written by the
     * training run, so this reads exactly those fields and refuses the file when one is missing rather than
     * guessing at it.
     */
    public static DigitNet fromJson(byte[] blob, String json) {
        List<String> names = new ArrayList<String>();
        int at = json.indexOf("\"classes\"");
        if (at < 0) {
            throw new IllegalArgumentException("no classes in the json");
        }
        int open = json.indexOf('[', at);
        int close = json.indexOf(']', open);
        if (open < 0 || close < 0) {
            throw new IllegalArgumentException("classes is not a list");
        }
        String body = json.substring(open + 1, close);
        int p = 0;
        while (p < body.length()) {
            int q1 = body.indexOf('"', p);
            if (q1 < 0) {
                break;
            }
            int q2 = body.indexOf('"', q1 + 1);
            if (q2 < 0) {
                break;
            }
            names.add(body.substring(q1 + 1, q2));
            p = q2 + 1;
        }
        float[] scales = new float[] {
            number(json, "\"w1\""), number(json, "\"b1\""), number(json, "\"w2\""), number(json, "\"b2\"")
        };
        return new DigitNet(blob, scales, names.toArray(new String[0]));
    }

    private static float number(String json, String key) {
        int at = json.indexOf(key);
        if (at < 0) {
            throw new IllegalArgumentException("no " + key + " in the json");
        }
        int colon = json.indexOf(':', at);
        int end = colon + 1;
        while (end < json.length() && " \t\r\n".indexOf(json.charAt(end)) >= 0) {
            end++;
        }
        int stop = end;
        while (stop < json.length() && "+-.0123456789eE".indexOf(json.charAt(stop)) >= 0) {
            stop++;
        }
        if (stop == end) {
            throw new IllegalArgumentException("no number after " + key);
        }
        return Float.parseFloat(json.substring(end, stop));
    }
}
