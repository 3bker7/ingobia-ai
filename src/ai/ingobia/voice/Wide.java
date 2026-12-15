package ai.ingobia.voice;

/**
 * Whether the accessibility service is allowed to see every window right now.
 *
 * The service lives inside WhatsApp: the system holds it to those two packages, and that list is the only thing
 * that makes the permission text in Android's settings true. It widens to every window for exactly one reason,
 * a learning walk on an app it has not seen, and it must narrow again however that walk ends.
 *
 * It used not to. The narrowing lived in one branch, the successful one, so a walk that stopped, that found the
 * button gone, or that the owner cancelled left the service reading every window until the next restart, and a
 * restart re-applied the wide list because the flag was static. The list is the enforcement, so a widened service
 * is the whole promise broken quietly.
 *
 * So the state lives here, in one place, with one way back, and a service that has just connected always comes
 * back narrow: a fresh service has no walk running, whatever the process before it was doing.
 */
public final class Wide {

    /** The reasons it narrows, named so the log says which exit did it rather than only that something did. */
    public static final String STARTED = "explore", FINISHED = "finished", STOPPED = "stopped",
            STOP_DECISION = "stop_decision", BUTTON_GONE = "button_gone", RESTART = "restart", GONE = "gone",
            BROWSE = "browse";

    private static boolean wide = false;
    private static boolean browsing = false;
    private static String reason = "";

    private Wide() { }

    /** A walk is starting: every window, for as long as it runs. */
    public static synchronized void begin() {
        wide = true;
        reason = STARTED;
    }

    /** The one way back. Called from every exit, and from the finally that no exit can skip. */
    public static synchronized void narrow(String why) {
        wide = false;
        reason = why == null ? "" : why;
    }

    /**
     * A read in the browser is running: the screen to read is the browser's, and the service that only watches
     * WhatsApp cannot see it at all - {@code getRootInActiveWindow} answers null and the search stops with
     * "I cannot read the screen". It widens for the read and narrows when the read ends, however it ends.
     */
    public static synchronized void beginBrowse() {
        browsing = true;
        reason = BROWSE;
    }

    /** The read is over. The browser is not watched a moment longer than the read. */
    public static synchronized void endBrowse(String why) {
        browsing = false;
        reason = why == null ? "" : why;
    }

    public static synchronized boolean isBrowsing() { return browsing; }

    /** True when the service may see more than WhatsApp, for either reason. */
    public static synchronized boolean isWide() { return wide || browsing; }

    public static synchronized String reason() { return reason; }

    /**
     * A service has connected. It comes back narrow, and says so when it had to undo a wide state left behind.
     * @return true when a wide state was undone by the restart
     */
    public static synchronized boolean onConnected() {
        boolean was = wide || browsing;
        wide = false;
        browsing = false;
        reason = RESTART;
        return was;
    }

    /** Tests only. */
    public static synchronized void clear() {
        wide = false;
        browsing = false;
        reason = "";
    }
}
