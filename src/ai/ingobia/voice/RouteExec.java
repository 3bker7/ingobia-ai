package ai.ingobia.voice;

import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Walks a plan inside an app the app has never seen, and stops the moment a step does not land where it
 * said it would.
 *
 * The rule is structural, not a promise: after every tap the screen is read and compared with that step's
 * expectation before the next step is allowed to run, and the only way out of this class is an Out that
 * says whether every expectation was met. There is no method here that learns anything, so a failed run
 * cannot become a remembered route; the caller may learn only when Out.learnable is true.
 */
public final class RouteExec {

    /** What the app provides: the screen, the tap, and the wait for the screen to settle. */
    public interface Ui {
        AccessibilityNodeInfo root();
        int width();
        int height();
        /** Performs the tap the step describes. False when there is nothing to tap. */
        boolean tap(RoutePlan.Step step);
        /** Waits for the screen to change after the tap, then returns. */
        void settle();
    }

    private RouteExec() { }

    /** How long a screen is given to settle before it is read. */
    public static final long SETTLE_MS = 700L;

    public static RouteRun.Out run(RoutePlan plan, Ui ui) {
        if (plan == null || !plan.usable()) return new RouteRun.Out(false, 0, "الخطة ناقصة — مش هشغلها", false);
        if (ui == null) return new RouteRun.Out(false, 0, "مش قادر أوصل للشاشة", false);
        List<Skel> screens = new ArrayList<Skel>();
        // the plan is a line, and the runner walks it as a tree so the shape is the same shape a branch will use:
        // every step has to match the action the tree expects, and a step that does not match ends the route
        String[] targets = new String[plan.shown()];
        for (int i = 0; i < targets.length; i++) targets[i] = plan.steps.get(i).target();
        RouteTree.Walk walk = new RouteTree.Walk(RouteTree.chain(targets));
        Skel before = SkelBuild.of(ui.root(), ui.width(), ui.height());
        // the ask is the whole plan that runs: a step past its end is a prediction, and a prediction is a
        // question, never a tap
        for (int i = 0; i < plan.shown(); i++) {
            RoutePlan.Step s = plan.steps.get(i);
            boolean tapped;
            try {
                tapped = ui.tap(s);
            } catch (Throwable t) {
                tapped = false;
            }
            if (!tapped) {
                // the plan said what to tap and it was not on the screen: the same rule as a missed
                // expectation, because running the next step from here would be guessing where we are
                return new RouteRun.Out(false, i + 1,
                        "وقفت عند الخطوة " + Calc.toArabicDigits(String.valueOf(i + 1))
                                + ": «" + s.target() + "» مش موجودة على الشاشة — ومش هكمل ومش هتعلم الطريق ده",
                        false);
            }
            ui.settle();
            Skel after = SkelBuild.of(ui.root(), ui.width(), ui.height());
            // a tap that left the screen exactly as it was landed nowhere: the expectation may still
            // read as met because the thing it looked for was already there, and carrying on from a
            // screen that never moved is walking on a guess
            if (!RouteRun.landed(before, after)) {
                return new RouteRun.Out(false, i + 1,
                        "وقفت عند الخطوة " + Calc.toArabicDigits(String.valueOf(i + 1))
                                + ": الشاشة ماغيرتش بعد الضغطة — ومش هكمل ومش هتعلم الطريق ده",
                        false);
            }
            // the screen before the tap is passed as well: a step the phone planned itself promises that
            // the tap moved the phone, and that promise can only be checked against both screens
            Expect.Result r = s.expect.check(before, after);
            if (!r.ok) return new RouteRun.Out(false, i + 1, r.said(i + 1), false);
            int where = walk.choose(s.target());
            if (where == RouteTree.NO_MATCH) {
                // the tree did not have this action here: the phone is not where the route said it would be, and
                // stepping on from a screen that does not match is how a list drifts
                return new RouteRun.Out(false, i + 1,
                        "وقفت عند الخطوة " + Calc.toArabicDigits(String.valueOf(i + 1))
                                + ": «" + s.target() + "» مش في مكانها في الطريق اللي اتعلمته — ومش هكمل",
                        false);
            }
            screens.add(after);
            before = after;
        }
        return new RouteRun.Out(true, 0, "", true);
    }

    /** The same decision for one step, for a caller that drives the loop itself. */
    public static Expect.Result check(RoutePlan.Step step, AccessibilityNodeInfo root, int w, int h) {
        return RouteRun.afterTap(step, SkelBuild.of(root, w, h));
    }
}
