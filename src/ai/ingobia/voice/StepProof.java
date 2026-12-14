package ai.ingobia.voice;

/**
 * Did the step actually happen?
 *
 * <p>This is the part of an agent that decides whether it is allowed to believe itself. An agent that acts
 * without checking builds on a wrong state, and every step after that is wrong in a way that looks confident.
 *
 * <p>The rule is deliberately strict: the screen fingerprint changing is <b>not</b> proof. A banner appeared, a
 * clock ticked, an animation ran - the fingerprint moves and nothing the step asked for happened. Proof comes
 * from the element the step touched: the control is gone, or its text is different, or the field now holds the
 * text that was typed. A changed screen with the control still sitting there exactly as it was is
 * {@link #UNSURE}, and unsure is not a yes.
 *
 * <p>Unsure is a real answer and it is said out loud. The three outcomes exist because the honest middle -
 * "something moved and I cannot tell whether it was me" - is the state that gets rounded up to success when only
 * two outcomes exist.
 */
public final class StepProof {

    private StepProof() { }

    /** The screen as it was, and the one control the step meant to change. */
    public static final class Shot {
        /** The screen's fingerprint: app, window, shape. Cheap, and never proof on its own. */
        public final String fingerprint;
        /** Whether the control the step touched is still on the screen. */
        public final boolean targetThere;
        /** The control's own text now, or "" when it has none. */
        public final String targetText;
        /** The text in the field after the step, when the step typed; null when it did not type. */
        public final String fieldText;

        public Shot(String fingerprint, boolean targetThere, String targetText, String fieldText) {
            this.fingerprint = fingerprint == null ? "" : fingerprint;
            this.targetThere = targetThere;
            this.targetText = targetText == null ? "" : targetText;
            this.fieldText = fieldText;
        }
    }

    /** The step happened, as far as the screen can say. */
    public static final int PROVED = 1;
    /** Nothing on the screen moved at all: the press or the typing did not land. */
    public static final int NOTHING = 0;
    /** Something moved and it was not the thing the step was about. Not a yes, and not a no. */
    public static final int UNSURE = -1;

    /**
     * What the screen says about one step.
     *
     * @param before  the screen before the step
     * @param after   the screen after it
     * @param typed   the text the step typed, or null when it typed nothing
     */
    public static int judge(Shot before, Shot after, String typed) {
        if (before == null || after == null) return UNSURE;
        boolean screenMoved = !before.fingerprint.equals(after.fingerprint);
        boolean targetMoved = before.targetThere != after.targetThere
                || !before.targetText.equals(after.targetText);

        // a step that typed is proved by the field holding the text, and by nothing else: a screen that redrew
        // while the field stayed empty is exactly the case that would be rounded up to "it typed it"
        if (typed != null && typed.length() > 0) {
            if (after.fieldText != null && after.fieldText.trim().equals(typed.trim())) return PROVED;
            if (!screenMoved && !targetMoved) return NOTHING;
            return UNSURE;
        }

        if (targetMoved) return PROVED;
        if (!screenMoved) return NOTHING;
        // the screen changed and the control he pressed is still there, unchanged: that is a banner or a clock,
        // not the press landing. Saying PROVED here is how an agent learns to believe itself.
        return UNSURE;
    }

    /** What to say when the proof is not a yes, in his words. */
    public static String said(int verdict) {
        if (verdict == PROVED) return "تمام";
        if (verdict == NOTHING) return "الضغطة ماعملتش حاجة — مش هكمّل";
        return "الشاشة اتغيرت بس مش عارف إذا كان ده مني — هقف وأسألك";
    }

    /** True only for a step that may be followed by another step. */
    public static boolean mayContinue(int verdict) {
        return verdict == PROVED;
    }
}
