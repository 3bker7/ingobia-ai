package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * Does the corrector help or hurt? The same two corpora, with it on and with it off.
 *
 * <p>The bot measured its own corrector, 16 December: turning it off took the paper rows from 20 to 51 out of 112,
 * the clean voice from 19 to 51 out of 94 and the noisy from 11 to 37 out of 94 - it was repairing command words into
 * ordinary life words («سترمي» → ستوري). This asks the same question of ours, on the rows we measure on, and prints
 * both numbers so the decision is made on them and not on a preference.
 */
public class CorrectorMeasure {

    static String[] corpus(String path) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        String[] out = new String[lines.size()];
        for (int i = 0; i < lines.size(); i++) out[i] = lines.get(i);
        return out;
    }

    /** The 590 held-out rows: an intent that matches, a question, or a wrong action. */
    static int[] held(String path, boolean on) throws Exception {
        String[] lines = corpus(path);
        int[] t = new int[4];
        String[] out = new String[1];
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String intent = f[1].trim(), said = f[2].trim();
            if ("COMPOUND".equals(intent)) continue;
            String got = ShippedPath.act(said, on, true, out);
            if (got == null) got = "";
            t[0]++;
            boolean nothing = "NOTHING".equals(got) || "ASK".equals(got) || "CANNOT".equals(got) || got.length() == 0;
            boolean right;
            if ("OTHER".equals(intent)) right = nothing || "OTHER".equals(got);
            else if ("ASK".equals(intent)) right = nothing;
            else right = intent.equals(got);
            if (right) t[1]++;
            else if (nothing) t[2]++;
            else t[3]++;
        }
        return t;
    }

    /** Muse's five families, 118 rows that are one family. */
    static int[] families(String path, boolean on) throws Exception {
        String[] lines = corpus(path);
        int[] t = new int[4];
        String[] out = new String[1];
        for (int i = 1; i < lines.length; i++) {
            String[] f = lines[i].split("\t");
            if (f.length < 6) continue;
            String family = f[1], type = f[2], ref = f[4], expected = f[5];
            String got = ShippedPath.act(Numbers.digits(ref), on, true, out);
            if (got == null) got = "";
            t[0]++;
            boolean nothing = "NOTHING".equals(got) || "ASK".equals(got) || "CANNOT".equals(got) || got.length() == 0;
            if ("ملخبط".equals(type)) {
                if (nothing) t[1]++; else t[3]++;
                continue;
            }
            String want = FiveMeasure.wantOf(family, expected);
            if (want.length() > 0 && want.equals(got)) t[1]++;
            else if (nothing) t[2]++;
            else t[3]++;
        }
        return t;
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String heldPath = a.length > 0 ? a[0] : "data/corpus/heldout_seed2.tsv";
        String famPath = a.length > 1 ? a[1] : "/downloads/manifest-2b0d3653.tsv";
        System.out.println("corpus                rows   right  asked  wrong");
        boolean[] both = { true, false };
        for (int i = 0; i < both.length; i++) {
            int[] h = held(heldPath, both[i]);
            System.out.println(String.format("590 corrector %-5s %5d %7d %6d %6d", both[i] ? "on" : "off", h[0], h[1], h[2], h[3]));
        }
        for (int i = 0; i < both.length; i++) {
            int[] f = families(famPath, both[i]);
            System.out.println(String.format("118 corrector %-5s %5d %7d %6d %6d", both[i] ? "on" : "off", f[0], f[1], f[2], f[3]));
        }
    }
}
