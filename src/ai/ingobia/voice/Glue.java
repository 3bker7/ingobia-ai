package ai.ingobia.voice;

/**
 * The verb with the pronoun stuck to it: «حطلي»، «ابحثلي»، «سجلها»، «صحيلي»، «دورلي».
 *
 * <p>Main's order, 22 December, after the phone's corpus was read: «الفعل + ضمير ملزوق يتفك ويتقرا زي الفعل لوحده…
 * ده مش تحسين، ده الفرق بين تطبيق بيسمعك وتطبيق بيقول مفهمتش على جملة عادية.» Every Egyptian speaker says the verb
 * this way, and the parser knows none of the glued forms - it answered UNKNOWN for every one of them while the same
 * sentence with the pronoun apart was read (probed 22 December).
 *
 * <p>This is a rule, not a list of sentences: a verb the app knows, plus a pronoun that can only be a pronoun, is the
 * verb and the pronoun. The pronoun is kept, because the answer can carry it («حطيتلك»), and the sentence the rest of
 * the app reads is the sentence without it.
 */
public final class Glue {

    private Glue() { }

    /** The pronouns that attach to a verb, longest first so «لهم» is not read as «له». */
    static final String[] PRONOUNS = {"لهم", "ليهم", "لها", "ليه", "لنا", "لكم", "لكي", "لي", "لى", "له", "لك",
            "هم", "ها", "نا", "ني", "ه", "ك", "ي"};

    /**
     * The verbs whose glued form he says, and what the sentence is when it leads with the verb. The families are the
     * ones the app already acts on, so this adds no new power - it only stops a pronoun from hiding the verb.
     */
    static final String[][] VERBS = {
            {"حط", "CALENDAR"}, {"حدد", "CALENDAR"}, {"ضيف", "CALENDAR"},
            {"سجل", "NOTE"}, {"اكتب", "NOTE"}, {"كتب", "NOTE"}, {"دون", "NOTE"},
            {"ابحث", "SEARCH"}, {"بحث", "SEARCH"}, {"دور", "SEARCH"}, {"فتش", "SEARCH"},
            {"صح", "ALARM"}, {"صحى", "ALARM"}, {"نبه", "ALARM"},
            {"فكر", "REMIND"}, {"ذكر", "REMIND"},
            {"كلم", "CALL"}, {"رن", "CALL"}, {"اتصل", "CALL"},
            {"ابعت", "SEND"}, {"بعت", "SEND"}, {"قول", "SAY"},
            {"افتح", "OPEN"}, {"فتح", "OPEN"}, {"شغل", "OPEN"}, {"دخل", "OPEN"}, {"خش", "OPEN"},
            {"قفل", "CLOSE"}, {"اقفل", "CLOSE"}
    };

    /** The verb's stem when the word is a verb with a pronoun on it, or empty. */
    public static String stem(String word) {
        String w = Normalize.of(word == null ? "" : word);
        if (w.length() < 3) return "";
        for (int i = 0; i < VERBS.length; i++) {
            String v = Normalize.of(VERBS[i][0]);
            if (w.equals(v)) return "";                       // the verb alone is not glued
            if (!w.startsWith(v)) continue;
            String rest = w.substring(v.length());
            if (pronounOnly(rest)) return v;
        }
        return "";
    }

    /** The pronoun that was on the word, or empty. Kept so an answer can say «حطيتلك» instead of «حطيت». */
    public static String pronoun(String word) {
        String stem = stem(word);
        if (stem.length() == 0) return "";
        return Normalize.of(word).substring(stem.length());
    }

    /** What the sentence is when it leads with a verb, glued or not: CALENDAR, NOTE, SEARCH… Empty when it does not. */
    public static String family(String word) {
        String w = Normalize.of(word == null ? "" : word);
        String f = known(w);
        if (f.length() > 0) return f;
        // the present tense in front of the verb: «أضيف» is «ضيف» and «ادخل» is «دخل» - the same letter the wish frame
        // puts there (Wish). Only a verb the app already knows takes it back, so «أشترى» stays a word about buying.
        if (w.length() > 3) {
            char c = w.charAt(0);
            if (c == 'ا' || c == 'أ' || c == 'ت' || c == 'ي') {
                String bare = w.substring(1);
                f = known(bare);
                if (f.length() > 0) return f;
                f = known("ا" + bare);
                if (f.length() > 0) return f;
            }
        }
        return "";
    }

    /** The family of a word that is one of the verbs in the table, alone or with a pronoun on it. */
    private static String known(String w) {
        for (int i = 0; i < VERBS.length; i++) {
            String v = Normalize.of(VERBS[i][0]);
            if (w.equals(v)) return VERBS[i][1];
            if (w.startsWith(v) && pronounOnly(w.substring(v.length()))) return VERBS[i][1];
        }
        return "";
    }

    /**
     * The sentence with a glued first word taken apart: «حطلي موعد ١١ الظهر» becomes «حط موعد ١١ الظهر». Everything
     * else is left exactly as he said it - this is a rule about one word, not a rewrite of the sentence.
     */
    public static String split(String said) {
        if (said == null) return "";
        String s = said.trim();
        if (s.length() == 0) return "";
        int at = s.indexOf(' ');
        String first = at < 0 ? s : s.substring(0, at);
        String rest = at < 0 ? "" : s.substring(at);
        String stem = stem(first);
        if (stem.length() == 0) return s;
        return stem + rest;
    }

    /** True when what is left after the verb is only a pronoun - never a word that carries meaning. */
    static boolean pronounOnly(String rest) {
        if (rest.length() == 0) return false;
        for (int i = 0; i < PRONOUNS.length; i++) if (rest.equals(Normalize.of(PRONOUNS[i]))) return true;
        return false;
    }
}
