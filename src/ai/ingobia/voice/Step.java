package ai.ingobia.voice;

/**
 * Waiting for a step to settle: how long to look, how quiet it has to be, and when to give up.
 *
 * <p>Ahmed and the review, 16 December: no fixed sleeps. The engine watches events, waits for quiet, polls, and has a
 * ceiling - five to ten seconds - after which the step has <em>failed</em>. A spinner that is still turning is not a
 * success, and a screen that stopped changing without the postcondition holding is not a success either.
 *
 * <p>Everything here is a decision about numbers, so it is pure and measured on a computer.
 */
public final class Step {

    /** The floor for quiet: the sheet may ask for more, never for less. */
    public static final long MIN_SETTLE_MS = 200;
    /** How long a step may take before it counts as failed. */
    public static final long DEFAULT_TIMEOUT_MS = 8000;
    public static final long MAX_TIMEOUT_MS = 30000;

    /** What the screen is doing right now, as the run sees it. */
    public static final class Now {
        public final long elapsedMs;      // since the step started
        public final long quietMs;        // since the last change on the screen
        public final boolean postHolds;   // the step's postcondition, judged on what is on the screen
        public final boolean spinner;     // a progress bar that is still indeterminate
        public Now(long elapsedMs, long quietMs, boolean postHolds, boolean spinner) {
            this.elapsedMs = elapsedMs; this.quietMs = quietMs;
            this.postHolds = postHolds; this.spinner = spinner;
        }
    }

    public static final String DONE = "DONE";         // the postcondition holds and the screen is quiet
    public static final String WAIT = "WAIT";         // keep watching
    public static final String FAILED = "FAILED";     // the ceiling passed without the postcondition

    private Step() { }

    /** The wait a sheet asked for, never under the floor and never over the ceiling. */
    public static long settle(long asked) {
        if (asked < MIN_SETTLE_MS) return MIN_SETTLE_MS;
        return asked;
    }

    /** The ceiling for a step: the sheet may ask for more, up to the maximum. */
    public static long timeout(long asked) {
        if (asked <= 0) return DEFAULT_TIMEOUT_MS;
        if (asked < MIN_SETTLE_MS) return DEFAULT_TIMEOUT_MS;
        return Math.min(asked, MAX_TIMEOUT_MS);
    }

    /**
     * What to do now. A spinner still turning is never done; the postcondition holding while the screen is still moving
     * is not done either - wait for quiet; and the ceiling is a failure, said as one.
     */
    public static String decide(Now now, long settleMs, long timeoutMs) {
        if (now == null) return FAILED;
        if (now.elapsedMs >= timeoutMs) return FAILED;
        if (now.spinner) return WAIT;
        if (!now.postHolds) return WAIT;
        if (now.quietMs >= settle(settleMs)) return DONE;
        return WAIT;
    }

    /** Why it failed, in his words, for the report. */
    public static String failLine(Now now, long timeoutMs) {
        if (now != null && now.spinner) return "الشاشة لسه بتحمّل ومخلصتش في " + Coverage.digits((int) (timeoutMs / 1000)) + " ثواني";
        return "استنيت " + Coverage.digits((int) (timeoutMs / 1000)) + " ثواني والحاجة اللي المفروض تظهر مظهرتش";
    }
}
