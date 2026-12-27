package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Where the last request is remembered: this phone, this app, three numbers and no sentence.
 *
 * <p>main, 27 December: «يتحفظ على الجهاز بس». Nothing here leaves the phone, and nothing here can hold a word he
 * said - there is no field for one.
 */
public final class GiveUpStore {

    private static final String PREFS = "ingobia_giveup";
    private static final String K_ASKS = "last_asks";
    private static final String K_DONE = "last_done";
    private static final String K_TURNS = "turns";
    private static final String K_STOPPED = "stopped";
    private static final String K_WAITING = "last_waiting";
    private static final String K_WAITS = "waiting";

    private GiveUpStore() { }

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** One turn is over: remember how it ended and add it to the two totals. */
    public static void note(Context c, int asks, boolean executed) {
        note(c, asks, executed, false);
    }

    /** One turn is over: executed, still waiting for his answer, or stopped. Only the last of the three is a loss. */
    public static void note(Context c, int asks, boolean executed, boolean waiting) {
        try {
            SharedPreferences.Editor e = p(c).edit();
            e.putInt(K_ASKS, Math.max(0, asks));
            e.putBoolean(K_DONE, executed);
            e.putBoolean(K_WAITING, waiting);
            e.putInt(K_TURNS, p(c).getInt(K_TURNS, 0) + 1);
            if (waiting) e.putInt(K_WAITS, p(c).getInt(K_WAITS, 0) + 1);
            else if (!executed) e.putInt(K_STOPPED, p(c).getInt(K_STOPPED, 0) + 1);
            e.commit();
        } catch (Throwable t) {
            Diagnostics.add("giveup", "عداد التخلي ماتحفظش", "", 0, "failed", t.getClass().getSimpleName());
        }
    }

    /** The one line for «ادخل جوا»; a phone that has never heard a request says so instead of inventing one. */
    public static String last(Context c) {
        try {
            if (p(c).getInt(K_TURNS, 0) == 0) return "لسه ماسمعتش منك حاجة";
            return GiveUp.line(p(c).getInt(K_ASKS, 0), p(c).getBoolean(K_DONE, false),
                    p(c).getBoolean(K_WAITING, false));
        } catch (Throwable t) {
            return "";
        }
    }

    /** Turns that ended with a question still on the screen: waiting, not lost. */
    public static int waiting(Context c) {
        try { return p(c).getInt(K_WAITS, 0); } catch (Throwable t) { return 0; }
    }

    public static int stopped(Context c) {
        try { return p(c).getInt(K_STOPPED, 0); } catch (Throwable t) { return 0; }
    }
}
