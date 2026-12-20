package ai.ingobia.voice;

/**
 * Whether a correction knows more than the sentence he said, counted in the app's own words.
 *
 * <p>Measured on the second held-out set, 15 December: 148 of the sentences the app asked about had one letter
 * damaged. The corrector repaired 131 of them when the flat path ran, and the app still asked every time, because
 * the answer was thrown away by one line: a correction was kept only when it raised the count of corpus words,
 * and a repaired app name or day is not a corpus word. «اللمنبه» became «المنبه» and was then discarded.
 *
 * <p>So the count is of the words the app itself knows: the corpus, an app's name, a day or a time of day, and the
 * verbs it answers to. A correction is kept when that count goes up, which is the same rule as before with the
 * app's own vocabulary in it.
 */
public final class Better {

    private Better() { }

    /** How many words of a sentence the app knows. */
    public static int known(Corrector cor, String sentence) {
        if (sentence == null) return 0;
        String[] toks = IngobiaModel.norm(sentence).split(" ");
        int n = 0;
        for (int i = 0; i < toks.length; i++) {
            if (toks[i].length() > 0 && knows(cor, toks[i])) n++;
        }
        return n;
    }

    /** One word: the corpus, an app's name, a day or a time, or a verb the app answers to. */
    public static boolean knows(Corrector cor, String w) {
        if (w == null || w.length() == 0) return false;
        if (cor != null && cor.count(w) >= 3) return true;
        if (KnownApps.names(w)) return true;
        if (When.timeWord(w)) return true;
        return IntentRoute.verb(w);
    }

    /**
     * A correction may not take a day out of the sentence. «صحيني يوم الأربع الصبح» was rewritten to «صحيني يوم الا ربع
     * الصبح» — the corrector read «الأربع» as «إلا ربع», a time it knows, and the alarm asked for an hour the day had
     * already given (found 20 December, tracing why «صحيني» asked while «نبهني» set the same words).
     */
    public static boolean keepsDays(String before, String after) {
        String day = When.dayWord(before);
        if (day.length() == 0) return true;
        // only when he said the day as it is written: «البت» and «اسبت» are days the recogniser mangled, and holding
        // their correction back cost 7 held-out rows (measured 20 December). «الأربع» is the day itself, and it may
        // not be turned into «الا ربع»
        if (before == null || IngobiaModel.norm(before).indexOf(IngobiaModel.norm(day)) < 0) return true;
        return after != null && When.dayWord(after).length() > 0;
    }

    /** True when the correction knows more than what he said did, and keeps every order he gave. */
    public static boolean better(Corrector cor, String before, String after) {
        // a correction may not take an order out of the sentence: «كرر» became «كفر» and «الغي» became «الي», and the
        // count went up because the replacement is a word the corpus knows (owner's rule, 18 December)
        if (!keepsOrders(before, after)) return false;
        if (!keepsDays(before, after)) return false;
        return known(cor, after) > known(cor, before);
    }

    /**
     * Every word that carries an order in {@code before} is still in {@code after}, as the same word.
     *
     * <p>Not "the sentence still has some verb": the same order, word for word. A correction that drops it or swaps it
     * for a word that sounds like it has changed what he asked for, which is the one thing a correction may not do.
     */
    public static boolean keepsOrders(String before, String after) {
        if (before == null || before.length() == 0) return true;
        String[] b = IngobiaModel.norm(before).split(" ");
        String[] a = after == null ? new String[0] : IngobiaModel.norm(after).split(" ");
        for (int i = 0; i < b.length; i++) {
            if (!CommandWords.is(b[i])) continue;
            boolean found = false;
            for (int k = 0; k < a.length; k++) {
                if (a[k].equals(b[i])) { found = true; break; }
            }
            if (!found) return false;
        }
        return true;
    }
}
