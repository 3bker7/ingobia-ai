package ai.ingobia.voice;

/**
 * Walks a documented template on the phone, step by step, and turns it into a route only if every step is seen
 * to work.
 *
 * This is not the executor. {@link RouteExec} runs a route the phone already trusts; this proves a template the
 * phone has never seen. Keeping them apart is the point: if a template were run by the executor, the executor's
 * first step would be a tap from a document, which is exactly the tap this class exists to prevent.
 *
 * The order is fixed and none of it is optional. For each step: the control named by the documentation has to be
 * on the screen in front, he has to press it, and the screen has to move. The first step that does not happen
 * ends the walk and the template is thrown away whole. Nothing after a stop runs, and nothing of a stopped
 * template is kept: a template the phone could not confirm is not a route with a hole in it, it is not a route.
 *
 * The press is the confirmation screen's press, the same one every action goes through. This class never presses
 * on its own: {@link Screen#press(String)} is only reached after he pressed, and a refusal there is a stop, not
 * a retry.
 */
public final class TemplateWalk {

    /** What the app provides: reading the screen in front, and the press he just made. */
    public interface Screen {
        /**
         * The evidence line for a control with this label on the screen in front - the view id or the role the
         * phone matched - or "" when no such control is there. Empty is a real answer and it stops the walk.
         */
        String find(String label);

        /** Presses the control he just confirmed. False when nothing was pressed, which stops the walk. */
        boolean press(String label);

        /** Whether the screen moved since the press. A press that moved nothing did not go anywhere. */
        boolean moved();
    }

    /** What a walk produced: whether the template is now a route, where it stopped, and what he is told. */
    public static final class Out {
        /** True only when every step was confirmed in this walk and the template is whole. */
        public final boolean whole;
        /** 1-based step the walk stopped at, 0 when nothing stopped it. */
        public final int stoppedAt;
        /** His sentence, "" when the whole template was confirmed. */
        public final String said;
        /** Nothing here is learned on a stop, so this is the same as whole and it is spelled out for the caller. */
        public final boolean learnable;

        Out(boolean whole, int stoppedAt, String said) {
            this.whole = whole;
            this.stoppedAt = stoppedAt;
            this.said = said;
            this.learnable = whole;
        }
    }

    private TemplateWalk() { }

    /** Walks the template from its first unconfirmed step. A template already whole is not walked again. */
    public static Out walk(Template t, Screen s) {
        if (t == null) return new Out(false, 0, "القالب ناقص — مش همشي فيه");
        if (s == null) return new Out(false, 0, "مش قادر أوصل للشاشة — مش همشي في القالب");
        if (t.discarded()) return new Out(false, 0, t.said());
        if (t.whole()) return new Out(true, 0, "");

        for (int i = 0; i < t.size(); i++) {
            Template.Step step = t.step(i);
            if (step == null || step.state() == Template.CONFIRMED) continue;
            String at = "الخطوة " + Calc.toArabicDigits(String.valueOf(i + 1));
            String evidence = s.find(step.label());
            if (evidence == null || evidence.trim().length() == 0) {
                t.failed(i, "«" + step.label() + "» مش على الشاشة");
                return new Out(false, i + 1,
                        "وقفت عند " + at + ": «" + step.label() + "» مش على الشاشة — "
                                + "القالب ده مش هعتمد عليه");
            }
            boolean pressed;
            try {
                pressed = s.press(step.label());
            } catch (Throwable x) {
                pressed = false;
            }
            if (!pressed) {
                t.failed(i, "ماضغطتش على «" + step.label() + "»");
                return new Out(false, i + 1,
                        "وقفت عند " + at + ": ماضغطتش على «" + step.label() + "» — "
                                + "القالب ده مش هعتمد عليه");
            }
            if (!s.moved()) {
                t.failed(i, "الشاشة ماغيرتش بعد الضغط على «" + step.label() + "»");
                return new Out(false, i + 1,
                        "وقفت عند " + at + ": الشاشة ماغيرتش بعد الضغط على «" + step.label() + "» — "
                                + "القالب ده مش هعتمد عليه");
            }
            // the step is confirmed only with what the phone saw, and only after the screen moved
            if (!t.confirmed(i, evidence)) {
                t.failed(i, "مش قادر أثبت «" + step.label() + "»");
                return new Out(false, i + 1,
                        "وقفت عند " + at + ": مش قادر أثبت «" + step.label() + "» — "
                                + "القالب ده مش هعتمد عليه");
            }
        }
        if (!t.whole()) return new Out(false, t.nextToWalk() + 1, t.said());
        return new Out(true, 0, "");
    }
}
