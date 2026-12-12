package ai.ingobia.voice;

/**
 * Whether the action actually landed, by the type of action, and never by "the screen changed".
 *
 * A tap that leaves the screen byte-identical is not automatically a failed step: a call starts, a toggle
 * flips, a field takes focus. So each kind of action has its own check:
 *
 *   NAVIGATION  the destination the step promised is on the screen
 *   TOGGLE      the switch is in the state he asked for
 *   MESSAGE     the message is in the thread AND the box is empty. A typed-but-not-sent message is a FAILURE
 *               and must never be learned as a success: that is the one rule this class exists to enforce.
 *   CALL        the phone is in a call, not merely that a dialler opened
 *   LAUNCH      the app he asked for is in front
 *
 * Anything that cannot be checked is UNVERIFIED, and unverified is never reported as success: the notification
 * says exactly that instead of claiming something it did not see.
 */
public final class Postcondition {

    public static final int NAVIGATION = 1, TOGGLE = 2, MESSAGE = 3, CALL = 4, LAUNCH = 5;

    public static final int VERIFIED = 0;
    public static final int FAILED = 1;
    public static final int UNVERIFIED = 2;

    /** What he hears, and what the log records. States, never instructions. */
    public static final String SAID_VERIFIED = "تم";
    public static final String SAID_FAILED = "مشتم — في حاجة وقفت";
    public static final String SAID_UNVERIFIED = "مش متأكد إنه تم — شوف الشاشة";

    private Postcondition() { }

    /** NAVIGATION: the thing the step promised is there. */
    public static int navigation(boolean expectedPresent, boolean screenReadable) {
        if (!screenReadable) return UNVERIFIED;
        return expectedPresent ? VERIFIED : FAILED;
    }

    /** TOGGLE: the switch ends in the state he asked for, whatever it was before. */
    public static int toggle(boolean want, Boolean now) {
        if (now == null) return UNVERIFIED;
        return now.booleanValue() == want ? VERIFIED : FAILED;
    }

    /**
     * MESSAGE: in the thread and the box empty. Both, or it did not send. A typed caption with no attachment,
     * or a box still holding the text, is a failure even though the screen looks right.
     */
    public static int message(boolean inThread, boolean boxEmpty, boolean readable) {
        if (!readable) return UNVERIFIED;
        return inThread && boxEmpty ? VERIFIED : FAILED;
    }

    /** CALL: the phone reports a call, not a dialler. */
    public static int call(Integer state, boolean readable) {
        if (!readable || state == null) return UNVERIFIED;
        // 2 is OFFHOOK on Android: a call is up. 1 is RINGING, which is not a completed call yet.
        return state.intValue() == 2 ? VERIFIED : FAILED;
    }

    /** LAUNCH: the package in front is the one he asked for. */
    public static int launch(String foregroundPkg, String wantPkg) {
        if (foregroundPkg == null || foregroundPkg.trim().length() == 0) return UNVERIFIED;
        if (wantPkg == null || wantPkg.trim().length() == 0) return UNVERIFIED;
        return foregroundPkg.trim().equals(wantPkg.trim()) ? VERIFIED : FAILED;
    }

    /** The sentence for the notification, in his words. */
    public static String said(int verdict) {
        if (verdict == VERIFIED) return SAID_VERIFIED;
        if (verdict == FAILED) return SAID_FAILED;
        return SAID_UNVERIFIED;
    }

    /** One token for the log line and the decision line's outcome field. */
    public static String code(int verdict) {
        if (verdict == VERIFIED) return "verified";
        if (verdict == FAILED) return "failed";
        return "unverified";
    }

    /** Only a verified action may be learned as a success. */
    public static boolean learnable(int verdict) {
        return verdict == VERIFIED;
    }

    public static String kindName(int kind) {
        if (kind == NAVIGATION) return "navigation";
        if (kind == TOGGLE) return "toggle";
        if (kind == MESSAGE) return "message";
        if (kind == CALL) return "call";
        if (kind == LAUNCH) return "launch";
        return "unknown";
    }
}
