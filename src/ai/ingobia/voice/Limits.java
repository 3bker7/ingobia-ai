package ai.ingobia.voice;

/**
 * The clock on the walk: no page and no walk may hold the screen forever.
 *
 * <p>His rule, 15 December: the worst thing that can happen on his phone is a screen that stands still - no report, no
 * reason. So the walk carries two ceilings, and both end it out loud: one page may not take more than {@link #PAGE_MS}
 * (read it, press, read it back), and the whole walk may not take more than {@link #WALK_MS}. When a ceiling is
 * passed the walk stops itself and says how many seconds it waited and which page it was standing on, because a stop
 * he can read is worth more than a wait he cannot explain.
 *
 * <p>Pure, so the ceiling is tested without a phone and without the network.
 */
public final class Limits {

    /** One page: read it, press a link on it, read what came back. */
    public static final long PAGE_MS = 25000L;

    /** The whole walk, five pages or not. */
    public static final long WALK_MS = 120000L;

    /** Waiting for an assistant's answer: read after each short step, and stop waiting after this. */
    public static final long ANSWER_MS = 40000L;

    /** One step of that wait. */
    public static final long ANSWER_STEP_MS = 8000L;

    public final long pageMs;
    public final long walkMs;

    public Limits(long pageMs, long walkMs) {
        this.pageMs = pageMs > 0 ? pageMs : PAGE_MS;
        this.walkMs = walkMs > 0 ? walkMs : WALK_MS;
    }

    /** The ceilings his phone runs with. */
    public static Limits standard() {
        return new Limits(PAGE_MS, WALK_MS);
    }

    /** Whether the time since this start is past this ceiling. */
    public boolean over(long startedAt, long budgetMs) {
        return System.currentTimeMillis() - startedAt > budgetMs;
    }

    /** Whole seconds, rounded up, for a sentence he reads on the screen: half a second is still a second of waiting. */
    public static int seconds(long ms) {
        long s = (ms + 999L) / 1000L;
        if (s < 0) return 0;
        return s > 3600 ? 3600 : (int) s;
    }
}
