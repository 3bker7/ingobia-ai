package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The producer of a local plan: a flow the phone has already walked, turned into steps the phone can repeat
 * with no model at all.
 *
 * It only ever builds from a flow that earned it - confirmed by a clean run, not stale - and only when every step
 * is a press. A flow with a typing step is refused here rather than half-run: the text is not something the phone
 * can invent, and a plan that quietly drops a step would send the wrong thing.
 */
public final class LocalRoute {

    /** Either a plan the phone can run, or the sentence he is told instead. Never both, never neither. */
    public static final class Built {
        public final RoutePlan plan;
        public final String why;
        /** The screen the flow was learned on, empty when it was learned before screens were kept. */
        public final List<String> screen;
        Built(RoutePlan plan, String why) { this(plan, why, null); }
        Built(RoutePlan plan, String why, List<String> screen) {
            this.plan = plan;
            this.why = why;
            this.screen = screen == null ? new ArrayList<String>() : new ArrayList<String>(screen);
        }
        public boolean ok() { return plan != null; }
    }

    private LocalRoute() { }

    /**
     * @param skills the flows the phone recorded
     * @param pkg    the app he is in, which the flow has to belong to
     * @param said   his sentence, so the flow he means is the one whose name he said
     * @param now    the clock the staleness check is measured against
     */
    public static Built build(Compose skills, String pkg, String said, long now) {
        return build(skills, pkg, 0, said, now);
    }

    /**
     * The same, with the version of the app installed on this phone. A flow learned on another version is not
     * trusted: the screen it was learned on may have moved, and a route that runs on a changed screen presses
     * the wrong thing. Version 0 on either side means the phone cannot vouch for it either way.
     */
    public static Built build(Compose skills, String pkg, int installedVersion, String said, long now) {
        if (skills == null) return no("لسه ماعرفش أي مسار");
        if (pkg == null || pkg.length() == 0) return no("مش عارف هو في أنهي برنامج");
        List<Compose.Skill> all = skills.all();
        if (all.isEmpty()) return no("لسه ماعرفش أي مسار");
        String words = NameSlot.norm(said);
        for (int i = 0; i < all.size(); i++) {
            Compose.Skill s = all.get(i);
            if (!s.usable(now, installedVersion)) continue;
            if (!mentioned(s.name, words)) continue;
            return fromSkill(s, pkg);
        }
        return no("مفيش مسار محفوظ للطلب ده");
    }

    /** The flow as steps the phone can press by name, or the sentence that says why it cannot. */
    static Built fromSkill(Compose.Skill s, String pkg) {
        if (s == null || !s.confirmed) return no("المسار ده ماتأكدش قبل كده");
        List<RoutePlan.Step> steps = new ArrayList<RoutePlan.Step>();
        String opened = "";
        for (int i = 0; i < s.steps.length; i++) {
            String step = s.steps[i] == null ? "" : s.steps[i].trim();
            int sp = step.indexOf(' ');
            String verb = sp < 0 ? step : step.substring(0, sp).trim();
            String rest = sp < 0 ? "" : step.substring(sp + 1).trim();
            if ("OPEN".equals(verb)) { opened = rest; continue; }
            if (!"TAP".equals(verb)) {
                // a flow that types, or does anything else the phone cannot do alone, is not repeated without
                // a brain: refusing it whole is the only answer that cannot send the wrong thing
                return no("المسار ده فيه خطوة «" + (rest.length() > 0 ? rest : step) + "» مش دوسة، ومش هعملها من غير موديل");
            }
            if (rest.length() == 0) return no("المسار ده فيه دوسة من غير اسم");
            steps.add(new RoutePlan.Step(rest, Expect.changed(), "دوسة على «" + rest + "» في مسار اتعلمته قبل كده"));
        }
        if (steps.isEmpty()) return no("المسار ده مافيهوش دوسات");
        if (opened.length() > 0 && !opened.equals(pkg)) return no("المسار ده لبرنامج تاني");
        RoutePlan plan = RoutePlan.local(pkg, steps);
        if (plan == null) return no("مش قادر أجهز المسار ده");
        return new Built(plan, "", s.screen);
    }

    /** Whether he named the flow: his words contain its name, or its name contains what he said. */
    static boolean mentioned(String name, String words) {
        String n = NameSlot.norm(name);
        if (n.length() == 0 || words.length() == 0) return false;
        return words.indexOf(n) >= 0 || n.indexOf(words) >= 0;
    }

    private static Built no(String why) { return new Built(null, why); }
}
