package ai.ingobia.voice;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The static half of DEVICE-CHECKS: S1 to S9, on a captured screen, with no tap and no device.
 *
 * These are the cheap checks that catch the class of defect we spent the morning fixing, and they cost
 * nothing: a plan is held against the capture it was written for before any phone is touched. A plan that
 * fails one of them never becomes knowledge.
 *
 * S4, S5 and S8 are already enforced by RoutePlan.parse refusing the whole plan; the checks here call the same
 * code rather than re-implementing it, so there is one rule and not two.
 */
public final class StaticChecks {

    public static final String WRONG_APP = "WRONG_APP";
    public static final String TARGET_ABSENT = "TARGET_ABSENT";
    public static final String ROLE_ONLY = "ROLE_ONLY_EXPECTATION";
    public static final String LOOP = "LOOP";
    public static final String WHY_MISMATCH = "WHY_MISMATCH";
    public static final String BAD_PACKAGE = "BAD_PACKAGE";
    public static final String UNSOURCED = "UNSOURCED_CANDIDATE";
    public static final String OK = "";

    private StaticChecks() { }

    /** S1: the plan's package is the package of the screen it was written against. */
    public static String s1(String planPkg, String capturePkg) {
        if (planPkg == null || capturePkg == null) return WRONG_APP;
        return planPkg.trim().equals(capturePkg.trim()) ? OK : WRONG_APP;
    }

    /** S2: step one's target is on that screen, by id or by role in its cell. */
    public static String s2(RoutePlan plan, Skel screen) {
        if (plan == null || screen == null || plan.steps.isEmpty()) return TARGET_ABSENT;
        RoutePlan.Step first = plan.steps.get(0);
        if (first.tapId.length() > 0) return screen.hasId(first.tapId) ? OK : TARGET_ABSENT;
        List<Skel.Node> nodes = screen.nodes;
        for (int i = 0; i < nodes.size(); i++) {
            Skel.Node n = nodes.get(i);
            if (!first.tapRole.equals(n.role)) continue;
            if (first.tapCell.length() > 0 && !first.tapCell.equals(n.cell)) continue;
            return OK;
        }
        return TARGET_ABSENT;
    }

    /**
     * S3: every step carries an expectation that can tell before from after. A role alone is on almost every
     * screen, so a step that promises only a role cannot be checked and is refused.
     */
    public static String s3(RoutePlan plan) {
        if (plan == null) return ROLE_ONLY;
        for (int i = 0; i < plan.steps.size(); i++) {
            Expect e = plan.steps.get(i).expect;
            if (e == null) return ROLE_ONLY;
            boolean canTell = (e.ids != null && !e.ids.isEmpty()) || (e.absent != null && e.absent.length() > 0);
            if (!canTell) return ROLE_ONLY;
        }
        return OK;
    }

    /** S6: no two consecutive steps with the same target: that is a loop, not a walk. */
    public static String s6(RoutePlan plan) {
        if (plan == null) return OK;
        Set<String> seen = new HashSet<String>();
        String last = "";
        for (int i = 0; i < plan.steps.size(); i++) {
            String t = plan.steps.get(i).target();
            if (i > 0 && t.equals(last)) return LOOP;
            last = t;
            seen.add(t);
        }
        return OK;
    }

    /**
     * S7: the sentence he reads names the thing the target names. A confirmation that says one thing while the
     * executor presses another is a lie he approved.
     */
    public static String s7(RoutePlan.Step step, String label) {
        if (step == null) return WHY_MISMATCH;
        String why = NameSlot.norm(Normalize.of(step.why.toLowerCase(java.util.Locale.ROOT)));
        String want = NameSlot.norm(Normalize.of((label == null ? "" : label).toLowerCase(java.util.Locale.ROOT))).trim();
        if (want.length() == 0) return why.trim().length() > 0 ? OK : WHY_MISMATCH;
        return why.indexOf(want) >= 0 ? OK : WHY_MISMATCH;
    }

    /** S8: the package looks like a package. */
    public static String s8(String pkg) {
        if (pkg == null) return BAD_PACKAGE;
        String p = pkg.trim();
        if (p.length() < 3 || p.length() > 120) return BAD_PACKAGE;
        if (p.indexOf('.') < 0) return BAD_PACKAGE;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '.' || c == '_';
            if (!ok) return BAD_PACKAGE;
        }
        return OK;
    }

    /** S9: the corpus row is marked unverified and carries a source, or it does not run. */
    public static String s9(boolean unverified, String source) {
        if (!unverified) return UNSOURCED;
        return source != null && source.trim().length() > 0 ? OK : UNSOURCED;
    }

}
