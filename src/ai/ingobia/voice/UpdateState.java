package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The two facts about an update that have to survive the app being closed and reopened: which version was being
 * installed, and when the app last asked the site.
 *
 * <p>The version being installed is written before the installer opens, so the next start can compare the phone's
 * own version with it - the only way «حدّثت» can be checked by the app itself instead of believed.
 */
public final class UpdateState {

    private static final String FILE = "update-state";
    private static final String K_TARGET = "targetCode";
    private static final String K_TARGET_NAME = "targetName";
    private static final String K_LAST = "lastCheck";

    private UpdateState() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** Called when the install is started, before the installer is handed the file. */
    public static void setPending(Context c, int code, String name) {
        prefs(c).edit().putInt(K_TARGET, code).putString(K_TARGET_NAME, name == null ? "" : name).apply();
    }

    public static int pendingCode(Context c) {
        return prefs(c).getInt(K_TARGET, 0);
    }

    /**
     * What the app says on this start about the install that was started before: "" when it is running the version
     * it downloaded (or when no install was started), and the mismatch sentence when it is not.
     */
    public static String verify(Context c) {
        int target = pendingCode(c);
        if (target <= 0) return "";
        int running = Updater.versionCode(c);
        String said = UpdateNotice.afterInstall(target, prefs(c).getString(K_TARGET_NAME, ""),
                running, Updater.versionName(c));
        // the install landed: the record is done, and it is cleared so it is never said twice
        if (running >= target) prefs(c).edit().remove(K_TARGET).remove(K_TARGET_NAME).apply();
        return said;
    }

    public static long lastCheck(Context c) {
        return prefs(c).getLong(K_LAST, 0L);
    }

    public static void checked(Context c, long nowMs) {
        prefs(c).edit().putLong(K_LAST, nowMs).apply();
    }

    /** True when the running app should ask the site again. */
    public static boolean due(Context c) {
        return UpdateNotice.due(lastCheck(c), System.currentTimeMillis());
    }
}
