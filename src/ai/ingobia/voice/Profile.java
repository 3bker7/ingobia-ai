package ai.ingobia.voice;

import android.content.Context;
import android.os.Build;

/**
 * The device profile, kept once and rebuilt whenever the answer could have changed: after a reboot,
 * after the app itself is updated, and after Android is upgraded on the phone.
 *
 * It is read from the system every time rather than trusted from the store, because a stale profile is
 * how a confident wrong settings path reaches his screen. The store exists so the log and the report can
 * say when the phone changed under the app, not so the app can avoid asking.
 */
public final class Profile {

    private static final String PREFS = "ingobia";
    private static final String KEY_STAMP = "device_stamp";
    private static final String KEY_LINE = "device_line";

    private Profile() { }

    /** What the system says about this phone right now. */
    public static Device read() {
        return Device.of(Build.MODEL, Build.MANUFACTURER, Build.BRAND, Build.VERSION.SDK_INT,
                Build.VERSION.RELEASE);
    }

    /**
     * The profile, rebuilt and stored when anything changed. Returns the device in hand, never the stored
     * copy, so a stale store can only ever be a note in the log and not a wrong path on his screen.
     */
    public static Device current(Context c) {
        Device now = read();
        try {
            String was = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_STAMP, "");
            if (!now.stamp().equals(was)) {
                c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putString(KEY_STAMP, now.stamp())
                        .putString(KEY_LINE, now.line())
                        .commit();
                if (was != null && was.length() > 0) {
                    Trail.add(c, "التليفون اتغير تحت البرنامج: " + was + " ← " + now.stamp());
                } else {
                    Trail.add(c, "التليفون: " + now.line());
                }
                SafeLog.add("DEVICE", now.code());
            }
        } catch (Throwable ignored) { }
        return now;
    }

    /** What was written down last time, for the report: "" when nothing was. */
    public static String storedLine(Context c) {
        try {
            return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LINE, "");
        } catch (Throwable t) {
            return "";
        }
    }
}
