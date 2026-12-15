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

    /** True when the correction knows more than what he said did. */
    public static boolean better(Corrector cor, String before, String after) {
        return known(cor, after) > known(cor, before);
    }
}
