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
        {"ها"}, {"ها؟"}, {"مش", "سامعك"}, {"مش", "سامع"}
    };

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
