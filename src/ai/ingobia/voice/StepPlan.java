package ai.ingobia.voice;

import java.util.List;

/**
 * One step, as a proposal: which control, what to do to it, and why.
 *
 * <p>This is the part that receives a decision and refuses the ones that are not about the screen in front of
 * it. Two refusals matter, and both are the same idea - the plan may only be about what is actually there:
 *
 * <ol>
 *   <li><b>An element that is not on the page.</b> A mind that names a button it never saw is either
 *       remembering another page or inventing one, and both end with a press on something that is not what it
 *       thought. The name has to match a control in {@link PageView}'s list, by the same name the description
 *       used.</li>
 *   <li><b>An element that is dangerous.</b> {@link SafetyGate} is asked, and its answer is final. This class
 *       does not have an opinion about the gate and cannot override it: if a plan needs a way around it, the
 *       plan is wrong.</li>
 * </ol>
 *
 * <p>Nothing here presses anything. It is the last point where a wrong step is still just a sentence.
 */
public final class StepPlan {

    private StepPlan() { }

    /** What a step can do. Two actions, because the hand has two. */
    public static final String PRESS = "اضغط";
    public static final String TYPE = "اكتب";

    public static final class Plan {
        public final String element;
        public final String action;
        public final String why;
        /** The text, for a typing step. Empty for a press. */
        public final String text;
        Plan(String element, String action, String why, String text) {
            this.element = element == null ? "" : element;
            this.action = action == null ? "" : action;
            this.why = why == null ? "" : why;
            this.text = text == null ? "" : text;
        }
    }

    /** A step that was accepted, and the sentence it would say. */
    public static final class Out {
        public final Plan plan;
        public final String said;
        public final boolean ok;
        Out(Plan plan, String said, boolean ok) { this.plan = plan; this.said = said; this.ok = ok; }
    }

    /** A press on a named control. */
    public static Out press(String element, String why, List<SafetyGate.Node> nodes) {
        return check(new Plan(element, PRESS, why, ""), nodes, "");
    }

    /**
     * The same, knowing which app is in front.
     *
     * <p>The package is the gate's input, not the caller's claim: it is what lets the gate recognise a link in a
     * browser page as navigation. Without it every link on the web waits for his press, which is not browsing.
     */
    public static Out press(String element, String why, List<SafetyGate.Node> nodes, String pkg) {
        return check(new Plan(element, PRESS, why, ""), nodes, pkg);
    }

    /** Typing into a named field. */
    public static Out type(String element, String text, String why, List<SafetyGate.Node> nodes) {
        return check(new Plan(element, TYPE, why, text), nodes, "");
    }

    /** Typing into a named field, knowing which app is in front. */
    public static Out type(String element, String text, String why, List<SafetyGate.Node> nodes, String pkg) {
        return check(new Plan(element, TYPE, why, text), nodes, pkg);
    }

    static Out check(Plan p, List<SafetyGate.Node> nodes) {
        return check(p, nodes, "");
    }

    static Out check(Plan p, List<SafetyGate.Node> nodes, String pkg) {
        if (p.element.length() == 0) return no("الخطوة من غير عنصر — مش هعمل حاجة");
        if (p.why.length() == 0) return no("الخطوة من غير سبب — مش هعمل حاجة");
        if (TYPE.equals(p.action) && p.text.trim().length() == 0) return no("مفيش كلام أكتبه");
        if (!PRESS.equals(p.action) && !TYPE.equals(p.action)) return no("مش عارف أعمل إيه في «" + p.element + "»");

        SafetyGate.Node target = find(p.element, nodes);
        if (target == null) {
            // the mind named something that is not on the page. Saying so is the whole protection against a
            // confident press on a button that exists only in a memory of another screen.
            return no("مفيش حاجة اسمها «" + p.element + "» على الشاشة دي — مش هضغط على حاجة مش شايفها");
        }
        if (TYPE.equals(p.action) && !target.editable) {
            return no("«" + p.element + "» مش خانة كتابة");
        }
        if (PRESS.equals(p.action) && !target.clickable) {
            return no("«" + p.element + "» مش حاجة تتضغط");
        }
        int risk = SafetyGate.risk(target, pkg);
        if (risk == SafetyGate.R3) {
            return no("«" + p.element + "» " + PageView.riskWord(risk) + " — مش هعملها لوحدي");
        }
        if (PRESS.equals(p.action) && risk >= SafetyGate.R2) {
            // R2 is «this changes something and the gate does not know it is safe»: an ordinary button on a page
            // nobody has walked before. The gate is not widened for it - the loop stops and the press is his.
            return no("«" + p.element + "» مش معروف إنه آمن — محتاج ضغطتك انت");
        }
        return new Out(p, said(p), true);
    }

    /** The control the name refers to, by the same name the description used. */
    static SafetyGate.Node find(String element, List<SafetyGate.Node> nodes) {
        if (nodes == null || element == null) return null;
        String want = PageView.clean(element);
        for (int i = 0; i < nodes.size(); i++) {
            SafetyGate.Node n = nodes.get(i);
            if (n == null || !n.visible) continue;
            if (PageView.name(n).equals(want)) return n;
        }
        return null;
    }

    /** The step in his words, before anything happens. */
    static String said(Plan p) {
        if (TYPE.equals(p.action)) return "هكتب «" + p.text + "» في " + p.element;
        return "هضغط «" + p.element + "»";
    }

    private static Out no(String why) { return new Out(null, why, false); }
}
