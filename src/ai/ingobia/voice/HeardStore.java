package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Where the «اللي سمعته» page is kept: in this app's own preferences, on this phone, and nowhere else.
 * It is written after every request so it survives the app being closed or the phone restarting, and it is
 * never read by the report and never sent by anything.
 */
public final class HeardStore {

    private static final String PREFS = "ingobia";
    private static final String KEY = "heard";
    private static boolean loaded;

    private HeardStore() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Reads what was saved once per process, so the page is there the moment he opens it. */
    public static void loadOnce(Context c) {
        if (loaded) return;
        loaded = true;
        try { Heard.load(prefs(c).getString(KEY, "")); } catch (Throwable ignored) { }
        try {
            java.util.List<Heard.Entry> all = Heard.all();
            if (!all.isEmpty()) {
                Heard.Entry last = all.get(all.size() - 1);
                lastWritten = last == null ? "" : last.said.trim();
            }
        } catch (Throwable ignored) { }
    }

    /** The last phrase already written into the one memory, so a turn appends one line and never rewrites it. */
    private static String lastWritten = "";

    /** The line's time, from the turn that wrote it: the store asks the rule itself, not its caller. */
    public static void save(Context c) { save(c, TurnMark.turn(), TurnMark.startedAt()); }

    /**
     * The same, for the turn that is writing.
     *
     * <p>A line from a turn the watchdog ended is refused here, in the store, so a caller that nobody thought of
     * cannot write it either (gate review, 22 December).
     */
    public static void save(Context c, int turn, long beganAt) {
        if (!MemoryLine.accept(turn)) {
            Trail.add(c, "الذاكرة: سطر دور مقفول اترفض");
            SafeLog.add("MEMORY", "CLOSED_TURN");
            return;
        }
        try { prefs(c).edit().putString(KEY, Heard.encode()).apply(); } catch (Throwable ignored) { }
        // and in the one memory: what he said and what it understood, so a correction is one answer per phrase and
        // not a second one beside the first (Memory, Ahmed 15 December). Nothing here leaves the phone either.
        // ONE LINE PER TURN, not a rewrite: until 22 December this walked every phrase it had ever heard and then
        // rewrote the whole memory file, so a turn got slower every day he used it.
        try {
            java.util.List<Heard.Entry> all = Heard.all();
            for (int i = all.size() - 1; i >= 0; i--) {
                Heard.Entry e = all.get(i);
                if (e == null || e.said.trim().length() == 0) continue;
                String said = e.said.trim();
                if (said.equals(lastWritten)) break;
                Maps.append(c, "heard", said, e.understood, MemoryLine.take(turn, beganAt));
                lastWritten = said;
                break;
            }
        } catch (Throwable t) {
            Trail.add(c, "الذاكرة ماتحفظتش: " + t.getClass().getSimpleName());
        }
    }

    /**
     * When this line belongs to, which is when the turn began - not when the line was written.
     *
     * <p>Gate review, 22 December, case (c): a turn that was cut, repeated and finished after the repeat wrote a
     * NEWER time than the answer he was hearing, so the newest-by-time read handed back the older sentence. With the
     * turn's own start time the older turn's line sorts before the newer one even when it is written after it.
     *
     * <p>Two turns that began in the same millisecond are ordered by the turn number, so the order is the order he
     * said them in and not the order the threads happened to wake in.
     */
    public static void clear(Context c) {
        Heard.clear();
        try { prefs(c).edit().remove(KEY).apply(); } catch (Throwable ignored) { }
    }
}
