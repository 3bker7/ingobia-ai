package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Walking a route he recorded, one verified step at a time.
 *
 * <p>Main's rules, 23 December, each one closing a different way this goes wrong:
 *
 * <ol>
 *   <li><b>Every tap is checked before it moves.</b> Read the screen, compare it with the shape recorded for that
 *       step, and only then press. No match means stop where it is, and the line says so. Never press and see.</li>
 *   <li><b>The route belongs to a screen shape, not to an app.</b> An app that updated has a shape the route was not
 *       recorded on, so the route is stale: it does not run, and the line says the app changed. A stale route running
 *       blind is worse than no route, because it presses somewhere nobody has looked.</li>
 *   <li><b>A step cap.</b> At the cap it stops and says it could not get there, instead of circling.</li>
 *   <li><b>The last step is still a stop.</b> Walking reaches the section and stops there; opening the thing itself
 *       stays closed until the action press is opened.</li>
 *   <li><b>A failure is recorded</b> the way the map records one: which app, which section, which step.</li>
 * </ol>
 *
 * <p><b>No tap is written in this class.</b> Every tap comes out of a route he recorded himself; this code decides
 * only whether a step may be taken, and what to say when it may not.
 */
public final class SectionWalk {

    /** How many steps a walk may take before it gives up and says so. */
    public static final int MAX_STEPS = 8;

    /** One recorded step: what was pressed, the shape of the screen it was pressed on, and which app it was in. */
    public static final class Step {
        public final String tap;
        public final List<String> shape;
        public final String pkg;

        public Step(String tap, List<String> shape) { this(tap, shape, ""); }

        public Step(String tap, List<String> shape, String pkg) {
            this.tap = tap == null ? "" : tap;
            this.shape = shape == null ? new ArrayList<String>() : new ArrayList<String>(shape);
            this.pkg = pkg == null ? "" : pkg;
        }
    }

    /** A route he recorded: the app, the place it leads to, and the steps in order. */
    public static final class Route {
        public final String pkg, section;
        public final List<Step> steps;

        public Route(String pkg, String section, List<Step> steps) {
            this.pkg = pkg == null ? "" : pkg;
            this.section = section == null ? "" : section;
            this.steps = steps == null ? new ArrayList<Step>() : new ArrayList<Step>(steps);
        }
    }

    public static final String ARRIVED = "ARRIVED";
    public static final String SHAPE_CHANGED = "SHAPE_CHANGED";
    public static final String NO_ROUTE = "NO_ROUTE";
    public static final String TOO_LONG = "TOO_LONG";
    /** A step recorded in another app: the route belongs to one app, so this route is void. */
    public static final String FOREIGN_STEP = "FOREIGN_STEP";

    public static final class Outcome {
        public final String state;
        public final int step;        // the step it stopped at, 0 when it never moved
        public final String said;

        Outcome(String state, int step, String said) {
            this.state = state; this.step = step; this.said = said;
        }
    }

    private SectionWalk() { }

    /**
     * Walk the route over the screens given, in order. This is the decision layer only: it says whether each step may
     * be taken and what to say when one may not. The pressing belongs to the phone, and only a step that passed the
     * check here is ever pressed there.
     */
    public static Outcome walk(String appName, Route route, List<List<String>> screens) {
        String app = appName == null || appName.trim().length() == 0 ? "البرنامج" : appName.trim();
        if (route == null || route.steps.isEmpty()) {
            return new Outcome(NO_ROUTE, 0, "معنديش مسار مسجل لـ" + app + ". تسجّله بإيدك مرة واحدة؟");
        }
        // A ROUTE BELONGS TO ONE APP (main, 23 December). A step recorded inside another program would be replayed
        // somewhere else entirely, so it voids the route instead of being skipped.
        for (int i = 0; i < route.steps.size(); i++) {
            String stepPkg = route.steps.get(i).pkg;
            if (stepPkg.length() > 0 && route.pkg.length() > 0 && !stepPkg.equals(route.pkg)) {
                failed(route.pkg, route.section, route.steps.get(i).tap);
                return new Outcome(FOREIGN_STEP, i, "المسار فيه دوسة في برنامج تاني. مش هتحرك.");
            }
        }
        List<List<String>> seen = screens == null ? new ArrayList<List<String>>() : screens;
        for (int i = 0; i < route.steps.size(); i++) {
            if (i >= MAX_STEPS) {
                return new Outcome(TOO_LONG, i, "جربت " + MAX_STEPS + " خطوة ومش لاقي الطريق. وقفت.");
            }
            List<String> now = i < seen.size() ? seen.get(i) : new ArrayList<String>();
            if (!sameShape(route.steps.get(i).shape, now)) {
                failed(route.pkg, route.section, route.steps.get(i).tap);
                return new Outcome(SHAPE_CHANGED, i, "وصلت لشاشة مش زي اللي سجلتها. وقفت.");
            }
        }
        // the last step is still a stop: the walk reaches the place, it does not open the thing
        return new Outcome(ARRIVED, route.steps.size(), "");
    }

    /** Two screen shapes match when every anchor recorded for the step is on the screen now. */
    static boolean sameShape(List<String> recorded, List<String> now) {
        if (recorded == null || recorded.isEmpty()) return false;   // a step with no shape is a step nobody checked
        List<String> folded = new ArrayList<String>();
        List<String> live = now == null ? new ArrayList<String>() : now;
        for (int i = 0; i < live.size(); i++) folded.add(Sections.fold(live.get(i)));
        for (int i = 0; i < recorded.size(); i++) {
            String want = Sections.fold(recorded.get(i));
            if (want.length() == 0) continue;
            boolean there = false;
            for (int j = 0; j < folded.size(); j++) {
                if (folded.get(j).indexOf(want) >= 0) { there = true; break; }
            }
            if (!there) return false;
        }
        return true;
    }

    /** Which step failed, for the record: app, section and the tap that was about to be taken. */
    private static final Map<String, Integer> FAILS = new LinkedHashMap<String, Integer>();

    public static synchronized void failed(String pkg, String section, String tap) {
        String k = (pkg == null ? "" : pkg.trim()) + "|" + (section == null ? "" : section.trim()) + "|"
                + (tap == null ? "" : tap.trim());
        Integer had = FAILS.get(k);
        FAILS.put(k, had == null ? 1 : had.intValue() + 1);
    }

    public static synchronized int failures(String pkg, String section, String tap) {
        Integer had = FAILS.get((pkg == null ? "" : pkg.trim()) + "|" + (section == null ? "" : section.trim()) + "|"
                + (tap == null ? "" : tap.trim()));
        return had == null ? 0 : had.intValue();
    }

    public static synchronized List<String> failedSteps() {
        return new ArrayList<String>(FAILS.keySet());
    }

    public static synchronized void clearFails() {
        FAILS.clear();
    }
}
