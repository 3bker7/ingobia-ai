package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/**
 * Opening the phone's own settings screen for a setting the app was asked for (owner's R41/R21, 19 December).
 *
 * <p>Only a screen this Android actually publishes is opened. «الشحن السريع» has no public settings screen on Android,
 * so the app says it could not find it instead of opening something that is not it.
 */
public final class SettingRun {

    private SettingRun() { }

    public static String open(Context c, String key) {
        try {
            if (Setting.NOTIFICATIONS.equals(key)) {
                // the action is written out: the constant is not in every SDK level this app compiles against, and a
                // screen that is not there is caught by resolveActivity below, not by a missing symbol
                Intent i = new Intent("android.settings.NOTIFICATION_SETTINGS");
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (c.getPackageManager().resolveActivity(i, 0) == null) return Setting.NOT_FOUND;
                c.startActivity(i);
                return "فتحت إعدادات الإشعارات";
            }
            // no public screen for fast charging: saying so is the only honest answer
            return Setting.NOT_FOUND;
        } catch (Throwable t) {
            return Setting.NOT_FOUND;
        }
    }
}
