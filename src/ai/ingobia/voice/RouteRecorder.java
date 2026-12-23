package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Recording a route with his own hand, as one small state machine.
 *
 * <p>Named apart from {@link Recorder}, which records the microphone: this one records his presses. The app walks
 * beside him - it takes the screen he is standing on when he presses, keeps that as the step's shape, and never
 * invents a step of its own. The rules are the ones main set on 23 December, each closing a way a recorded route goes
 * wrong later:
 *
 * <ul>
 *   <li>a press outside the app stops the recording and asks whether to keep what he has;</li>
 *   <li>the back button is not a step - it takes the last one off;</li>
 *   <li>a press whose screen could not be read is a gap, remembered and admitted in the save question;</li>
 *   <li>a route belongs to one app, so a step recorded in another one voids it.</li>
 * </ul>
 */
public final class RouteRecorder {

    private final String app;
    private final String pkg;
    private final String section;
    private final List<SectionWalk.Step> steps = new ArrayList<SectionWalk.Step>();
    private boolean gap;
    private boolean stopped;

    public RouteRecorder(String app, String pkg, String section) {
        this.app = app == null ? "" : app.trim();
        this.pkg = pkg == null ? "" : pkg.trim();
        this.section = section == null ? "" : section.trim();
    }

    public String app() { return app; }

    public int count() { return steps.size(); }

    public boolean hasGap() { return gap; }

    public boolean stopped() { return stopped; }

    /** He pressed something on this screen: the screen becomes the step's shape and the press becomes the step. */
    public String pressed(List<String> screenLabels, String tap) {
        if (stopped) return RecordSay.NOT_SAVED;
        // the recorder holds its own cap, so a caller that forgets the gate's check cannot record forever
        if (steps.size() >= RecordGate.MAX_STEPS) { stopped = true; return RecordSay.cap(); }
        if (screenLabels == null || screenLabels.isEmpty()) {
            gap = true;                                   // unreadable: a gap, not a wall
            return RecordSay.UNREADABLE;
        }
        steps.add(new SectionWalk.Step(tap, screenLabels, pkg));
        return RecordSay.step(steps.size(), tap);
    }

    /** He pressed back: the last step comes off, and nothing else changes. */
    public String back() {
        if (stopped) return RecordSay.NOT_SAVED;
        if (steps.isEmpty()) return RecordSay.BACK_EMPTY;
        steps.remove(steps.size() - 1);
        return RecordSay.BACK_UNDO;
    }

    /** The front app changed: the recording stops, and the question is whether to keep what he has. */
    public String leftApp(String otherApp) {
        stopped = true;
        return RecordSay.leftApp(app);
    }

    /** The question at the end, with the app's name and any gap in it. */
    public String finishAsk(String name) {
        return RecordSay.doneAsk(steps.size(), app, name, gap);
    }

    /** The route as recorded, or null when there is nothing worth saving. */
    public SectionWalk.Route route() {
        if (steps.isEmpty()) return null;
        return new SectionWalk.Route(pkg, section, steps);
    }

    /** What he hears after it is saved, or after an old route with the same name is asked about. */
    public String saved(String name, boolean hadOld) {
        return hadOld ? RecordSay.replaceAsk(name, app) : RecordSay.saved(name, app);
    }
}
