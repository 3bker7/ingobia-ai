package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The recorder's door: the only place a press inside an app can become a step.
 *
 * <p>Main's conditions, 23 December, and each one is a way this goes wrong:
 *
 * <ol>
 *   <li><b>Open only while recording.</b> Nothing listens at any other time. The status path that already runs in the
 *       same accessibility service is not touched: {@link #observe} answers "" and the service carries on exactly as
 *       before.</li>
 *   <li><b>Failure closed, not open.</b> An event whose screen cannot be read records nothing and says «الدوسة دي
 *       ماعرفتش أقرا شاشتها». A wrong step is far worse than a missing one, because a wrong step is replayed.</li>
 *   <li><b>A step cap</b>, and at the cap it stops and says so.</li>
 * </ol>
 */
public final class RecordGate {

    /**
     * Whether the recorder may record at all (main, 23 December: «انشر ٤٤١ — بس والمسجّل مقفول»).
     *
     * <p>The recorder is the only thing in this release that touches the accessibility service the whole app stands
     * on, and it is worth nothing to the owner until he has tried the section map that shipped in 440: nobody records
     * a route before knowing where the app already goes. So the code stays, tested and wired, and sleeps here until
     * the map has been tried on his phone; it opens in 442.
     *
     * <p>False means the door is shut: {@link #recording()} is false whatever anyone started, {@link #observe} answers
     * "" for every press, and the status path in the accessibility service is untouched. The release gate reads this
     * value out of the built dex, not out of the tree, so a build that ships with it open cannot go out.
     */
    public static final boolean RECORDER_ENABLED = false;

    /** How many presses one recording may take. */
    public static final int MAX_STEPS = 12;

    private static RouteRecorder current;
    private static String app = "";
    private static String pkg = "";

    private RecordGate() { }

    public static synchronized void start(String appName, String packageName, String section) {
        if (!RECORDER_ENABLED) return;                 // the recorder sleeps until the map has been tried (441)
        app = appName == null ? "" : appName;
        pkg = packageName == null ? "" : packageName;
        current = new RouteRecorder(app, pkg, section);
    }

    public static synchronized void stop() { current = null; }

    public static synchronized boolean recording() { return RECORDER_ENABLED && current != null; }

    public static synchronized RouteRecorder current() { return current; }

    public static synchronized void clearForTest() { current = null; }

    /**
     * One press, as the accessibility service saw it: which app it was in, what the screen said, and what was pressed.
     * Returns the line to say, or "" when nothing is being recorded - which is what keeps every other path untouched.
     */
    public static synchronized String observe(String eventPkg, List<String> screenLabels, String tap) {
        if (current == null) return "";
        String where = eventPkg == null ? "" : eventPkg.trim();
        if (pkg.length() > 0 && where.length() > 0 && !pkg.equals(where)) {
            String line = current.leftApp(where);
            current = null;
            return line;
        }
        if (current.count() >= MAX_STEPS) {
            String line = RecordSay.cap();
            current = null;
            return line;
        }
        // failure closed: a screen we cannot read records nothing
        if (screenLabels == null || screenLabels.isEmpty()) return RecordSay.UNREADABLE;
        return current.pressed(screenLabels, tap);
    }

    /** The step count so far, for the sentence at the cap. */
    public static synchronized int steps() { return current == null ? 0 : current.count(); }

    /** Labels for a screen, in the order they appear, capped so one long screen cannot flood the shape. */
    public static List<String> labels(List<String> texts) {
        List<String> out = new ArrayList<String>();
        if (texts == null) return out;
        for (int i = 0; i < texts.size() && out.size() < 12; i++) {
            String t = texts.get(i);
            if (t == null) continue;
            String v = t.trim();
            if (v.length() == 0) continue;
            if (!out.contains(v)) out.add(v);
        }
        return out;
    }
}
