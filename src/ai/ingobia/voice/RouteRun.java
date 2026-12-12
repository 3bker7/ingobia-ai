package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The pure part of the expectation check: a step is allowed to run only if the screen it promised is the
 * screen that arrived. The executor lives in the app, but the decision does not need a phone to be tested.
 */
public final class RouteRun {

    /** What a run produced, step by step, so the report and the log can say where it stopped. */
    public static final class Out {
        public final boolean ok;
        public final int stoppedAt;      // 1-based, 0 when nothing stopped it
        public final String said;        // his sentence, "" when everything landed
        public final boolean learnable;  // false whenever a step did not land
        Out(boolean ok, int stoppedAt, String said, boolean learnable) {
            this.ok = ok; this.stoppedAt = stoppedAt; this.said = said; this.learnable = learnable;
        }
    }

    private RouteRun() { }

    /**
     * Walks the plan against the screens it actually got, in order. The first step whose expectation was
     * not met stops everything: the steps after it do not run, and the route is not learned.
     *
     * @param afterScreens one screen per step, in the same order, as the app read them after each tap;
     *                     a step with no screen at all is a miss, because the app cannot claim it landed
     */
    public static Out walk(RoutePlan plan, List<Skel> afterScreens) {
        return walk(plan, null, afterScreens);
    }

    /**
     * The same walk with the screen it started on. A step the phone planned itself promises that the tap moved
     * the phone, and that promise is checked against the screen before the tap as well as after it.
     */
    public static Out walk(RoutePlan plan, Skel start, List<Skel> afterScreens) {
        if (plan == null || !plan.usable()) return new Out(false, 0, "الخطة ناقصة — مش هشغلها", false);
        List<Skel> screens = afterScreens == null ? new ArrayList<Skel>() : afterScreens;
        for (int i = 0; i < plan.steps.size(); i++) {
            Skel after = i < screens.size() ? screens.get(i) : null;
            Skel before = i == 0 ? start : (i - 1 < screens.size() ? screens.get(i - 1) : null);
            Expect.Result r = plan.steps.get(i).expect.check(before, after);
            if (!r.ok) return new Out(false, i + 1, r.said(i + 1), false);
        }
        return new Out(true, 0, "", true);
    }

    /**
     * Whether the screen actually changed after the tap. A tap that left everything exactly as it was did
     * not land anywhere, and a plan that carries on from there is walking on its own guess. When there is
     * nothing to compare against, the expectation check alone decides.
     */
    public static boolean landed(Skel before, Skel after) {
        if (after == null || after.empty()) return false;
        if (before == null || before.empty()) return true;
        return !before.digest().equals(after.digest());
    }

    /** The same, for one step, which is how the app uses it live: tap, read, check, then continue or stop. */
    public static Expect.Result afterTap(RoutePlan.Step step, Skel after) {
        if (step == null) return Expect.of("", "", "").check(null);   // nothing to check is a miss
        return step.expect.check(after);
    }
}
