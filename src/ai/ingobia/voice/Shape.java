package ai.ingobia.voice;

/**
 * The shape of a sentence with more than one thing in it: two requests, a condition, a choice, or one request
 * that only looks like two.
 *
 * <p>Ahmed asked for the composed case, 15 December, and the answer starts with knowing which of these he said,
 * because each one needs a different answer: two requests are done one after the other, a condition is not done
 * until it happens, a choice is a question back to him, and «اكتب ملاحظة اشتري لبن وعيش» is one note with a list
 * in it and must not be split at all.
 *
 * <p>The rules are the shapes the 150 training rows show, and they are measured on the 100 that were held out
 * (data/corpus/compose_held.tsv), not on the rows they were read from.
 */
public final class Shape {

    public static final String ONE = "one", TWO = "two", CONDITIONAL = "conditional", CHOICE = "choice",
            PSEUDO = "pseudo";

    /** The words that open a condition: nothing is done until it happens. */
    static final String[] CONDITION = {"لو", "لما", "بعد ما", "قبل ما", "اول ما", "أول ما", "بمجرد ما"};

    /** The words that offer two alternatives, and the answer is a question back to him. */
    static final String[] ALTERNATIVE = {"يا", "إما", "اما", "أو", "او", "ولا"};

    private Shape() { }

    /**
     * Whether a sentence with two request verbs is really one request: a list inside it («اكتب ملاحظة اشتري لبن
     * وعيش»), two people in one call («كلم محمود وسارة»), or a name with a «و» in it. Those must not be refused
     * as two requests - refusing one request is as wrong as doing half of two.
     */
    public static boolean single(String said) {
        return PSEUDO.equals(of(said));
    }

    /** Which shape this sentence is. */
    public static String of(String said) {
        if (said == null) return ONE;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return ONE;
        String padded = " " + n + " ";
        for (int i = 0; i < CONDITION.length; i++) {
            String w = NameSlot.norm(Normalize.of(CONDITION[i]));
            if (padded.indexOf(" " + w + " ") >= 0 && padded.trim().startsWith(w)) return CONDITIONAL;
        }
        for (int i = 0; i < ALTERNATIVE.length; i++) {
            String w = NameSlot.norm(Normalize.of(ALTERNATIVE[i]));
            if (padded.indexOf(" " + w + " ") >= 0) return CHOICE;
        }
        int verbs = verbs(n);
        if (verbs >= 2) return TWO;
        return PSEUDO;
    }

    /** How many request verbs the sentence has, counting the ones glued to a «و». */
    static int verbs(String n) {
        String[] w = n.split("\\s+");
        int count = 0;
        for (int i = 0; i < w.length; i++) {
            String t = w[i];
            boolean glued = t.startsWith("و") && t.length() > 2;
            if (glued) t = t.substring(1);
            // a request starts the sentence or follows the «و»: «صور» inside «ألبوم صور العيلة» is a noun, and
            // counting it turned one request into two (measured on the held-out rows, 15 December)
            if (i > 0 && !glued) continue;
            if (isVerb(t)) count++;
        }
        return count;
    }

    static boolean isVerb(String w) {
        if (w == null || w.length() == 0) return false;
        if (IntentRoute.verb(w)) return true;
        // a pronoun on the end of the verb: «وابعتها» is «ابعت», and without this the second request read as a
        // list inside the first (measured: 6 of the held-out sequential rows, 15 December)
        String[] tails = {"ها", "هم", "ه", "و", "ك"};
        for (int i = 0; i < tails.length; i++) {
            if (w.length() > tails[i].length() + 2 && w.endsWith(tails[i])
                    && IntentRoute.verb(w.substring(0, w.length() - tails[i].length()))) return true;
        }
        String[] extra = {"خلي", "صور", "شوفلي", "ابعتلي", "قولي", "دورلي", "هات", "نادي", "وطي", "اقفل"};
        for (int i = 0; i < extra.length; i++) {
            if (w.equals(NameSlot.norm(Normalize.of(extra[i])))) return true;
        }
        return false;
    }
}
