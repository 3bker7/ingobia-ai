package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A route through an app the app has never seen, as a model proposes it: for each step, what to tap, what
 * the screen must look like afterwards, and one sentence for him saying why.
 *
 * Three rules are built into the shape of this class rather than left to whoever calls it:
 *   - a step cannot exist without an expectation, so there is no way to run a step nobody can check;
 *   - a malformed plan does not exist at all: parse() returns null rather than a plan with a hole in it;
 *   - a plan is a proposal. It carries no method that writes anything, so a model's answer can never
 *     write a route state. Learning happens somewhere else, and only after a run whose every expectation
 *     was met.
 */
public final class RoutePlan {

    public static final int MAX_STEPS = 8;

    public static final class Step {
        public final String tapId;     // the view id tail to tap
        public final String tapRole;   // or the role to tap, when the app has no usable id
        public final String tapCell;   // and where it sits, "3,4"
        public final Expect expect;
        public final String why;       // his sentence: why this step exists
        Step(String tapId, String tapRole, String tapCell, Expect expect, String why) {
            this.tapId = tapId == null ? "" : tapId;
            this.tapRole = tapRole == null ? "" : tapRole;
            this.tapCell = tapCell == null ? "" : tapCell;
            this.expect = expect;
            this.why = why == null ? "" : why;
        }
        /** What to tap, in one line for the confirmation screen and the log. */
        public String target() {
            if (tapId.length() > 0) return tapId;
            return tapRole + "@" + tapCell;
        }
    }

    public final String pkg;
    public final List<Step> steps = new ArrayList<Step>();

    private RoutePlan(String pkg) { this.pkg = pkg; }

    /** True when this is a real plan: a package, at least one step, and every step checkable. */
    public boolean usable() {
        return pkg.length() > 0 && !steps.isEmpty() && steps.size() <= MAX_STEPS;
    }

    /**
     * The plan a model sent, or null. Null is the answer for anything that could carry a hole: a step with
     * no expectation, a tap with neither an id nor a role and a cell, a sentence that is empty, a package
     * that is not one, or a field that asks the app to remember the route.
     */
    public static RoutePlan parse(String json) {
        Object o = Json.parse(json);
        if (o == null) return null;
        Map<String, Object> root = Json.obj(o);
        // a model's answer never writes a route state: a plan that asks to be remembered is refused
        String[] forbidden = {"learn", "remember", "save_route", "state", "trust", "auto_run"};
        for (int i = 0; i < forbidden.length; i++) {
            if (root.containsKey(forbidden[i])) return null;
        }
        String pkg = Json.str(o, "pkg", "").trim();
        if (!isPackage(pkg)) return null;
        RoutePlan p = new RoutePlan(pkg);
        List<Object> arr = Json.arr(root.get("steps"));
        if (arr.isEmpty() || arr.size() > MAX_STEPS) return null;
        for (int i = 0; i < arr.size(); i++) {
            Object raw = arr.get(i);
            if (raw == null) return null;
            String id = Json.str(raw, "tap_id", "").trim();
            String role = Json.str(raw, "tap_role", "").trim();
            String cell = Json.str(raw, "tap_cell", "").trim();
            String why = Json.str(raw, "why", "").trim();
            String mustId = Json.str(raw, "expect_id", "").trim();
            String mustRole = Json.str(raw, "expect_role", "").trim();
            String gone = Json.str(raw, "expect_gone", "").trim();
            if (id.length() == 0 && (role.length() == 0 || !isCell(cell))) return null;
            Expect e = Expect.of(mustId, mustRole, gone);
            if (!e.usable()) return null;                    // a step nobody can check is not a step
            if (why.length() == 0 || why.length() > 120) return null;
            p.steps.add(new Step(id, role, cell, e, why));
        }
        return p.usable() ? p : null;
    }

    /** The same plan as text, so it can be shown, stored for one confirmation, or read in the log. */
    public String encode() {
        StringBuilder sb = new StringBuilder("pkg=").append(pkg);
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            sb.append('\n').append(i + 1).append('\t').append(s.tapId).append('\t').append(s.tapRole)
              .append('\t').append(s.tapCell).append('\t').append(s.expect.encode()).append('\t').append(s.why);
        }
        return sb.toString();
    }

    /** The lines he reads before anything runs: what will be tapped, and what must appear after it. */
    public String describe() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            if (i > 0) sb.append('\n');
            sb.append(Calc.toArabicDigits(String.valueOf(i + 1))).append(") ").append(s.why);
        }
        return sb.toString();
    }

    static boolean isPackage(String p) {
        if (p == null || p.length() < 3 || p.length() > 120) return false;
        if (p.indexOf('.') < 0) return false;
        for (int i = 0; i < p.length(); i++) {
            char ch = p.charAt(i);
            boolean ok = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')
                    || ch == '.' || ch == '_';
            if (!ok) return false;
        }
        return true;
    }

    static boolean isCell(String cell) {
        if (cell == null) return false;
        String[] p = cell.split(",");
        if (p.length != 2) return false;
        try {
            int x = Integer.parseInt(p[0].trim());
            int y = Integer.parseInt(p[1].trim());
            return x >= 0 && x < Skel.COLS && y >= 0 && y < Skel.ROWS;
        } catch (Throwable t) {
            return false;
        }
    }
}
