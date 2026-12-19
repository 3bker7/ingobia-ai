package ai.ingobia.voice;

/**
 * «كرر»: the last thing the app said, said again.
 *
 * <p>Owner's list, 18 December: a man who uses his voice and half-hears the answer says «ها؟» or «كرر» - and the app
 * asked him a question instead, because nothing kept the sentence it had just spoken. This is the rule for what counts
 * as a request to repeat; the words themselves are kept by {@link Speak#lastSaid()}.
 */
public final class Repeat {

    private Repeat() { }

    /**
     * The whole sentence, and nothing else: «كرر»، «كررلي»، «عيد»، «أعد»، «قول تاني»، «ها؟».
     *
     * <p>«نعم» is not here on purpose: it is how he answers a question the app asked, and with the repeat rule sitting at
     * the top of the path it turned a confirmation into a repeat - the app asked «الساعة ٧؟»، he said «نعم»، and heard the
     * question again (owner's review, 18 December). «ايه»/«إيه» are out for the same reason: they answer as often as
     * they ask.
     */
    static final String[][] ASKS = {
        {"كرر"}, {"كررلي"}, {"كررها"}, {"كررليها"}, {"عيد"}, {"أعد"}, {"اعد"}, {"قول", "تاني"}, {"قولي", "تاني"},
        {"ها"}, {"ها؟"}, {"مش", "سامعك"}, {"مش", "سامع"},
        // «كمّل اللي كنت بتقوله» is the same request as «كرر» (owner's item 4, 18 December). The app speaks in whole
        // lines and keeps no half-spoken sentence, so continuing and saying it again are the same act here - and saying
        // it again is the honest one. «كمّل» on its own is NOT here: it is also how he tells the app to carry on with
        // a job, and that would turn a job into a repeat.
        // «كمّل» on its own is the whole sentence and is the same request (Muse's fifth set, S14, 19 December). It is safe
        // here precisely because the match is the whole sentence: «كمّل السطور الأول» has more words and is not this.
        {"كمّل"}, {"كمل"},
        {"كمّل", "اللي", "كنت", "بتقوله"}, {"كمل", "اللي", "كنت", "بتقوله"},
        {"كمّل", "اللي", "كنت", "بتقوله"}, {"كمّل", "كلامك"}, {"كمل", "كلامك"}
    };

    /**
     * The one repeat the app cannot do (Muse's fifth set, S17, 19 December): «كمّل من غير ما تقولها من الأول». The app
     * speaks in whole lines and keeps no half-spoken sentence, so it cannot carry on from a point. The set accepts «مش
     * بعرف»; saying the line again from the start and calling it «كمّل» would be pretending.
     */
    public static final String NO_HALF = "مش بعرف أكمّل من نص الكلام — أقدر أقول آخر جملة تاني من الأول";

    /** True when the sentence asks to carry on from a point the app does not keep. */
    public static boolean asksHalf(String said) {
        if (said == null) return false;
        String t = " " + NameSlot.norm(Normalize.of(said)) + " ";
        t = t.replaceAll("\\s+", " ");
        boolean carry = t.contains(" كمّل ") || t.contains(" كمل ") || t.contains(" كملي ") || t.contains(" كمل ");
        if (!carry) return false;
        return t.contains(" من غير ما تقولها ") || t.contains(" من غير ما تقوله ") || t.contains(" من الاول ")
                || t.contains(" من النص ") || t.contains(" من نص ") || t.contains(" من الاخر ")
                || t.contains(" من غير البداية ");
    }

    /** True when the sentence is only a request to say the last answer again. */
    public static boolean is(String said) {
        if (said == null) return false;
        String[] w = words(said);
        if (w.length == 0) return false;
        for (int i = 0; i < ASKS.length; i++) {
            if (ASKS[i].length != w.length) continue;
            boolean all = true;
            for (int k = 0; k < w.length; k++) {
                if (!w[k].equals(NameSlot.norm(Normalize.of(ASKS[i][k])))) { all = false; break; }
            }
            if (all) return true;
        }
        return false;
    }

    static String[] words(String said) {
        String t = NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", "").trim();
        return t.length() == 0 ? new String[0] : t.split("\\s+");
    }
}
