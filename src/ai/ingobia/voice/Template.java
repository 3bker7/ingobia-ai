package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * A documented flow: what a company's own help page, or a tutorial video, says the way goes.
 *
 * A template is not a route and it cannot act. A sentence in a help page is not evidence that on this phone,
 * with this version of the app, in this language, there is a control with that name in that place. So a
 * template only proposes the steps and the names, and the phone has to walk it and see every one of them
 * before any of it is worth anything.
 *
 * Three rules are built into the shape of this class rather than left to whoever calls it:
 *
 *   - a step is confirmed only with evidence: {@link #confirmed(int, String)} refuses an empty evidence line,
 *     so "it looked fine" is not a confirmation;
 *   - steps are confirmed in order, one after another, because a walk is a walk: confirming the third step of a
 *     template whose second step was never seen would be a claim about a screen nobody looked at;
 *   - one step the phone cannot confirm throws the template away whole. {@link #failed(int, String)} ends it,
 *     and nothing afterwards brings it back, so no part of it can be stored as if the rest were fine.
 *
 * The only way to act is {@link #plan()}, and it returns null until every step is confirmed. There is no method
 * here that taps, and no method that turns this object into text: a confirmation comes from a screen the phone
 * read, never from a stored file, so a template cannot be loaded back in a confirmed state.
 *
 * What it becomes is a route in the state the app already has for a route nobody has finished trusting:
 * {@link RouteState#PROPOSED} before the walk, {@link RouteState#OBSERVED} after a whole walk, and
 * {@link RouteState#mayAct(int, boolean)} still demands his press every time.
 */
public final class Template {

    /** Where the steps came from. A source that is not one of these is not a source we accept. */
    public static final int HELP_CENTER = 0, TUTORIAL_VIDEO = 1, WRITTEN_NOTE = 2;

    /** One step's confirmation state. */
    public static final int UNWALKED = 0, CONFIRMED = 1, FAILED = 2;

    /** The same ceiling the plan format has: a template that does not fit a plan is not a template. */
    public static final int MAX_STEPS = RoutePlan.MAX_STEPS;

    /** One documented step: the name the documentation used, and what the phone saw when it confirmed it. */
    public static final class Step {
        private final String label;
        private final String why;
        private int state = UNWALKED;
        private String evidence = "";
        private String missed = "";

        private Step(String label, String why) {
            this.label = label;
            this.why = why;
        }

        /** The control as the documentation named it. This is what the phone has to find on a real screen. */
        public String label() { return label; }

        /** Why this step exists, in his words, taken from the documentation. */
        public String why() { return why; }

        public int state() { return state; }

        /** What the phone saw when it confirmed this step: the id or the role it matched. Empty until then. */
        public String evidence() { return evidence; }

        /** What was not on the screen, when this step failed. Empty unless it failed. */
        public String missed() { return missed; }
    }

    /** The page, the video or the note this came from. Never empty: a step with no source is a guess. */
    public final String source;
    /** One of HELP_CENTER, TUTORIAL_VIDEO, WRITTEN_NOTE. */
    public final int kind;
    /** The app the documentation is about, as the phone names it. */
    public final String pkg;
    /** His sentence: what he would say for this flow. */
    public final String goal;

    private final List<Step> steps = new ArrayList<Step>();
    private boolean discarded;
    private String whyDiscarded = "";

    private Template(String source, int kind, String pkg, String goal) {
        this.source = source;
        this.kind = kind;
        this.pkg = pkg;
        this.goal = goal;
    }

    /**
     * A template from a document. Null when anything needed to judge it is missing: no source, a source that is
     * not one of the three kinds, a package that is not a package, no steps, more than the plan format allows,
     * an empty label, or a sentence longer than the plan format carries.
     *
     * Null rather than a half-built object, for the same reason {@link RoutePlan#parse(String)} returns null: a
     * template with a hole in it would be walked and confirmed as if the hole were not there.
     */
    public static Template documented(String source, int kind, String pkg, String goal,
                                      String[] labels, String[] whys) {
        if (source == null || source.trim().length() == 0) return null;
        if (kind != HELP_CENTER && kind != TUTORIAL_VIDEO && kind != WRITTEN_NOTE) return null;
        if (!RoutePlan.isPackage(pkg)) return null;
        if (labels == null || labels.length == 0 || labels.length > MAX_STEPS) return null;
        if (whys == null || whys.length != labels.length) return null;
        String g = goal == null ? "" : goal.trim();
        if (g.length() == 0) return null;
        Template t = new Template(source.trim(), kind, pkg.trim(), g);
        for (int i = 0; i < labels.length; i++) {
            String label = labels[i] == null ? "" : labels[i].trim();
            if (label.length() == 0 || label.length() > 60) return null;
            String why = whys[i] == null ? "" : whys[i].trim();
            if (why.length() == 0 || why.length() > 120) return null;
            t.steps.add(new Step(label, why));
        }
        return t;
    }

    public int size() { return steps.size(); }

    public Step step(int i) { return i >= 0 && i < steps.size() ? steps.get(i) : null; }

    public int confirmedCount() {
        int n = 0;
        for (int i = 0; i < steps.size(); i++) if (steps.get(i).state == CONFIRMED) n++;
        return n;
    }

    /** The first step the phone has not confirmed yet, or -1 when there is none. */
    public int nextToWalk() {
        for (int i = 0; i < steps.size(); i++) if (steps.get(i).state != CONFIRMED) return i;
        return -1;
    }

    /**
     * One step landed, and the phone says what it saw. False - and nothing changes - when the template is
     * already thrown away, when the index is not a step, when the evidence is empty, or when an earlier step is
     * still unconfirmed: a walk that skips a step is not a walk.
     */
    public boolean confirmed(int i, String evidence) {
        if (discarded) return false;
        if (i < 0 || i >= steps.size()) return false;
        if (evidence == null || evidence.trim().length() == 0) return false;
        if (i != nextToWalk()) return false;
        Step s = steps.get(i);
        s.state = CONFIRMED;
        s.evidence = evidence.trim();
        s.missed = "";
        return true;
    }

    /**
     * One step the phone could not confirm. The template is thrown away whole, here and not later: the rest of
     * its steps are never walked, and no step of it is stored as if the rest were fine.
     */
    public void failed(int i, String what) {
        if (discarded) return;
        if (i >= 0 && i < steps.size()) {
            Step s = steps.get(i);
            s.state = FAILED;
            s.missed = what == null ? "" : what.trim();
        }
        discarded = true;
        whyDiscarded = what == null ? "" : what.trim();
    }

    /** Thrown away whole: a step failed, so nothing in this template is trusted. */
    public boolean discarded() { return discarded; }

    /** Why it was thrown away, for the log. Empty until it is. */
    public String whyDiscarded() { return whyDiscarded; }

    /** Every step confirmed, and there is at least one. The only state in which this template is a route. */
    public boolean whole() {
        if (discarded || steps.isEmpty()) return false;
        for (int i = 0; i < steps.size(); i++) if (steps.get(i).state != CONFIRMED) return false;
        return true;
    }

    /** Whether this template may be kept as a route. The same test as whole(), named for the caller that stores. */
    public boolean storable() { return whole(); }

    /**
     * The route this template earned, or null. Null is the answer for a template that is not whole, and there is
     * no other method in this class that produces something the executor can run.
     *
     * The plan names controls instead of view ids, because that is what a documented flow knows: the ids are
     * only known once the phone reads the screen. Each step's promise is that the tap moved the phone, which is
     * the only promise {@link RoutePlan#local(String, List)} accepts for a step the phone planned itself.
     */
    public RoutePlan plan() {
        if (!whole()) return null;
        List<RoutePlan.Step> planned = new ArrayList<RoutePlan.Step>();
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            planned.add(new RoutePlan.Step(s.label, Expect.changed(), s.why));
        }
        return RoutePlan.local(pkg, planned);
    }

    /**
     * Where this template sits in the app's own route states: a proposal until the phone has walked all of it,
     * and an observation after that. A discarded template stays a proposal, which is a state that never acts.
     */
    public int state() {
        return whole() ? RouteState.OBSERVED : RouteState.PROPOSED;
    }

    /**
     * Whether anything may run from this template. Two gates, and the second one is the app's own rule: the
     * template has to be whole, and he has to have pressed the confirmation screen. A CONFIRMED route still
     * needs his press, and so does this.
     */
    public boolean mayAct(boolean userConfirmed) {
        if (!whole()) return false;
        return RouteState.mayAct(state(), userConfirmed);
    }

    /** What he is told when a template cannot be used, in his words. Empty when it can. */
    public String said() {
        if (discarded) return "القالب ده اتجرب ووقف — مش هعتمد عليه، هجيبه من الأول لو حبيت";
        if (whole()) return "";
        return "القالب ده لسه ما اتجربش على التليفون — مش هعمل بيه حاجة";
    }

    /** One line for the log: where it came from, how far the walk got, and what happened. */
    public String line() {
        StringBuilder sb = new StringBuilder("template ");
        sb.append(pkg).append('/').append(goal);
        sb.append(" from ").append(source);
        sb.append(" ").append(confirmedCount()).append('/').append(steps.size());
        if (discarded) sb.append(" discarded: ").append(whyDiscarded);
        else if (whole()) sb.append(" whole");
        return sb.toString();
    }
}
