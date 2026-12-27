package ai.ingobia.voice;

/**
 * The microphone screen: why the app needs it, what happens if he says no, and the one way back.
 *
 * <p>main, 26 December: «إذن المايك: شاشة واحدة تشرح ليه محتاجينه وإيه اللي بيحصل لو رفض، وزر يفتح الإعدادات». The
 * permission is asked once and, on most phones, can be refused for good - after that the dialog never appears again,
 * so a button that only asks again is a button that does nothing. The sentence says that plainly instead of leaving
 * him pressing a dead button.
 *
 * <p>Pure: the three sentences and the rule that picks them are what a test can hold without a phone.
 */
public final class MicSay {

    /** Why: one line, his words, no jargon. */
    public static final String WHY = "عشان أسمعك وأفهم طلبك — المايك هو الطريقة الوحيدة اللي أكلمك بيها";

    /** What happens if he refuses: it says the cost and the way back in the same breath. */
    public static final String REFUSED = "من غير المايك مش هسمعك — تقدر تشغله من الإعدادات في أي وقت";

    /** The one button that works after a refusal that the system will not ask about again. */
    public static final String BUTTON = "افتح الإعدادات";

    /** Granted: it says what is true, not "done". */
    public static final String ON = "المايك شغال — بسمعك";

    private MicSay() { }

    /** The line under the microphone on the first-run card. */
    public static String line(boolean granted) {
        return granted ? ON : REFUSED;
    }

    /**
     * Whether pressing the button can only lead to the app's settings page.
     *
     * <p>True when the permission is refused and the system will no longer show the dialog: asking again would do
     * nothing at all, and a button that does nothing is worse than no button.
     */
    public static boolean settingsOnly(boolean granted, boolean systemWillAsk) {
        return !granted && !systemWillAsk;
    }

    /** What he reads when the settings page is the only way back. */
    public static String settingsLine() {
        return REFUSED + " — " + BUTTON;
    }
}
