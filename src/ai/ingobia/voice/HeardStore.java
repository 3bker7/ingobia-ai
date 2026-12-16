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
    }

    public static void save(Context c) {
        try { prefs(c).edit().putString(KEY, Heard.encode()).apply(); } catch (Throwable ignored) { }
        // and in the one memory: what he said and what it understood, so a correction is one answer per phrase and
        // not a second one beside the first (Memory, Ahmed 15 December). Nothing here leaves the phone either.
        try {
            Memory m = Maps.memory(c);
            java.util.List<Heard.Entry> all = Heard.all();
            for (int i = 0; i < all.size(); i++) {
                Heard.Entry e = all.get(i);
                if (e == null || e.said.trim().length() == 0) continue;
                m.correct("heard", e.said.trim(), e.understood, System.currentTimeMillis());
            }
            Maps.writeMemory(c, m);
        } catch (Throwable t) {
            Trail.add(c, "الذاكرة ماتحفظتش: " + t.getClass().getSimpleName());
        }
    }

    public static void clear(Context c) {
        Heard.clear();
        try { prefs(c).edit().remove(KEY).apply(); } catch (Throwable ignored) { }
    }
}
