package ai.ingobia.voice;

/**
 * A message that is waiting for his yes.
 *
 * <p>Main's instruction, 21 December: «اكتب لسارة انى هروح السوق» is a message to a person, and what came out of it
 * may have been heard wrong - so it never leaves on its own, and the question is not «هتبعت إيه؟» (which asks him to
 * say it all again) but a confirmation in the words the app understood: «هبعت لسارة: أنا هروح السوق. أبعتها؟».
 *
 * <p>The message is kept here between the question and the answer, for a short time only, and the answer has to be
 * an explicit yes: «تمام» and «ماشي» agree with a fact, they do not send a message (Ahmed's rule, 16 December). A
 * sentence that is anything else drops the message and goes on to be read as what it is - a question left hanging
 * would eat the next thing he says.
 */
public final class SendAsk {

    /** How long the message waits for an answer. A yes after a minute is an answer to something else. */
    public static final long LIFE_MS = 90000L;

    private static Command waiting;
    private static long at;
    // the name and the words that were said back to him: a yes answers those, not whatever the command holds now
    private static String askedName = "";
    private static String askedText = "";

    private SendAsk() { }

    /** Keeps the message and returns the sentence he hears. */
    public static synchronized String offer(Command message, long now) {
        waiting = message;
        at = now;
        askedName = message == null || message.target == null ? "" : message.target;
        askedText = message == null || message.text == null ? "" : message.text;
        return line(message == null ? "" : message.target, message == null ? "" : message.text);
    }

    /** The sentence the app says before anything leaves the phone. */
    public static String line(String who, String text) {
        String name = who == null ? "" : who.trim();
        String body = text == null ? "" : text.trim();
        if (name.length() == 0) return "هبعت الرسالة دي؟ " + body;
        if (body.length() == 0) return "هبعت لـ" + name + "؟";
        return "هبعت لـ" + name + ": " + body + ". أبعتها؟";
    }

    /** The message waiting for an answer, or null when nothing is waiting or the time is up. */
    public static synchronized Command pending(long now) {
        if (waiting == null) return null;
        if (now - at > LIFE_MS) { waiting = null; askedName = ""; askedText = ""; return null; }
        return waiting;
    }

    /**
     * Whether the message still says what he was asked about. «كلم محمود» then a new «ابعت لطارق …» while the question
     * was still open would otherwise send words he never heard confirmed (main, 24 December).
     */
    public static synchronized boolean stillAsked(Command message) {
        if (message == null) return false;
        return Consent.sameSend(askedName, askedText, message.target, message.text);
    }

    /**
     * The message, once: the answer is spent whether it was a yes or a no. What was said back to him stays until
     * {@link #clear()}, so the caller can check the answer is for the message he heard before it runs.
     */
    public static synchronized Command take() {
        Command c = waiting;
        waiting = null;
        return c;
    }

    /** True when a question was asked and its life ran out: a yes now answers something that is no longer there. */
    public static synchronized boolean expired(long now) {
        return waiting == null && at > 0 && now - at > LIFE_MS;
    }

    public static synchronized void clear() { waiting = null; askedName = ""; askedText = ""; at = 0; }
}
