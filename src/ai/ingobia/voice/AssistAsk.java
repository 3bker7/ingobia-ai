package ai.ingobia.voice;

/**
 * The proposal the app made out loud, waiting for his answer: «أصحيك بكره الساعة ٨ الصبح — أظبطه؟».
 *
 * <p>On the phone that question opened a screen with two buttons, and a man talking to a voice assistant answers with
 * his voice: «أيوه» went nowhere, and the alarm was never set (found 24 December, main's second column - a proposal
 * that runs on his yes). The proposal is kept here for a short time, the same way a message waiting for its yes is
 * kept, and the answer rules are the same: an explicit «أيوه» runs it, a soft «تمام» asks again, and anything else
 * spends the question and is read as what it is (rule 31: a yes answers only the moment it was given in).
 */
public final class AssistAsk {

    /** How long the question waits. The same window a message waiting for its yes gets. */
    public static final long LIFE_MS = Consent.SEND_LIFE_MS;

    private static int kind = Assist.NONE;
    private static long at;
    private static String what = "";
    private static String every = "";
    private static String said = "";
    private static long askedAt;

    private AssistAsk() { }

    /** Keeps the proposal the app just said out loud. */
    public static synchronized void offer(int k, long moment, String text, String repeat, long now) {
        offer(k, moment, text, repeat, now, "");
    }

    /** The same, keeping the sentence he said: the line that says the repeat back needs it to name the day. */
    public static synchronized void offer(int k, long moment, String text, String repeat, long now, String sentence) {
        kind = k;
        at = moment;
        what = text == null ? "" : text;
        every = repeat == null ? "" : repeat;
        askedAt = now;
        said = sentence == null ? "" : sentence;
    }

    /** True while a proposal is still waiting for its answer. */
    public static synchronized boolean waiting(long now) {
        return askedAt > 0 && Consent.fresh(now, askedAt, LIFE_MS);
    }

    public static synchronized int kind() { return kind; }
    public static synchronized long at() { return at; }
    public static synchronized String what() { return what; }
    public static synchronized String every() { return every; }

    /** The sentence the offer was made from, so every path that says it back can name the day. */
    public static synchronized String said() { return said; }

    /** The question is spent, whether he answered or said something else. */
    public static synchronized void clear() { kind = Assist.NONE; at = 0; what = ""; every = ""; said = ""; askedAt = 0; }
}
