package ai.ingobia.voice;

/**
 * The one gate a spoken result must pass before anything is executed. Pure logic, no Android,
 * so it can be tested off the device. It also says why it said no, so the screen can tell him.
 */
public final class Gate {

    public static final int OK = 0;
    public static final int NO_SESSION = 1;
    public static final int STALE = 2;
    public static final int MUTED = 3;
    public static final int OWN_WORDS = 4;
    public static final int GHOST = 5;
    public static final int THIN = 6;

    private Gate() { }

    public static int check(int sessionAtStart, int currentSession, boolean muted, String text) {
        if (sessionAtStart < 0) return NO_SESSION;           // no listening session was opened
        if (sessionAtStart != currentSession) return STALE;  // a stale result from an older session
        if (muted) return MUTED;                             // the app is speaking or just spoke
        if (text == null || Echo.tooThin(text)) return THIN;
        if (Echo.isHallucination(text)) return GHOST;        // the engine invented it on noise
        if (Echo.isOwnVoice(text)) return OWN_WORDS;         // the app's own sentence came back
        return OK;
    }

    public static boolean accepts(int sessionAtStart, int currentSession, boolean muted, String text) {
        return check(sessionAtStart, currentSession, muted, text) == OK;
    }

    /** The reason in words for the line under the microphone. */
    public static String reason(int code) {
        switch (code) {
            case NO_SESSION: return "مفيش جلسة سماع";
            case STALE: return "صوت قديم — قوله تاني";
            case MUTED: return "البرنامج كان بيتكلم";
            case OWN_WORDS: return "ده كلام البرنامج نفسه";
            case GHOST: return "مفيش كلام حقيقي — صوت واطي";
            case THIN: return "الصوت قصير أوي";
            default: return "";
        }
    }
}
