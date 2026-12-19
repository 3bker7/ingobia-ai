package ai.ingobia.voice;

import android.content.Context;
import android.content.res.Configuration;

/**
 * The font size he chose, kept and applied.
 *
 * <p>Ahmed's screen review, 19 December, item 12. Android has no per-app font size a normal app can set, but every
 * Activity can hand its own configuration to the views it builds. So the choice is kept under one word in the app's
 * preferences and wrapped around the Activity's context: the screens he reads are drawn at his size, and the rest of
 * his phone is left alone.
 */
public final class FontScale {

    private static final String PREFS = "ingobia";
    private static final String KEY = "font_step";

    private FontScale() { }

    /** The step he chose, as one of the three. */
    public static int saved(Context c) {
        try {
            return FontPlan.step(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, 0));
        } catch (Throwable t) {
            return 0;
        }
    }

    /** Keep his choice. A failed write is said in the log, not swallowed. */
    public static void save(Context c, int step) {
        try {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY, FontPlan.step(step)).commit();
        } catch (Throwable t) {
            SafeLog.add("FONT", "SAVE", "FAIL");
        }
    }

    /** The same context, at his size: what an Activity passes to attachBaseContext. */
    public static Context wrap(Context c) {
        try {
            Configuration conf = new Configuration(c.getResources().getConfiguration());
            conf.fontScale = FontPlan.scale(saved(c));
            return c.createConfigurationContext(conf);
        } catch (Throwable t) {
            return c;
        }
    }
}
