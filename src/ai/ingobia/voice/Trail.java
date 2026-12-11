package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * A few lines kept on disk so a failure that happens while no screen is open (a restart, a boot)
 * still shows up in the log behind «ادخل جوا» instead of disappearing with a swallowed exception.
 */
public final class Trail {

    private static final String PREFS = "ingobia";
    private static final String KEY = "trail";
    private static final int MAX = 900;

    private Trail() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void add(Context c, String line) {
        if (line == null || line.trim().length() == 0) return;
        try {
            String old = prefs(c).getString(KEY, "");
            String all = line + "\n" + old;
            if (all.length() > MAX) all = all.substring(0, MAX);
            prefs(c).edit().putString(KEY, all).commit();
        } catch (Throwable ignored) { }
    }

    public static String read(Context c) {
        try {
            String s = prefs(c).getString(KEY, "");
            return s == null ? "" : s;
        } catch (Throwable t) {
            return "";
        }
    }

    public static void clear(Context c) {
        try { prefs(c).edit().remove(KEY).commit(); } catch (Throwable ignored) { }
    }
}
