package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What counts as proof that a step went through, and what counts as proof that the whole routine worked.
 *
 * <p>Ahmed and the review of 16 December: without a postcondition per step and a success predicate, «ten out of ten»
 * is not a number at all - the routine could be pressing the wrong thing and reporting success. So a step succeeds only
 * when its postcondition holds, and the routine succeeds only when the success marker it learned is visible. A run that
 * finished every step but showed no proof is <em>completed, not successful</em>, and it says so.
 *
 * <p>A Toast is refused as a marker at recording time: it is not in the view tree, it is not on every phone, and a
 * routine that waits for one reports failure for a job it did. The marker has to be something the screen shows.
 */
public final class Proof {

    /** The four outcomes a run can end in, and the word he hears for each. */
    public static final String SUCCESS = "success";
    public static final String NO_EVIDENCE = "completed_no_evidence";
    public static final String FAILED_AT = "failed_at_step_";
    public static final String STOPPED_AT = "stopped_at_step_";

    /** One condition on the screen: a kind, and what it is about. */
    public static final class Cond {
        public final String kind;    // نص، شاشة، عنصر، مختار، مفعّل، مفيش
        public final String value;   // the text, the screen name, the id, true/false
        public Cond(String kind, String value) { this.kind = kind; this.value = value; }
        public String toString() { return kind + ":" + value; }
    }

    /** What the screen actually shows at the moment of judging. */
    public static final class Seen {
        public final List<String> texts;
        public final List<String> ids;
        public final String screen;
        public final Boolean checked;    // null when the element has no such state
        public final Boolean enabled;
        public Seen(List<String> texts, List<String> ids, String screen, Boolean checked, Boolean enabled) {
            this.texts = texts == null ? new ArrayList<String>() : texts;
            this.ids = ids == null ? new ArrayList<String>() : ids;
            this.screen = screen == null ? "" : screen;
            this.checked = checked;
            this.enabled = enabled;
        }
    }

    private Proof() { }

    /** Whether every condition holds. An empty list is not proof of anything: it says no. */
    public static boolean holds(List<Cond> want, Seen seen) {
        if (want == null || want.isEmpty() || seen == null) return false;
        for (int i = 0; i < want.size(); i++) {
            if (!one(want.get(i), seen)) return false;
        }
        return true;
    }

    static boolean one(Cond c, Seen seen) {
        if (c == null) return false;
        String v = c.value == null ? "" : c.value.trim();
        if ("نص".equals(c.kind)) return has(seen.texts, v);
        if ("مفيش".equals(c.kind)) return !has(seen.texts, v);
        if ("شاشة".equals(c.kind)) return seen.screen.length() > 0 && seen.screen.equals(v);
        if ("عنصر".equals(c.kind)) return has(seen.ids, v);
        if ("مختار".equals(c.kind)) return seen.checked != null && seen.checked.booleanValue() == truth(v);
        if ("مفعّل".equals(c.kind)) return seen.enabled != null && seen.enabled.booleanValue() == truth(v);
        return false;
    }

    /** The words are compared as words, letter for letter after the same tidying the screen gets. */
    static boolean has(List<String> hay, String needle) {
        if (needle.length() == 0) return false;
        for (int i = 0; i < hay.size(); i++) {
            String h = hay.get(i);
            if (h != null && h.trim().equals(needle)) return true;
        }
        return false;
    }

    static boolean truth(String v) {
        return "true".equals(v) || "١".equals(v) || "1".equals(v) || "أيوه".equals(v) || "ايوه".equals(v);
    }

    /** The word the report uses for a step's outcome, in his language. */
    public static String word(String outcome) {
        if (outcome == null) return "مش عارف";
        if (SUCCESS.equals(outcome)) return "نجحت";
        if (NO_EVIDENCE.equals(outcome)) return "خلصت من غير دليل إنها نجحت";
        if (outcome.startsWith(FAILED_AT)) return "فشلت في خطوة " + Coverage.digits(number(outcome));
        if (outcome.startsWith(STOPPED_AT)) return "وقفت في خطوة " + Coverage.digits(number(outcome));
        return "مش عارف";
    }

    static int number(String outcome) {
        int i = outcome.lastIndexOf('_');
        if (i < 0 || i + 1 >= outcome.length()) return 0;
        try { return Integer.parseInt(outcome.substring(i + 1)); } catch (Exception e) { return 0; }
    }

    /** Whether a marker can be used at all: a Toast cannot, because it is not on the screen and not on every phone. */
    public static String markerProblem(String marker) {
        String m = marker == null ? "" : marker.trim();
        if (m.length() == 0) return "الورقة مفيهاش علامة نجاح — مش هعرف أعرف إنها نجحت";
        String n = Cover.norm(m);
        if (n.startsWith("toast") || n.indexOf("toast:") >= 0 || n.indexOf("توس") >= 0) {
            return "علامة النجاح نوعها Toast — مش مضمونة على كل الأجهزة، ومش موجودة في الشاشة. عايز علامة ظاهرة";
        }
        if (n.startsWith("نص:") && n.substring(3).trim().length() == 0) return "علامة النجاح فاضية";
        if (!n.startsWith("نص:") && !n.startsWith("شاشه:") && !n.startsWith("شاشة:") && !n.startsWith("عنصر:")) {
            return "علامة النجاح لازم تكون نص أو شاشة أو عنصر";
        }
        return "";
    }
}
