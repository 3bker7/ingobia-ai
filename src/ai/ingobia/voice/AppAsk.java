package ai.ingobia.voice;

/**
 * «تقصد برنامج اسمه «يوتوب»؟» — the question a name-shaped phrase earns, waiting for his answer.
 *
 * <p>Main, 25 December: a question with no path is the same defect as a claim with no proof. The app asked
 * «تقصد يوتيوب؟» in one place and nothing took the yes, so the answer went nowhere and the phrase was lost. This is
 * the question kept for a short time, the way a proposal and a message are kept: an explicit «أيوه» runs the open it
 * asked about through the same path a spoken sentence takes, a softer yes asks again, and anything else spends the
 * question (rule 31: a yes answers only the moment it was given in).
 */
public final class AppAsk {

    /** How long the question waits. The same window a proposal gets. */
    public static final long LIFE_MS = 120000L;

    private static String name = "";
    private static long askedAt;

    private AppAsk() { }

    /** Keeps the name the app asked about, and when it asked. */
    public static synchronized void offer(String app, long now) {
        name = app == null ? "" : app.trim();
        askedAt = now;
    }

    /** True while the question is still waiting for an answer. */
    public static synchronized boolean waiting(long now) {
        return askedAt > 0 && name.length() > 0 && Consent.fresh(now, askedAt, LIFE_MS);
    }

    /** The name the app asked about. */
    public static synchronized String name() { return name; }

    /** The question is spent, whether he answered or said something else. */
    public static synchronized void clear() { name = ""; askedAt = 0; }
}
