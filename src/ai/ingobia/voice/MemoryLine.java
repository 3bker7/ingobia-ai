package ai.ingobia.voice;

/**
 * Whether a line may still be written into his memory, and when it belongs to.
 *
 * <p>Gate review, 22 December: the refusal lived in the calling path - {@code ListeningService} asked before it
 * called the store - so the store itself had no idea what a turn was. A turn that was cut and then wrote after the
 * next one began took the NEXT turn's start time, tied with it, and the tie handed back the older sentence. And a
 * caller that nobody thought of (a background path, a download, a feature added later) would have written the same
 * wrong line in silence, with no test able to see it because the test knew only about {@link TurnMark}.
 *
 * <p>So the rule lives here, in one place, and the store asks it: a line from a turn the watchdog ended is refused,
 * and the line's time is the time its own turn began.
 */
public final class MemoryLine {

    private MemoryLine() { }

    private static long lastAt = 0L;
    private static int lastTurn = -1;

    /** The turn that ended before it finished writing: the line it would write is not written. */
    public static boolean closed(int turn) { return TurnMark.expired(turn); }

    /** True when the store may write this turn's line at all. */
    public static boolean accept(int turn) { return !closed(turn); }

    /**
     * When this line belongs to: the moment its own turn began, and never a newer one.
     *
     * <p>A turn that began in the same millisecond as another is ordered by its number, so the order of the memory is
     * the order he said the sentences in, never the order the threads happened to wake in.
     */
    public static synchronized long take(int turn, long beganAt) {
        if (beganAt <= 0) beganAt = System.currentTimeMillis();
        long at = beganAt;
        if (at <= lastAt && turn > lastTurn) at = lastAt + 1;
        if (at >= lastAt) {
            lastAt = at;
            lastTurn = turn;
        }
        return at;
    }
}
