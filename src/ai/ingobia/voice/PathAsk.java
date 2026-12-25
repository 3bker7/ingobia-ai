package ai.ingobia.voice;

/**
 * «هفتح انستجرام، وأدور على ستوري عمر. أفتح؟» — the question before the app moves inside a program, kept until he
 * answers it.
 *
 * <p>Main, 23 December: the path is said back in his words before anything moves, because a wrong step inside an app
 * is his account doing something he did not ask for. The app composed that line ({@link SectionPath#ask}) and then
 * opened the program without ever saying it: the read-back was assigned to a variable nothing read, and the ask was
 * called by nothing but its own test (found 26 December, walking the path «افتح ستوري عمر على الانستجرام» end to
 * end). A sentence that names a place inside a program and a person in it moved his phone in silence.
 *
 * <p>Same shape as {@link AppAsk}, because it is the same moment: the question is kept for a short time, an answer
 * that comes after that time answers nothing (rule 31 - a yes has a moment), a yes runs the same sentence again
 * through the same path so there is one way in and not two, and the confirmation is good for one run, so the same
 * sentence said again asks again instead of opening on a yes he gave to something else.
 *
 * <p>A no spends the question and nothing moves. Opening a program is not a send and not a payment, so a soft yes
 * counts - but a yes that carries a no inside it («آه بس لأ») is read by {@link Yes} and is not a yes.
 */
public final class PathAsk {

    /** How long the question waits. The same window a proposal gets. */
    public static final long LIFE_MS = 120000L;

    private static String waiting = "";
    private static long askedAt;

    /** The sentence he may run once without being asked again, and when he said yes to it. */
    private static String allowed = "";
    private static long allowedAt;

    private PathAsk() { }

    /** Keeps the sentence the app asked about, and when it asked. */
    public static synchronized void offer(String sentence, long now) {
        waiting = norm(sentence);
        askedAt = waiting.length() == 0 ? 0 : now;
    }

    /** True while the question is still waiting for an answer. */
    public static synchronized boolean waiting(long now) {
        return waiting.length() > 0 && Consent.fresh(now, askedAt, LIFE_MS);
    }

    /** The sentence the app asked about. */
    public static synchronized String sentence() { return waiting; }

    /** The question is spent, whether he answered it or said something else. */
    public static synchronized void clear() {
        waiting = "";
        askedAt = 0;
    }

    /** He said yes: this sentence may run once without the question. */
    public static synchronized void confirm(String sentence, long now) {
        allowed = norm(sentence);
        allowedAt = allowed.length() == 0 ? 0 : now;
        clear();
    }

    /**
     * True once, for the sentence he answered yes to: the confirmation is taken whether it fits or not, so a yes
     * given to one sentence never opens another one, and a second run of the same sentence asks again.
     */
    public static synchronized boolean take(String sentence, long now) {
        String had = allowed;
        long at = allowedAt;
        allowed = "";
        allowedAt = 0;
        if (had.length() == 0 || at <= 0) return false;
        return had.equals(norm(sentence)) && Consent.fresh(now, at, LIFE_MS);
    }

    /** The same reading of a sentence every time: the folded text, so a diacritic or a tatweel changes nothing. */
    static String norm(String s) {
        if (s == null) return "";
        return NameSlot.norm(Normalize.of(s)).replaceAll("\\s+", " ").trim();
    }
}
