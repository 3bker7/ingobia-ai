package ai.ingobia.voice;

/**
 * The way a result reaches the elder screen without the rest of the app knowing that screen exists.
 *
 * The notification and the big screen have to say the same thing, and the only way to keep them from drifting is a
 * single hand-over point: everything that reports a result reports it here, and the screen listens if it is open.
 * Nothing is kept when it is closed, so a result is never shown later as if it had just happened.
 */
public final class ElderFeed {

    /** What the elder screen does with a result: shows it, and says it. */
    public interface Listener {
        void result(String text, boolean ok);
    }

    private static volatile Listener live;

    private ElderFeed() { }

    public static void attach(Listener l) { live = l; }

    public static void detach(Listener l) { if (live == l) live = null; }

    public static boolean open() { return live != null; }

    public static void result(String text, boolean ok) {
        Listener l = live;
        if (l == null) return;
        l.result(text == null ? "" : text, ok);
    }
}
