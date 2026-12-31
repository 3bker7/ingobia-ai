package ai.ingobia.voice;

/**
 * The two call-log questions the app could not read (Muse's fifth set, S11 and S12, 19 December):
 * «مين آخر حد كلمته» - the last call he made - and «فيه مكالمات من محمود» - the calls from one person.
 *
 * <p>Pure on purpose: what the sentence asks and whose calls it asks about are read here, off the phone; the reading of
 * the call log itself belongs to the phone.
 */
public final class CallAsk {

    public static final String OUTGOING = "OUTGOING";
    public static final String FROM = "FROM";

    private CallAsk() { }

    /** "OUTGOING", "FROM", or "" when the sentence asks neither. */
    public static String kind(String said) {
        if (said == null) return "";
        String t = " " + NameSlot.norm(Normalize.of(said)) + " ";
        t = t.replaceAll("\\s+", " ");
        boolean calls = has(t, "مكالمات") || has(t, "مكالمه") || has(t, "مكالمة") || has(t, "مكالم") || has(t, "اتصلت")
                // «رنات» is the same question in his words: «في رنات من ولادي؟»
                || has(t, "رنات") || has(t, "رنه") || has(t, "رنة")
                // «حد كلمني من العيادة؟» is the same question with a place in it (1 January): the sentence names who
                // called and where from, and without «كلمني» here the whole question was unread - the app asked
                // «مفهمتش» about a call log it can read.
                || has(t, "كلمني") || has(t, "كلمنى") || has(t, "كلموني");
        // the calls from one person: «فيه مكالمات من محمود»
        if (calls && has(t, "من") && person(said).length() > 0) return FROM;
        // the last call he made: «مين آخر حد كلمته» - the pronoun at the end of the verb is the mark
        if (has(t, "كلمته") || has(t, "اتصلت") || has(t, "رنيت") || has(t, "كلمت")) return OUTGOING;
        return "";
    }

    /** The person the sentence names, or "" when it names none. */
    public static String person(String said) {
        if (said == null) return "";
        String[] w = said.trim().split("\\s+");
        for (int i = 0; i < w.length - 1; i++) {
            if (NameSlot.norm(Normalize.of(w[i])).equals("من")) {
                String rest = w[i + 1].replaceAll("[\\p{Punct}؟،]", "").trim();
                String n = NameSlot.norm(Normalize.of(rest));
                if (n.length() >= 2 && !n.equals("مين") && !n.equals("غير")) return rest;
            }
        }
        return "";
    }

    static boolean has(String spaced, String word) {
        return (" " + spaced.trim() + " ").indexOf(" " + word + " ") >= 0;
    }
}
