package ai.ingobia.voice;

/**
 * The one gate a spoken result must pass before anything is executed. Pure logic, no Android,
 * so it can be tested off the device.
 */
public final class Gate {

    private Gate() { }

    public static boolean accepts(int sessionAtStart, int currentSession, boolean muted, String text) {
        if (sessionAtStart < 0) return false;               // no listening session was opened
        if (sessionAtStart != currentSession) return false;  // a stale result from an older session
        if (muted) return false;                             // the app is speaking or just spoke
        return !Echo.reject(text);                           // own words, ghosts, or too thin
    }
}
