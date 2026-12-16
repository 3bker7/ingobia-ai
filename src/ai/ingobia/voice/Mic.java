package ai.ingobia.voice;

/**
 * When the phone is allowed to listen. Nothing is heard unless he presses.
 *
 * <p>Why this is the gate, 16 December: the engine was measured on eighty clips of ordinary speech that were not
 * commands at all, and it produced a command on forty-eight of them. A phone that listens all the time therefore takes
 * an order out of the television. The answer is not a better filter, it is that the microphone is closed until he opens
 * it: a «اتكلم» button he presses and holds, and the listening stops when he lets go.
 *
 * <p>Always-on listening is still there as a choice, off by default, and the screen says what it costs - it gets it
 * wrong more often and it heats the phone - so the choice is his and it is made with the price in front of him.
 */
public final class Mic {

    /** The button he presses. */
    public static final String HOLD = "اتكلم";

    /** What the always-on choice costs, in his words, always visible next to it. */
    public static final String WARN = "السماع الدائم بيغلط أكتر وبيسخّن التليفون — سيبه مقفول إلا لو محتاجه";

    /** Said when he presses and the app has no permission yet. */
    public static final String NEED_PERMISSION = "محتاج إذن المايك الأول";

    public static final String OFF = "OFF";
    public static final String ONCE = "ONCE";
    public static final String CONTINUOUS = "CONTINUOUS";

    private Mic() { }

    /**
     * What the microphone does right now: closed unless he is pressing, or unless he turned always-on on himself.
     * Always-on wins over the button because it is the bigger permission, and it can only be on because he asked.
     */
    public static String mode(boolean continuousOn, boolean pressed) {
        if (continuousOn) return CONTINUOUS;
        return pressed ? ONCE : OFF;
    }

    /** Whether the microphone may be open at all. */
    public static boolean listening(boolean continuousOn, boolean pressed) {
        return !OFF.equals(mode(continuousOn, pressed));
    }

    /** What the always-on button says, given where it stands now. */
    public static String continuousLabel(boolean continuousOn) {
        return continuousOn ? "السماع الدائم: شغال — دوس تقفله" : "السماع الدائم: مقفول — دوس تشغّله";
    }

    /** The line under the button when the microphone is open. */
    public static String openLine(boolean continuousOn, boolean pressed) {
        if (CONTINUOUS.equals(mode(continuousOn, pressed))) return "سامع — قول أمرك، وهو بيسيب لما تقفل السماع الدائم";
        if (ONCE.equals(mode(continuousOn, pressed))) return "سامع — اتكلم وسيب الزرار لما تخلص";
        return "مش سامع حاجة — دوس «اتكلم» واتكلم";
    }

    /**
     * Whether the engine may be opened right now, from the two facts the service actually holds: he turned always-on
     * on himself, and the service was started (a press) and has not been told to stop.
     *
     * <p>17 December: letting go of «اتكلم» called stopSelf but left the service's own «running» true, so a retry
     * after a finished turn could open the microphone again with nobody holding the button. The gate is read here,
     * in one place, so a path that opens the engine without a press is refused rather than trusted.
     */
    public static boolean mayOpen(boolean continuousOn, boolean serviceRunning) {
        return listening(continuousOn, serviceRunning);
    }

    /** What the line says when he lets go. */
    public static String closedLine() {
        return "قفلت المايك — مش سامع حاجة";
    }
}
