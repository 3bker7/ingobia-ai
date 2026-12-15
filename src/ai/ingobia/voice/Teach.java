package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Teaching the app one place by hand: it asks, he presses, it watches and records, and it never learns on its own.
 *
 * <p>Ahmed's rule, 15 December: «أعلّمني» and wait for his press, and nothing is learned without him saying so. The
 * app can already walk a screen it has a map for and can explore within bounds, but a map it built by itself would
 * be a map nobody asked for, and the first wrong tap inside Instagram is his account doing something he did not ask
 * for. So the session has states, and every state has one sentence.
 *
 * <p>A recorded step is kept only when it is tied to the screen it was seen on and the screen changed after it. A
 * press that changed nothing is not a step, and a session with no steps ends by saying so instead of pretending it
 * learned something.
 */
public final class Teach {

    public static final int IDLE = 0, ASKED = 1, WATCHING = 2, DONE = 3, STOPPED = 4;

    /** One recorded step: the screen it was seen on, the button he pressed, and the screen it led to. */
    public static final class Step {
        public final String from, button, to;
        public Step(String from, String button, String to) { this.from = from; this.button = button; this.to = to; }
    }

    private int state = IDLE;
    private String app = "";
    private String place = "";
    private final List<Step> steps = new ArrayList<Step>();

    /** He asked for a place the app does not know: the app offers to be taught and waits. */
    public void ask(String app, String place) {
        this.app = app == null ? "" : app;
        this.place = place == null ? "" : place;
        this.steps.clear();
        this.state = ASKED;
    }

    /** He pressed «علّمني». Nothing is watched before this, and this is the only way in. */
    public boolean begin() {
        if (state != ASKED) return false;
        state = WATCHING;
        return true;
    }

    /** He said no, or walked away: the session ends and keeps nothing. */
    public void stop() {
        state = STOPPED;
    }

    /** Whether the app may look at the screen right now. */
    public boolean watching() { return state == WATCHING; }

    /**
     * One press, as it happened: the screen before, the button, the screen after. Kept only when the screen
     * actually changed, because a press that changed nothing taught nothing.
     */
    public boolean record(String from, String button, String to) {
        if (state != WATCHING) return false;
        if (from == null || button == null || to == null) return false;
        if (from.length() == 0 || button.length() == 0 || to.length() == 0) return false;
        if (from.equals(to)) return false;
        steps.add(new Step(from, button, to));
        return true;
    }

    /** He is done. The session ends and says how many steps it kept. */
    public void finish() {
        state = DONE;
    }

    public int state() { return state; }

    /** The place this session is about, in the words he used for it. */
    public String place() { return place; }

    /** The app this session is about. */
    public String app() { return app; }
    public int size() { return steps.size(); }
    public List<Step> steps() { return new ArrayList<Step>(steps); }

    /**
     * What he hears when the app has no map for the place he asked for. It does not offer to learn, because
     * nothing records the screen yet: inviting him to press «علّمني» and then doing nothing is a promise the app
     * cannot keep (release review of 5.66, 15 December). When the session is wired, this line goes back to asking.
     */
    public String askLine() {
        String where = app.length() == 0 ? "" : " في " + app;
        String what = place.length() == 0 ? "الطريق ده" : place;
        return "لسه ماعرفش " + what + where + " — ولسه مش بعرف أتعلم الشاشات، هجيبهالك قريب";
    }

    /** What he hears when the session ends: the truth about what was kept. */
    public String doneLine() {
        if (state != DONE) return "";
        if (steps.size() == 0) return "ماسجلتش حاجة — مافيش زرار اتغيرت بيه الشاشة";
        if (steps.size() == 1) return "سجلت خطوة واحدة — عايز تحفظها؟";
        return "سجلت " + steps.size() + " خطوات — عايز أحفظهم؟";
    }
}
