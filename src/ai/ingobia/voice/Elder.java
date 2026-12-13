package ai.ingobia.voice;

/**
 * The elder screen: one big button, one line of text, three screens, no menus.
 *
 * It is written as a state machine with the words and the sizes in one place, because the properties that make it
 * usable are the things a test can hold: exactly one primary control on every screen, a touch target he cannot
 * miss, text big enough to read without glasses on a small phone, and never more than the three steps of saying
 * something, confirming it, and hearing what happened.
 *
 * Nothing here acts. It says what the screen shows and what is said aloud; the activity draws it and the same
 * service that runs a spoken sentence runs the one he confirmed, so there is one path for a command and not two.
 */
public final class Elder {

    public static final int HOME = 0;
    public static final int CONFIRM = 1;
    public static final int RESULT = 2;

    /** The smallest text that may appear on this screen, in scaled pixels. */
    public static final int MIN_TEXT_SP = 22;

    /** The smallest a button may be, in density-independent pixels. It has to be bigger than a fingertip. */
    public static final int MIN_BUTTON_DP = 64;

    /** How many screens a single request may take: say it, confirm it, hear the result. */
    public static final int MAX_STEPS = 3;

    /** What one screen shows. A screen with no primary control is not a screen. */
    public static class Screen {
        public final int state;
        public final String title;
        public final String line;
        public final String primary;
        public final String secondary;
        public final String spoken;
        public final int textSp;
        public final int buttonDp;

        public Screen(int state, String title, String line, String primary, String secondary, String spoken,
               int textSp, int buttonDp) {
            this.state = state;
            this.title = title == null ? "" : title;
            this.line = line == null ? "" : line;
            this.primary = primary == null ? "" : primary;
            this.secondary = secondary == null ? "" : secondary;
            this.spoken = spoken == null ? "" : spoken;
            this.textSp = textSp;
            this.buttonDp = buttonDp;
        }

        public int buttons() { return (primary.length() > 0 ? 1 : 0) + (secondary.length() > 0 ? 1 : 0); }
    }

    private int state = HOME;
    private String heard = "";
    private String result = "";
    private boolean good;

    public int state() { return state; }

    /** What he said, as the confirmation repeats it back to him. */
    public String heard() { return heard; }

    /** He pressed the button and is speaking; the screen says it is listening and nothing else moves. */
    public Screen listening() {
        return new Screen(HOME, "إنجوبيا", "سامعك… اتكلم عادي", "", "", "", 26, MIN_BUTTON_DP);
    }

    /**
     * A sentence arrived. It is shown back word for word before anything runs, because a wrong word heard is the
     * mistake that sends the wrong message, and he is the only one who can catch it.
     */
    public Screen confirm(String sentence) {
        heard = sentence == null ? "" : sentence.trim();
        if (heard.length() == 0) {
            return new Screen(HOME, "إنجوبيا", "ماسمعتش حاجة — اضغط الزرار واتكلم تاني", "اتكلم", "", "ماسمعتش حاجة", 26, MIN_BUTTON_DP);
        }
        state = CONFIRM;
        return new Screen(CONFIRM, "فهمت كده", heard, "أيوه", "لأ", heard, 26, MIN_BUTTON_DP);
    }

    /** He said no: nothing runs, and he is back where he started with one sentence. */
    public Screen cancelled() {
        state = HOME;
        heard = "";
        return new Screen(HOME, "إنجوبيا", "ماعملتش حاجة — اضغط الزرار واتكلم تاني", "اتكلم", "", "ماعملتش حاجة", 26, MIN_BUTTON_DP);
    }

    /** What happened, in his words, and one button to go back. */
    public Screen done(String what, boolean ok) {
        state = RESULT;
        good = ok;
        result = what == null ? "" : what.trim();
        if (result.length() == 0) result = ok ? "خلصت" : "ماعرفتش أعملها";
        return new Screen(RESULT, ok ? "خلصت" : "ماحصلش", result, "تمام", "", result, 26, MIN_BUTTON_DP);
    }

    /** The result screen's one button: back to the beginning, with nothing left half done. */
    public Screen home() {
        state = HOME;
        heard = "";
        result = "";
        good = false;
        return new Screen(HOME, "إنجوبيا", "اضغط الزرار واتكلم", "اتكلم", "", "", 26, MIN_BUTTON_DP);
    }

    public boolean lastGood() { return good; }

    /** Whether this screen keeps the promises the design makes. Used by the test, and by the screen before it draws. */
    public static boolean usable(Screen s) {
        if (s == null) return false;
        if (s.primary.length() == 0) return false;
        if (s.buttons() > 2) return false;
        if (s.textSp < MIN_TEXT_SP) return false;
        if (s.buttonDp < MIN_BUTTON_DP) return false;
        if (s.title.length() == 0 || s.line.length() == 0) return false;
        return true;
    }
}
