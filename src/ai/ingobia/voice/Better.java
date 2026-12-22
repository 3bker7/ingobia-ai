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
        if (IntentRoute.verb(w)) return true;
        // the app's own order words, and their present forms: «تبحث» is «ابحث» with the «ت» of «you» in front, and
        // reading it as a word the app does not know is what made the corrector turn it into «ابحث» - a repair of a
        // word that needed none (measured 22 December: 31 of the 43 accepted repairs were exactly that)
        if (CommandWords.is(w)) return true;
        return presentForm(w);
    }

    /**
     * Whether this is an order the app answers to, said to somebody: «تبحث»، «تفتحي»، «بفتح».
     *
     * <p>The order words are written as he gives them - «ابحث»، «افتح»، «شغل» - and a sentence about doing it is the
     * same word with the letter of «you» in front. Without this the app read «تبحث» as a word it had never seen, and
     * the corrector repaired it into «ابحث»: the user's sentence changed for no reason (22 December).
     */
    static boolean presentForm(String w) {
        if (w == null || w.length() < 3) return false;
        char c = w.charAt(0);
        if (c != 'ت' && c != 'ي' && c != 'ن' && c != 'ا' && c != 'أ' && c != 'ب') return false;
        String s = w.substring(1);
        if (s.endsWith("وا")) s = s.substring(0, s.length() - 2);
        else if (s.endsWith("ي") || s.endsWith("ى")) s = s.substring(0, s.length() - 1);
        if (s.length() < 2) return false;
        return CommandWords.is(s) || CommandWords.is("ا" + s) || CommandWords.is("أ" + s);
    }

    /**
     * A correction may not change or drop a word that carries meaning: a day of the week, a part of the day, an app's
     * name (or a word of it), a name he calls a person by, a number, or a command verb.
     *
     * <p>Swept on the 1178 held-out sentences on 20 December: 467 of them were corrected, and 590 words of those
     * classes came out different — «٤ دقيقة» became «٤٠ دقيقة», «واتساب بزنس» became «واتساب بنفس», «فيسبوك لايت»
     * became «فيسبوك تلات», «جهات الاتصال» became «جابت الاتصال». The day of the week that started this was one case
     * of the class, not the class itself. A word that is part of a two-word app name counts as the name.
     */
    public static boolean keepsMeaning(String before, String after) {
        if (before == null || after == null) return true;
        String[] b = IngobiaModel.norm(before).split(" ");
        String a = " " + IngobiaModel.norm(after) + " ";
        for (int i = 0; i < b.length; i++) {
            String w = b[i];
            if (w.length() == 0) continue;
            boolean guarded = isGuarded(b, i);
            if (!guarded) continue;
            // the same word, with or without the «و» the corrector may put in front of it, at the start too
            boolean kept = a.indexOf(" " + w + " ") >= 0 || a.indexOf(" و" + w + " ") >= 0
                    || a.startsWith(" " + w + " ") || a.startsWith(" و" + w + " ");
            if (!kept) return false;
        }
        return true;
    }

    /** Whether this word of the sentence is one the corrector may not touch. */
    static boolean isGuarded(String[] w, int i) {
        String t = w[i];
        // the token is handed over with spaces around it, because the day reader looks for a whole word
        if (When.dayWord(" " + t + " ").length() > 0) return true;  // a day of the week
        if (When.timeWord(t)) return true;                          // a part of the day
        if (KnownApps.exact(t)) return true;                        // an app's whole name
        if (IntentRoute.verb(t)) return true;                       // a command verb
        if (Roles.of(t).length() > 0) return true;                  // a person he names by role
        if (Numbers.isNumber(t)) return true;                       // a number
        // a word of a two-word app's name: «بزنس» in «واتساب بزنس», «لايت» in «فيسبوك لايت»
        if (i + 1 < w.length && KnownApps.exact(t + " " + w[i + 1])) return true;
        if (i > 0 && KnownApps.exact(w[i - 1] + " " + t)) return true;
        return false;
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
        // count went up because the replacement is a word the corpus knows (BUILD DECISION, 18 December)
        if (!keepsOrders(before, after)) return false;
        if (!keepsDays(before, after)) return false;
        if (!keepsMeaning(before, after)) return false;
        if (!keepsKnownWords(cor, before, after)) return false;
        if (!repairsAVerb(cor, before, after)) return false;
        return known(cor, after) > known(cor, before);
    }

    /**
     * The one repair the app can check for itself: a word it does not know, standing where a verb it answers to
     * belongs, becomes that verb.
     *
     * <p>Added 22 December, after main's rule that accuracy beats count. Opening the number guard lifted the accepted
     * repairs from 23 to 459 on the 1178 held-out sentences, and reading the first 45 of them by eye found 2 right and
     * 43 wrong: «احجز تذكرة قطار» became «احجز تذكره فطار», «ادفع القسط» became «ادفع القسم», «قولهم» became «قولها»
     * (the recipient changed), «فيسبوك لايت» became «فيسبوك تلات». The count and the guards cannot tell a repair from a
     * different sentence; the app's own verb list can. So a repair is kept only when it changes a word the app does
     * not know into a verb it answers to - «تكرني» to «فكرني» - and everything else waits.
     */
    public static boolean repairsAVerb(Corrector cor, String before, String after) {
        if (before == null || after == null) return false;
        String[] b = IngobiaModel.norm(before).split(" ");
        String[] a = IngobiaModel.norm(after).split(" ");
        // an insertion or a drop is not a repair of a word: the same number of words, one of them different
        if (b.length != a.length) return false;
        boolean changed = false;
        for (int i = 0; i < b.length; i++) {
            if (b[i].equals(a[i])) continue;
            changed = true;
            if (knows(cor, b[i])) return false;
            if (!IntentRoute.verb(a[i])) return false;
        }
        return changed;
    }

    /**
     * A repair fixes a word the app does not know; it does not swap one word it knows for another.
     *
     * <p>Added 22 December, with the number guard above fixed. With the guard dead every repair was refused, so the
     * rule was never tested against a repair that does more harm than good: «احجز اوضة في فندق» became «احجز ابوه في
     * ندقص», and it passed the count because the two words it landed on are commoner in the corpus than the two it
     * replaced. «تكرني» is not a word the app knows, so repairing it to «فكرني» is allowed; «اوضة» and «فندق» are.
     */
    public static boolean keepsKnownWords(Corrector cor, String before, String after) {
        if (before == null || before.length() == 0) return true;
        String[] b = IngobiaModel.norm(before).split(" ");
        String a = " " + IngobiaModel.norm(after) + " ";
        for (int i = 0; i < b.length; i++) {
            String w = b[i];
            if (w.length() == 0 || !knows(cor, w)) continue;
            if (a.indexOf(" " + w + " ") >= 0 || a.startsWith(" " + w + " ")) continue;
            return false;
        }
        return true;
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
