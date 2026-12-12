package ai.ingobia.voice;

import java.io.DataInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;

/**
 * The trained on-device command model, as the phone runs it. Reads the int8 table exported by the trainer
 * (model.bin) and nothing else: no dependency, no reflection, no network, no allocation per feature.
 *
 * The arithmetic is deliberately tiny: at most 48 hashed features per sentence, 14 classes, integer weights
 * scaled per class. One classify is a few hundred multiply-adds.
 */
public final class IngobiaModel {

    public static final int BUCKETS = 1 << 18;
    public static final int MAX_FEATURES = 48;
    /**
     * The classes, in the order the trainer wrote them. ASK is "I did not hear that, ask again"; CANNOT is
     * "I know this command and this phone cannot do it", which is a different answer from "not a command".
     */
    public static final String[] LABELS = {"CALL", "SEND", "STATUS", "OPEN", "SEARCH", "TORCH", "CALC",
            "ALARM", "TIMER", "REMIND", "NOTE", "CALENDAR", "VOLUME", "OTHER", "ASK", "CANNOT"};

    private final int[][] ids;      // per class, ascending bucket ids
    private final byte[][] weight;  // the int8 weight of each id
    private final float[] scale;    // one scale per class

    private IngobiaModel(int[][] ids, byte[][] weight, float[] scale) {
        this.ids = ids; this.weight = weight; this.scale = scale;
    }

    public static IngobiaModel load(String path) throws IOException {
        DataInputStream in = new DataInputStream(new FileInputStream(path));
        try {
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (!"INGB".equals(new String(magic, StandardCharsets.US_ASCII))) {
                throw new IOException("not an Ingobia model: " + path);
            }
            in.readUnsignedByte();                     // bucket bits
            int classes = in.readUnsignedByte();
            in.readUnsignedByte();                     // max features
            in.readUnsignedByte();
            int[][] ids = new int[classes][];
            byte[][] w = new byte[classes][];
            float[] scale = new float[classes];
            for (int k = 0; k < classes; k++) {
                scale[k] = readFloatLE(in);
                int n = readIntLE(in);
                int[] idx = new int[n];
                byte[] val = new byte[n];
                byte[] buf = new byte[n * 4];
                in.readFully(buf);
                for (int i = 0; i < n; i++) {
                    idx[i] = (buf[i * 4] & 0xff) | ((buf[i * 4 + 1] & 0xff) << 8)
                            | ((buf[i * 4 + 2] & 0xff) << 16) | ((buf[i * 4 + 3] & 0xff) << 24);
                }
                in.readFully(val);
                ids[k] = idx; w[k] = val;
            }
            return new IngobiaModel(ids, w, scale);
        } finally {
            in.close();
        }
    }

    private static float readFloatLE(DataInputStream in) throws IOException {
        int v = readIntLE(in);
        return Float.intBitsToFloat(v);
    }

    private static int readIntLE(DataInputStream in) throws IOException {
        int b0 = in.readUnsignedByte(), b1 = in.readUnsignedByte(), b2 = in.readUnsignedByte(), b3 = in.readUnsignedByte();
        return b0 | (b1 << 8) | (b2 << 16) | (b3 << 24);
    }

    /** The intent that wins, and the score that won it. An empty label means the model could not separate two. */
    public Guess classify(String sentence) {
        float[] s = scores(sentence);
        int best = 0;
        for (int k = 1; k < s.length; k++) if (s[k] > s[best]) best = k;
        return new Guess(LABELS[best], s[best]);
    }

    public static final class Guess {
        public final String intent;
        public final float score;
        Guess(String intent, float score) { this.intent = intent; this.score = score; }
    }

    public float[] scores(String sentence) {
        int[] f = features(sentence);
        float[] s = new float[LABELS.length];
        if (f.length == 0) return s;
        for (int k = 0; k < LABELS.length; k++) {
            float sum = 0f;
            int[] idx = ids[k];
            byte[] val = weight[k];
            float sc = scale[k];
            for (int i = 0; i < f.length; i++) {
                int p = Arrays.binarySearch(idx, f[i]);
                if (p >= 0) sum += val[p] * sc;
            }
            s[k] = sum / f.length;
        }
        return s;
    }

    /** Word unigrams, word bigrams and character 3- and 4-grams of each token, hashed into fixed buckets. */
    static int[] features(String sentence) {
        String n = norm(sentence);
        if (n.length() == 0) return new int[0];
        String[] tok = n.split(" ");
        List<Integer> out = new ArrayList<Integer>();
        for (int i = 0; i < tok.length; i++) {
            String t = tok[i];
            out.add(hash("w:" + t));
            String padded = "^" + t + "$";
            for (int g = 3; g <= 4; g++) {
                for (int j = 0; j + g <= padded.length(); j++) {
                    out.add(hash("c:" + padded.substring(j, j + g)));
                }
            }
        }
        for (int i = 0; i + 1 < tok.length; i++) out.add(hash("b:" + tok[i] + "|" + tok[i + 1]));
        int size = Math.min(out.size(), MAX_FEATURES);
        int[] a = new int[size];
        for (int i = 0; i < size; i++) a[i] = out.get(i);
        Arrays.sort(a);
        int u = 0;
        for (int i = 0; i < a.length; i++) if (i == 0 || a[i] != a[i - 1]) a[u++] = a[i];
        return u == a.length ? a : Arrays.copyOf(a, u);
    }

    /** Same normalisation the trainer used: diacritics off, alef/ya/ta-marbuta unified, punctuation to space. */
    static String norm(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 0x064B && c <= 0x0652) || c == 0x0670 || c == 0x0640) continue;
            if (c == '\u0623' || c == '\u0625' || c == '\u0622') c = '\u0627';
            else if (c == '\u0649') c = '\u064A';
            else if (c == '\u0629') c = '\u0647';
            else if (c == '\u0624') c = '\u0648';
            else if (c == '\u0626') c = '\u064A';
            // the trainer keeps every character in the Arabic block, punctuation included, so the hashes match
            boolean keep = Character.isLetterOrDigit(c) || c == '_' || Character.isWhitespace(c)
                    || (c >= 0x0600 && c <= 0x06FF);
            b.append(keep ? c : ' ');
        }
        StringBuilder out = new StringBuilder(b.length());
        boolean space = false;
        for (int i = 0; i < b.length(); i++) {
            char c = b.charAt(i);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') { space = true; continue; }
            if (space && out.length() > 0) out.append(' ');
            space = false;
            out.append(c);
        }
        return out.toString();
    }

    private static int hash(String s) {
        CRC32 crc = new CRC32();
        crc.update(s.getBytes(StandardCharsets.UTF_8));
        return (int) (crc.getValue() & (BUCKETS - 1));
    }
}
