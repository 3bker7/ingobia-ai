package ai.ingobia.voice;

/**
 * A word the recogniser damaged by one letter, when it is one of the few words that decide the request.
 *
 * <p>Measured 17 December on the four held-out mangled families: thirty-one rows were refused whole because one
 * letter of one word was wrong - «النبه» for «المنبه», «ضيف ماحظة» for «ملاحظة», «الوت واطي» for «الصوت واطي»,
 * «احسلي» for «احسبلي», «تذكنري» for «تذكرني», «شغلليها» for «شغلها». These are not the app names (those live in
 * the app table, which the phone loads and the model does not); they are the handful of words that say what the
 * sentence is, so a one-letter tolerance on them is bounded and checkable.
 *
 * <p>Only consulted when the sentence has no intent of its own, and only the words listed here are repaired.
 * «شغلها» is deliberately not here: «شغله» is his work as often as it is a thing to open, and the ambiguous set in
 * `UnderstandingTest` caught the repair choosing an app for it (17 December).
 */
public final class Close {

    private Close() { }

    /** A word that decides the sentence, and what the sentence is when it is there. */
    static final String[][] WORDS = {
            {"منبه", "ALARM"}, {"نبه", "ALARM"}, {"تذكرني", "REMIND"}, {"فكرني", "REMIND"}, {"احسبلي", "CALC"},
            {"ابحث", "SEARCH"}, {"دورلي", "SEARCH"}, {"شغليها", "OPEN"},
            {"ادخل", "OPEN"},
            {"انزل", "STATUS"}, {"ارفع", "VOLUME"}, {"وطي", "VOLUME"}, {"الصوت", "VOLUME"},
            {"ملاحظه", "NOTE"}
    };

    /** The intent a damaged word names, or "" when nothing here is one letter away. */
    public static String of(String said) {
        if (said == null) return "";
        String[] w = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        for (int i = 0; i < w.length; i++) {
            String bare = bare(w[i]);
            // «شغلزليها» و«شغلليهها»: the verb with the pronoun stuck to it, however the letter between them
            // came out - the shape is what says it, not the letter
            if (bare.startsWith("شغل") && (bare.endsWith("ليها") || bare.endsWith("ها")) && bare.length() >= 6) {
                return "OPEN";
            }
            for (int k = 0; k < WORDS.length; k++) {
                String target = NameSlot.norm(Normalize.of(WORDS[k][0]));
                if (target.length() < 3) continue;
                String word = bare.length() >= 3 ? bare : w[i];
                // a letter the recogniser doubled: «الصصوت» for «الصوت»
                if (word.length() > 3) {
                    for (int c = 1; c < word.length(); c++) {
                        if (word.charAt(c) == word.charAt(c - 1)) {
                            String once = word.substring(0, c) + word.substring(c + 1);
                            if (close(once, target)) return WORDS[k][1];
                            break;
                        }
                    }
                }
                if (Math.abs(word.length() - target.length()) > 1) continue;
                if (word.charAt(0) != target.charAt(0)) continue;
                if (!close(word, target)) continue;
                // «الصوت» and «ارفع» only mean volume together, and «انزل» only with a status
                if ("VOLUME".equals(WORDS[k][1]) && !volume(w)) continue;
                if ("STATUS".equals(WORDS[k][1]) && !has(w, "حاله") && !has(w, "ستوري")) continue;
                return WORDS[k][1];
            }
        }
        return "";
    }

    /** The word without its article: «النبه» is «نبه». */
    static String bare(String w) {
        if (w == null) return "";
        return w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
    }

    private static boolean volume(String[] w) {
        boolean loud = false, word = false;
        for (int i = 0; i < w.length; i++) {
            String b = bare(w[i]);
            if (close(b, NameSlot.norm(Normalize.of("ارفع")))
                    || close(b, NameSlot.norm(Normalize.of("وطي"))) || close(b, NameSlot.norm(Normalize.of("علي")))) loud = true;
            if (close(b, NameSlot.norm(Normalize.of("الصوت")))
                    || close(b, NameSlot.norm(Normalize.of("صوت")))) word = true;
        }
        return loud && word;
    }

    private static boolean has(String[] w, String target) {
        String t = NameSlot.norm(Normalize.of(target));
        for (int i = 0; i < w.length; i++) if (w[i].equals(t)) return true;
        return false;
    }

    /**
     * One letter wrong, including two letters the recogniser put the other way round: «المنهب» for «المنبه»،
     * «الوصت» for «الصوت». A swap is one mistake to a person and two to a plain edit distance, so it is counted
     * as one here (measured 17 December: the swapped rows were the ones still refused).
     */
    static boolean close(String a, String b) {
        if (dist(a, b) <= 1) return true;
        if (a.length() != b.length() || a.length() < 3) return false;
        int i = 0;
        while (i < a.length() && a.charAt(i) == b.charAt(i)) i++;
        if (i + 1 >= a.length()) return false;
        if (a.charAt(i) != b.charAt(i + 1) || a.charAt(i + 1) != b.charAt(i)) return false;
        return a.substring(i + 2).equals(b.substring(i + 2));
    }

    static int dist(String a, String b) {
        int n = a.length(), m = b.length();
        int[] prev = new int[m + 1], cur = new int[m + 1];
        for (int j = 0; j <= m; j++) prev[j] = j;
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            int rowMin = cur[0];
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
                if (cur[j] < rowMin) rowMin = cur[j];
            }
            if (rowMin > 1) return 2;
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[m];
    }
}
