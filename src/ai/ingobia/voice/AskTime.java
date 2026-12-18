package ai.ingobia.voice;

/**
 * The question the app asked about a time, and the sentence that asked it.
 *
 * <p>Owner's review, 18 December, item 6: «الفجر» now asks «الفجر عندك كام؟» - and nothing was there to take the answer.
 * A question with no place to put its answer is not a question, it is a dead end. While it waits, an answer that is only
 * a time («خمسة»، «الساعة ٥»، «بعد ساعة») is joined to the sentence that asked, and the whole request runs again.
 *
 * <p>Short on purpose: two minutes, the same window the permission ask uses. A time answer that arrives later is not an
 * answer to this question.
 */
public final class AskTime {

    public static final long TTL_MS = 120000L;

    private static String original = "";
    private static long askedAt;

    private AskTime() { }

    /** The sentence that asked for a time, kept until the answer comes or the window closes. */
    public static synchronized void put(String said, long now) {
        original = said == null ? "" : said;
        askedAt = now;
    }

    /** The sentence waiting for a time, or "" when nothing is waiting or the window has passed. */
    public static synchronized String pending(long now) {
        if (original.length() == 0) return "";
        if (now - askedAt > TTL_MS) { original = ""; return ""; }
        return original;
    }

    public static synchronized void clear() { original = ""; askedAt = 0; }

    /**
     * The request with the answer in it: «نبهني الفجر» + «خمسة» is «نبهني الفجر الساعة خمسة», which the same path reads
     * the same way as if he had said it in one breath.
     */
    public static String merge(String original, String answer) {
        String o = original == null ? "" : original.trim();
        String a = answer == null ? "" : answer.trim();
        if (o.length() == 0 || a.length() == 0) return o;
        if (a.contains("الساعة") || a.contains("الساعه")) return o + " " + a;
        // a length is not a clock time: «بعد ساعة» is joined as it is, or the sentence becomes «الساعة بعد ساعة»
        if (a.startsWith("بعد") || a.startsWith("بعدين") || a.contains("بعد ")) return o + " " + a;
        return o + " الساعة " + a;
    }
}
