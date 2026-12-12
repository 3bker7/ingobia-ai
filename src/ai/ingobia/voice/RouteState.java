package ai.ingobia.voice;

/**
 * How much a learned route is trusted, and when it stops being trusted. A route starts as a proposal from
 * the internet table, becomes OBSERVED the first time the phone actually sees it work, and only becomes
 * CONFIRMED after three observations in three separate sessions. An app update drops it back to PROPOSED,
 * because the screen it was learned on is no longer the screen that is there.
 *
 * OBSERVED is usable, and that is a deliberate choice: he will not teach the app, so waiting for three
 * sessions would mean it can do nothing on the first day. The confirmation screen still stands between
 * any route and any action.
 */
public final class RouteState {

    public static final int PROPOSED = 0, OBSERVED = 1, CONFIRMED = 2, SUSPENDED = 3;

    /** Three separate sessions, not three presses in one. */
    public static final int CONFIRM_SESSIONS = 3;

    private RouteState() { }

    public static String name(int state) {
        switch (state) {
            case OBSERVED: return "OBSERVED";
            case CONFIRMED: return "CONFIRMED";
            case SUSPENDED: return "SUSPENDED";
            default: return "PROPOSED";
        }
    }

    /** The state after one successful observation, in a session that had not already counted. */
    public static int afterObservation(int state, int sessions, boolean newSession) {
        if (state == SUSPENDED) return SUSPENDED;          // a suspended route needs a person, not a counter
        if (state == CONFIRMED) return CONFIRMED;          // nothing demotes a route that works
        int seen = sessions + (newSession ? 1 : 0);
        if (seen < 1) return state;                        // an observation that did not count is not one
        // a proposal only ever becomes an observation: no counter, however corrupted, can confirm a route
        // that was never seen working
        if (state == PROPOSED) return OBSERVED;
        return seen >= CONFIRM_SESSIONS ? CONFIRMED : OBSERVED;
    }

    /** An app update invalidates what was learned about its screens. */
    public static int afterAppUpdate(int state) {
        return state == SUSPENDED ? SUSPENDED : PROPOSED;
    }

    /**
     * Usable for a real request: an observed or confirmed route, never a proposal or a suspended one.
     * Usable is not the same as free to act, and the difference is decided by mayAct below.
     */
    public static boolean usable(int state) {
        return state == OBSERVED || state == CONFIRMED;
    }

    /**
     * The execution boundary, in the one place it is read. Every usable route acts only when he has just
     * pressed the confirmation screen, which is what userConfirmed means - including a CONFIRMED one.
     * Navigating inside an app is an action, and his rule was a button before any action. PROPOSED and
     * SUSPENDED never act. This is the rule, not a comment about the rule.
     */
    public static boolean mayAct(int state, boolean userConfirmed) {
        if (state == OBSERVED || state == CONFIRMED) return userConfirmed;
        return false;
    }

    /** True when this route cannot act without the confirmation screen in front of him right now. */
    public static boolean needsConfirmation(int state) {
        return state == OBSERVED || state == CONFIRMED;
    }

    /**
     * Whether this observation happened in a session the route has not already counted. The stored token is
     * written by the phone and compared with the one this run of the app is holding: three presses in one
     * sitting are one session, however many they are.
     */
    public static boolean newSession(String stored, String current) {
        if (current == null || current.length() == 0) return false;
        if (stored == null || stored.length() == 0) return true;
        return !stored.equals(current);
    }

    /** What he is told when the route is not usable yet. */
    public static String say(int state) {
        if (state == SUSPENDED) return "المسار ده اتوقف — محتاج أعيده";
        if (state == PROPOSED) return "المسار ده لسه مقترح ومجربش — هجربه الأول";
        return "";
    }
}
