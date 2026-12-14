// not a suite test: a measurement against a fixed external observation; it asserts nothing and needs the assets
import ai.ingobia.voice.Normalize;
import ai.ingobia.voice.TextEngine;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Row 53: the external corrector's 40 sentences, run through today's engine.
 *
 * <p>The external column is a fixed observation - a page used once as an ordinary visitor on 13 December, quoted
 * from the file and never re-run. Our column is the moving measurement: the same 40 strings through Normalize.of
 * and the tiered TextEngine the phone loads, compiled from the tree this runs in.
 *
 * <p>All three columns - theirs, ours on 13 December, ours today - are scored here by ONE rule, so the comparison
 * is between engines and not between two people's habits of counting. The file's own labels are printed beside
 * this rule's labels, and every line where the two disagree is listed, because a scoring rule that quietly differs
 * is how a measurement flatters one side.
 *
 * <p>The rule, per sentence: normalise both sides, count ى and ي as equal, then
 * <ul>
 *   <li><b>as meant</b> - the output is the sentence he meant;</li>
 *   <li><b>missed</b> - the corrupted word is still in the output;</li>
 *   <li><b>changed</b> - the corrupted word is gone and the sentence he meant did not arrive;</li>
 *   <li><b>damage</b> - words that were already right in what he said and came out different.</li>
 * </ul>
 */
public final class ExternalCompare {

    static final String FILE =
            "/downloads/External corrector vs our engine - 40 Egyptian sentences-7a596e20.md";

    static String[] cells(String line) {
        String[] raw = line.split("\\|");
        List<String> out = new ArrayList<String>();
        for (int i = 1; i < raw.length; i++) out.add(raw[i].trim().replace("*", "").replace("`", ""));
        return out.toArray(new String[0]);
    }

    static String[] tok(String s) {
        String t = Normalize.of(s).replace('\u0649', '\u064a').trim();
        if (t.length() == 0) return new String[0];
        return t.split("\\s+");
    }

    static boolean same(String[] a, String[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (!a[i].equals(b[i])) return false;
        return true;
    }

    static boolean has(String[] hay, String needle) {
        for (int i = 0; i < hay.length; i++) if (hay[i].equals(needle)) return true;
        return false;
    }

    /** as-meant / missed / changed, and how many already-right words the output changed. */
    static String verdict(String said, String meant, String got, int[] damageOut) {
        String[] s = tok(said), m = tok(meant), o = tok(got);
        if (same(o, m)) return "as meant";
        String corrupted = null;
        for (int i = 0; i < s.length; i++) {
            if (i >= m.length || !s[i].equals(m[i])) { corrupted = s[i]; break; }
        }
        int damage = 0;
        for (int i = 0; i < o.length; i++) {
            if (has(m, o[i])) continue;
            if (corrupted != null && o[i].equals(corrupted)) continue;
            damage++;
        }
        if (damageOut != null) damageOut[0] = damage;
        if (corrupted != null && has(o, corrupted)) return "missed";
        return "changed";
    }

    static int[] tally = new int[4];   // as meant, missed, changed, damaged words
    static int[] clean = new int[2];   // sentences with no damage, sentences counted

    static String score(String said, String meant, String got, int[] dmg) {
        String v = verdict(said, meant, got, dmg);
        if (v.equals("as meant")) tally[0]++;
        else if (v.equals("missed")) tally[1]++;
        else tally[2]++;
        tally[3] += dmg[0];
        clean[1]++;
        if (dmg[0] == 0) clean[0]++;
        return v;
    }

    public static void main(String[] a) throws Exception {
        TextEngine tier = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        List<String> lines = Files.readAllLines(Paths.get(a.length > 0 ? a[0] : FILE),
                StandardCharsets.UTF_8);
        List<String> rows = new ArrayList<String>();
        int disagree = 0;
        String[][] cols = new String[3][];
        int[] ext = new int[4], old = new int[4], now = new int[4];
        int[] extC = new int[2], oldC = new int[2], nowC = new int[2];
        int n = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (!line.startsWith("|")) continue;
            String[] c = cells(line);
            if (c.length < 8 || !c[0].matches("[0-9]+")) continue;
            String said = c[2], meant = c[3], extOut = c[4], extV = c[5], oldOut = c[6], oldV = c[7];
            String got = tier.correct(Normalize.of(said));
            int[] d1 = new int[1], d2 = new int[1], d3 = new int[1];
            tally = ext; clean = extC;
            String v1 = score(said, meant, extOut, d1);
            tally = old; clean = oldC;
            String v2 = score(said, meant, oldOut, d2);
            tally = now; clean = nowC;
            String v3 = score(said, meant, got, d3);
            if (!v2.equals(oldV) && !oldV.contains("/")) {
                disagree++;
                System.out.println("label differs #" + c[0] + ": the file says " + oldV + " for «" + oldOut
                        + "», this rule says " + v2 + " (he meant «" + meant + "»)");
            }
            rows.add("| " + c[0] + " | " + said + " | " + meant + " | " + extOut + " (" + v1 + ") | "
                    + oldOut + " (" + v2 + ", " + d2[0] + " damaged) | " + got + " (" + v3 + ", "
                    + d3[0] + " damaged) |");
            n++;
        }
        System.out.println();
        System.out.println("sentences: " + n + ", one scoring rule for all three columns");
        System.out.println("                   as meant  missed  changed  damaged words  sentences with no damage");
        String[] names = {"external site", "ours 13 Dec  ", "ours today   "};
        int[][] t = {ext, old, now};
        int[][] cl = {extC, oldC, nowC};
        for (int k = 0; k < 3; k++) {
            System.out.println(names[k] + "  " + t[k][0] + "        " + t[k][1] + "      " + t[k][2]
                    + "        " + t[k][3] + "              " + cl[k][0] + " of " + cl[k][1]);
        }
        System.out.println("lines where the file's label and this rule disagree: " + disagree);
        System.out.println();
        System.out.println("| # | what he said | what he meant | external site | ours 13 Dec | ours today |");
        System.out.println("|---|---|---|---|---|---|");
        for (String r : rows) System.out.println(r);
    }
}
