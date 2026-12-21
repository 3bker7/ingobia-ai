package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What the speech engine actually hands over, repaired before anything is scored.
 *
 * The engine is not the model's friend: it drops a letter, writes two words as one, or splits one word in
 * two. Measured on this phone, Google's own listening turned five and a half seconds of speech into mixed
 * language nonsense, so a classifier that only works on clean text would be a classifier that only works in
 * a test.
 *
 * Three repairs, and each one refuses when it is not certain:
 *  - a token one letter away from exactly one known word becomes that word (a wrong letter, or two letters
 *    swapped);
 *  - a long unknown token that splits into exactly two known words becomes those two words (a missing
 *    space, or two words the engine merged);
 *  - anything else is left exactly as it was. A guess here would be a wrong command executed confidently,
 *    which is the one failure this app must not have.
 */
public final class Repair {

    /** A token shorter than this is not repaired by one letter: «كلم» and «علم» are both words. */
    public static final int MIN_FUZZY = 4;
    /** A token shorter than this is not split: too many two-letter words would match by accident. */
    public static final int MIN_SPLIT = 6;

    private Repair() { }

    /** The repaired token list. `vocab` is every single word the model knows; null means no repair. */
    public static List<String> tokens(String normalised, Set<String> vocab) {
        List<String> out = new ArrayList<String>();
        if (normalised == null || normalised.trim().length() == 0) return out;
        String[] tok = normalised.trim().split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            String t = tok[i];
            if (t.length() == 0) continue;
            if (vocab == null || vocab.isEmpty() || vocab.contains(t)) { out.add(t); continue; }
            if (t.length() >= MIN_FUZZY) {
                String near = near(t, vocab);
                if (near != null) { out.add(near); continue; }
            }
            if (t.length() >= MIN_SPLIT) {
                String[] split = split(t, vocab);
                if (split != null) { out.add(split[0]); out.add(split[1]); continue; }
            }
            out.add(t);
        }
        return out;
    }

    /**
     * The one known word this token is a single letter away from, or null when there is none or more than
     * one. Two candidates at the same distance is not a repair, it is a coin toss.
     */
    static String near(String token, Set<String> vocab) {
        String found = null;
        for (String w : vocab) {
            if (w.length() == 0 || w.indexOf(' ') >= 0) continue;
            if (Math.abs(w.length() - token.length()) > 1) continue;
            if (oneEdit(token, w)) {
                if (found != null && !found.equals(w)) return null;   // two candidates: refuse
                found = w;
            }
        }
        return found;
    }

    /** Exactly one way to cut this token into two known words, or null. */
    static String[] split(String token, Set<String> vocab) {
        String[] found = null;
        for (int i = 2; i <= token.length() - 2; i++) {
            String a = token.substring(0, i);
            String b = token.substring(i);
            if (!vocab.contains(a) || !vocab.contains(b)) continue;
            if (found != null) return null;                            // more than one way: refuse
            found = new String[]{a, b};
        }
        return found;
    }

    /**
     * How many faults apart two words are, counting a swap of two neighbours as ONE fault.
     *
     * <p>This is the count the corpus damages by (a letter dropped, doubled, inserted, or two swapped), and it is the
     * count a question is measured in: «اسلاعةه» is «الساعة» with its letters swapped and one added - two faults -
     * while plain letter distance calls that three (the owner's ruling through the release gate, 21 December,
     * decision-1077).
     */
    public static int faults(String a, String b) {
        if (a == null || b == null) return 99;
        int n = a.length(), m = b.length();
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) d[i][0] = i;
        for (int j = 0; j <= m; j++) d[0][j] = j;
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int v = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1);
                v = Math.min(v, d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    v = Math.min(v, d[i - 2][j - 2] + 1);
                }
                d[i][j] = v;
            }
        }
        return d[n][m];
    }

    /**
     * One edit apart: a substituted, missing or extra letter, or two neighbours swapped. Written out rather
     * than borrowed, so it has no dependency and can be tested on the shapes the engine really produces.
     */
    public static boolean oneEdit(String a, String b) {
        int la = a.length(), lb = b.length();
        if (la == lb) {
            int diff = 0, at = -1;
            for (int i = 0; i < la; i++) {
                if (a.charAt(i) != b.charAt(i)) { diff++; at = i; }
                if (diff > 2) return false;
            }
            if (diff <= 1) return true;
            // two differences are a repair only when they are neighbours that swapped
            if (diff == 2) {
                int first = -1, second = -1;
                for (int i = 0; i < la; i++) {
                    if (a.charAt(i) != b.charAt(i)) { if (first < 0) first = i; else second = i; }
                }
                return second == first + 1 && a.charAt(first) == b.charAt(second) && a.charAt(second) == b.charAt(first);
            }
            return false;
        }
        if (Math.abs(la - lb) != 1) return false;
        String longer = la > lb ? a : b;
        String shorter = la > lb ? b : a;
        int i = 0, j = 0, skipped = 0;
        while (i < longer.length() && j < shorter.length()) {
            if (longer.charAt(i) == shorter.charAt(j)) { i++; j++; continue; }
            skipped++;
            if (skipped > 1) return false;
            i++;
        }
        return true;
    }
}
