package ai.ingobia.voice;

/**
 * The checks a proposed plan passes before it is allowed to become anything: the package has to be the app
 * in front, and the first thing it wants to tap has to be on the screen he is looking at right now. The rest
 * of the steps are checked one at a time, by the phone, after each tap.
 */
public final class RouteGate {

    /** What the gate decided, and the sentence he gets when it refused. */
    public static final class Verdict {
        public final boolean ok;
        public final String why;      // "" when ok; a short code for the log otherwise
        public final String said;     // his words
        Verdict(boolean ok, String why, String said) { this.ok = ok; this.why = why; this.said = said; }
    }

    private RouteGate() { }

    public static Verdict check(RoutePlan plan, String pkgInFront, Skel now) {
        if (plan == null || !plan.usable()) {
            return new Verdict(false, "PLAN_INVALID", "الخطة اللي رجعت مش مفهومة — مش هنفذ حاجة");
        }
        String want = pkgInFront == null ? "" : pkgInFront.trim();
        if (want.length() > 0 && !want.equalsIgnoreCase(plan.pkg)) {
            return new Verdict(false, "WRONG_APP", "الخطة بتتكلم عن برنامج تاني — مش هنفذ حاجة");
        }
        if (now == null || now.empty()) {
            return new Verdict(false, "NO_SCREEN", "مش قادر أقرا الشاشة — مش هنفذ حاجة");
        }
        RoutePlan.Step first = plan.steps.get(0);
        if (!present(first, now)) {
            return new Verdict(false, "TARGET_ABSENT",
                    "الخطة عايزة تدوس على «" + first.target() + "» وهي مش على الشاشة — مش هنفذ حاجة");
        }
        // a field is a thing you type into, never the first thing a route presses: that is the typing
        // boundary, and it is checked before the first tap rather than trusted to the executor
        if ("field".equals(first.tapRole)) {
            return new Verdict(false, "TARGET_IS_FIELD",
                    "الخطة عايزة تدوس على خانة كتابة الأول — مش هنفذ حاجة");
        }
        for (int i = 0; i < now.nodes.size(); i++) {
            Skel.Node n = now.nodes.get(i);
            if (n.id.equals(first.tapId) && "field".equals(n.role)) {
                return new Verdict(false, "TARGET_IS_FIELD",
                        "الخطة عايزة تدوس على خانة كتابة الأول — مش هنفذ حاجة");
            }
        }
        // two steps in a row on the same target is a loop wearing a plan's clothes
        for (int i = 1; i < plan.steps.size(); i++) {
            if (plan.steps.get(i).target().equals(plan.steps.get(i - 1).target())) {
                return new Verdict(false, "LOOP", "الخطة بتعيد نفس الضغطة ورا بعض — مش هنفذها");
            }
        }
        return new Verdict(true, "", "");
    }

    /** True when the step's tap is on this screen: by id, or by role sitting in that cell. */
    public static boolean present(RoutePlan.Step s, Skel now) {
        if (s == null || now == null) return false;
        if (s.tapId.length() > 0) return now.hasId(s.tapId);
        if (s.tapRole.length() == 0) return false;
        for (int i = 0; i < now.nodes.size(); i++) {
            Skel.Node n = now.nodes.get(i);
            if (n.role.equals(s.tapRole) && n.cell.equals(s.tapCell)) return true;
        }
        return false;
    }
}
