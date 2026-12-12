package ai.ingobia.voice;

/**
 * How long to wait before looking at the screen again.
 *
 * The execution loop used to sleep a fixed 500 to 900 ms between steps whatever the screen was doing, so a
 * simple command spent three to five seconds asleep with the answer already on screen. This paces the loop on
 * the screen instead: look again almost immediately when something changed, and only fall back to the old
 * patience when nothing has moved for several looks.
 *
 * It is not a cap on thinking and it never shortens a wait that is doing work: it shortens a wait that has
 * nothing left to wait for. The slowest step here is the same 900 ms the loop already used, so the worst case
 * is no worse than today and the common case is several times faster.
 *
 * One thing changed after he described how he uses the phone himself: open, wait, scroll, read, tap. The gap
 * after an action is a person's pause, not the shortest gap the machine can manage. It is named once, STEP_MS,
 * so it reads as one decision rather than a number scattered through the flows, and it is the only place a
 * step-to-step delay is set: the app should look like someone using the phone, not like a script hammering it.
 */
public final class Pace {

    /**
     * The pause a person leaves between one action and the next. Named here and nowhere else: this is the
     * decision about how the app feels, not a timeout. It is the one number to change if he says it is too slow
     * or too jumpy.
     */
    public static final long STEP_MS = 320L;

    /** A look with nothing to act on yet: the loop is watching, not acting. */
    public static final long MOVED = 80L;
    /** The step moved or the screen changed: the next look comes after the human pause, not at once. */
    public static final long CHANGED = STEP_MS;
    /** One look with nothing new: still patient, but not asleep. */
    public static final long STILL_ONE = 300L;
    /** Two looks with nothing new. */
    public static final long STILL_TWO = 500L;
    /** Nothing has moved for a while: the loop's old fixed patience, so a stuck screen is no worse than today. */
    public static final long STILL_MANY = 800L;

    private Pace() { }

    /**
     * @param changed whether the screen or the step state moved since the last look
     * @param stillTicks how many consecutive looks have found nothing new
     */
    public static long next(boolean changed, int stillTicks) {
        if (changed) return CHANGED;
        if (stillTicks <= 0) return MOVED;
        if (stillTicks == 1) return STILL_ONE;
        if (stillTicks == 2) return STILL_TWO;
        return STILL_MANY;
    }

    /** The same, for a caller that only knows "the step finished, go again": the human pause. */
    public static long afterStep() {
        return STEP_MS;
    }

    /** How long the app must keep its own mouth shut before it listens again. */
    public static final long OWN_VOICE_MS = 900L;

    /**
     * The gap before listening again. It is 300 ms only while the app's own speech may still be playing, because
     * listening sooner means transcribing itself; when it has been quiet, the gap is short. The fixed 300 ms was
     * paid on every single command, spoken or not.
     */
    public static long retryGap(long now, long lastSaidAt) {
        if (lastSaidAt > 0 && now - lastSaidAt < OWN_VOICE_MS) return 300L;
        return 80L;
    }

    /** One line for the log, so a slow flow can be read back as the waits it actually took. */
    public static String line(long delay, int stillTicks) {
        return "انتظار " + delay + " مللي (" + stillTicks + " نظرة من غير جديد)";
    }
}
