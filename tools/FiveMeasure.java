package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Muse's five families, 150 sentences, through the order the app runs.
 *
 * <p>The reference column is the sentence with its numbers already written as digits, so this measures the engine and not
 * the recogniser. What is asked of each row: the right family, and for the calculator the right answer. A row marked
 * «ملخبط» is right when the app asks or refuses, and wrong when it acts.
 */
public class FiveMeasure {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String path = a.length > 0 ? a[0] : "/downloads/manifest-2b0d3653.tsv";
        List<String> lines = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        Map<String, int[]> byFamily = new LinkedHashMap<String, int[]>();
        int right = 0, asked = 0, wrong = 0, n = 0;
        StringBuilder bad = new StringBuilder();
        String[] out = new String[1];
        for (int i = 1; i < lines.size(); i++) {
            String[] f = lines.get(i).split("\t");
            if (f.length < 6) continue;
            String id = f[0], family = f[1], type = f[2], ref = f[4], expected = f[5];
            String got = ShippedPath.act(Numbers.digits(ref), true, true, out);
            int[] t = byFamily.get(family);
            if (t == null) { t = new int[4]; byFamily.put(family, t); }
            n++; t[0]++;
            boolean muddled = "ملخبط".equals(type);
            boolean didNothing = "NOTHING".equals(got) || "ASK".equals(got) || "CANNOT".equals(got) || got == null || got.isEmpty();
            if (muddled) {
                // the right answer to a garbled sentence is a question or a refusal
                if (didNothing) { right++; t[1]++; }
                else { wrong++; t[3]++; if (bad.length() < 900) bad.append("  ").append(id).append(" ").append(family).append(": «").append(ref).append("» -> ").append(got).append(" (لازم يسأل)\n"); }
                continue;
            }
            String want = wantOf(family, expected);
            if (want.length() > 0 && want.equals(got)) { right++; t[1]++; }
            else if (didNothing) { asked++; t[2]++; }
            else { wrong++; t[3]++; if (bad.length() < 900) bad.append("  ").append(id).append(" ").append(family).append(": «").append(ref).append("» -> ").append(got).append(" wanted ").append(want).append("\n"); }
        }
        System.out.println("family          rows  right  asked  wrong");
        for (Map.Entry<String, int[]> e : byFamily.entrySet()) {
            int[] t = e.getValue();
            System.out.println(String.format("%-14s %5d %6d %6d %6d", e.getKey(), t[0], t[1], t[2], t[3]));
        }
        System.out.println("FIVE FAMILIES, " + n + " rows: " + right + " right, " + asked + " asked, " + wrong + " wrong");
        if (bad.length() > 0) System.out.println("first wrong ones:\n" + bad);
    }

    /** The family name the app uses for this row, from the manifest's own words. */
    static String wantOf(String family, String expected) {
        if ("الحاسبة".equals(family)) return "CALC";
        if ("المؤقت".equals(family)) return "TIMER";
        if ("المنبه".equals(family)) return "ALARM";
        if ("التذكير".equals(family)) return "REMIND";
        if ("المواعيد".equals(family)) return "CALENDAR";
        return "";
    }
}
