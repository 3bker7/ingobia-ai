package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What a step expects to see after its tap: a view id that must be there, a role that must be there, an
 * id that must be gone. Nothing about the content of the screen, so an expectation can be written by a
 * model and checked by the phone without either of them reading his words.
 *
 * A miss stops the run. That is the whole point of the class: a plan whose step did not land where it
 * said it would is a plan that must not continue, and must not be learned.
 */
public final class Expect {

    public final List<String> ids;
    public final List<String> roles;
    public final String absent;

    public Expect(List<String> ids, List<String> roles, String absent) {
        this.ids = ids == null ? new ArrayList<String>() : ids;
        this.roles = roles == null ? new ArrayList<String>() : roles;
        this.absent = absent == null ? "" : absent;
    }

    public static Expect of(String id, String role, String absent) {
        List<String> ids = new ArrayList<String>();
        List<String> roles = new ArrayList<String>();
        if (id != null && id.length() > 0) ids.add(id);
        if (role != null && role.length() > 0) roles.add(role);
        return new Expect(ids, roles, absent);
    }

    /** True when there is at least one thing to check: an empty expectation would always pass. */
    public boolean usable() {
        return !ids.isEmpty() || !roles.isEmpty() || absent.length() > 0;
    }

    /** One line, for the plan text and for the log. */
    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) { if (sb.length() > 0) sb.append(','); sb.append("id=").append(ids.get(i)); }
        for (int i = 0; i < roles.size(); i++) { if (sb.length() > 0) sb.append(','); sb.append("role=").append(roles.get(i)); }
        if (absent.length() > 0) { if (sb.length() > 0) sb.append(','); sb.append("gone=").append(absent); }
        return sb.toString();
    }

    /** The result of a check: whether it landed, and what was missing when it did not. */
    public static final class Result {
        public final boolean ok;
        public final String missing;   // "" when ok, otherwise the id or role that was not there
        public final boolean blind;    // the screen could not be read at all
        Result(boolean ok, String missing, boolean blind) {
            this.ok = ok; this.missing = missing; this.blind = blind;
        }
        /** What he is told. Never a claim that something happened: what was looked for and what was not there. */
        public String said(int step) {
            String at = "الخطوة " + Calc.toArabicDigits(String.valueOf(step));
            if (blind) return "وقفت عند " + at + ": مش قادر أقرا الشاشة بعد الضغطة، ومش هكمل ومش هتعلم الطريق ده";
            if (ok) return "";
            return "وقفت عند " + at + ": «" + missing + "» مش موجودة على الشاشة اللي بعد الضغطة — "
                    + "ومش هكمل ومش هتعلم الطريق ده";
        }
    }

    /**
     * Checks the screen after the tap. A screen that could not be read is a miss, not a pass: the app does
     * not get to assume it landed somewhere because it could not look.
     */
    public Result check(Skel after) {
        if (after == null || after.empty()) return new Result(false, "", true);
        for (int i = 0; i < ids.size(); i++) {
            if (!after.hasId(ids.get(i))) return new Result(false, ids.get(i), false);
        }
        for (int i = 0; i < roles.size(); i++) {
            if (!after.hasRole(roles.get(i))) return new Result(false, roles.get(i), false);
        }
        if (absent.length() > 0 && after.hasId(absent)) return new Result(false, absent, false);
        return new Result(true, "", false);
    }
}
