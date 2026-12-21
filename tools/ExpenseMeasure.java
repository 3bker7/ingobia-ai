import ai.ingobia.voice.ShippedPath;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The expense sentences, measured on the shipped path.
 *
 * <p>Main's condition, 21 December: the expenses chat opens only if the understanding reads expense sentences at 80% or
 * more with nothing wrong. This is the measure that answers it: right is the intent the sentence asks for, asked is a
 * question (safe), silence is nothing said, and wrong is anything else - including a sentence saved as the wrong kind
 * of record, which is worse than a question because it writes something he did not mean.
 */
public class ExpenseMeasure {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ai.ingobia.voice.KnownApps.load("assets/apps.tsv");
        String path = a.length > 0 ? a[0] : "data/corpus/expenses.tsv";
        int right = 0, asked = 0, silence = 0, wrong = 0;
        Map<String, int[]> byIntent = new LinkedHashMap<String, int[]>();
        List<String> wrongOnes = new ArrayList<String>();
        for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String want = f[1].trim(), said = f[2].trim();
            String[] out = new String[1];
            String got = ShippedPath.act(said, true, true, out);
            int[] t = byIntent.get(want);
            if (t == null) { t = new int[4]; byIntent.put(want, t); }
            t[0]++;
            if (got.equals(want)) { right++; t[1]++; }
            else if (got.equals("ASK") || got.equals("CANNOT")) { asked++; t[2]++; }
            else if (got.equals("NOTHING") || got.length() == 0) { silence++; }
            else { wrong++; t[3]++; wrongOnes.add("  «" + said + "» -> " + got + " (wanted " + want + ")"); }
        }
        int n = right + asked + silence + wrong;
        System.out.println("expense sentences: " + n);
        System.out.println("  right   " + right);
        System.out.println("  asked   " + asked);
        System.out.println("  silence " + silence);
        System.out.println("  wrong   " + wrong);
        System.out.println("by intent (rows / right / asked / wrong):");
        for (Map.Entry<String, int[]> e : byIntent.entrySet()) {
            int[] t = e.getValue();
            System.out.println(String.format("  %-12s %3d %5d %5d %5d", e.getKey(), t[0], t[1], t[2], t[3]));
        }
        if (!wrongOnes.isEmpty()) {
            System.out.println("wrong ones:");
            for (String w : wrongOnes) System.out.println(w);
        }
    }
}
