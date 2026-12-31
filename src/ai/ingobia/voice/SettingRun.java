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

    /** The screen the phone publishes for this key, or "" when it publishes none. */
    static String actionFor(String key) {
        if (Setting.ACCESSIBILITY.equals(key)) return "android.settings.ACCESSIBILITY_SETTINGS";
        if (Setting.DISPLAY.equals(key)) return "android.settings.DISPLAY_SETTINGS";
        if (Setting.SOUND.equals(key)) return "android.settings.SOUND_SETTINGS";
        if (Setting.LOCALE.equals(key)) return "android.settings.LOCALE_SETTINGS";
        if (Setting.DATE.equals(key)) return "android.settings.DATE_SETTINGS";
        if (Setting.LOCATION.equals(key)) return "android.settings.LOCATION_SOURCE_SETTINGS";
        if (Setting.ZEN.equals(key)) return "android.settings.ZEN_MODE_SETTINGS";
        if (Setting.ACCOUNTS.equals(key)) return "android.settings.SYNC_SETTINGS";
        if (Setting.APPS.equals(key)) return "android.settings.APPLICATION_SETTINGS";
        if (Setting.BATTERY.equals(key)) return "android.settings.BATTERY_SAVER_SETTINGS";
        if (Setting.STORAGE.equals(key)) return "android.settings.INTERNAL_STORAGE_SETTINGS";
        return "";
    }

    /** What he hears: the screen that opened, and that the switch is his to press. */
    static String lineFor(String key) {
        if (Setting.ACCESSIBILITY.equals(key)) return "المفتاح ده مش من هنا — فتحتلك إعدادات الوصول، دوس عليه";
        if (Setting.DISPLAY.equals(key)) return "المفتاح ده مش من هنا — فتحتلك إعدادات الشاشة، دوس عليه";
        if (Setting.SOUND.equals(key)) return "المفتاح ده مش من هنا — فتحتلك إعدادات الصوت، دوس عليه";
        if (Setting.LOCALE.equals(key)) return "فتحتلك إعدادات اللغة — غيّرها من هناك";
        if (Setting.DATE.equals(key)) return "فتحتلك إعدادات الوقت والتاريخ — ظبطها من هناك";
        if (Setting.LOCATION.equals(key)) return "فتحتلك إعدادات الموقع — دوس على المفتاح";
        if (Setting.ZEN.equals(key)) return "فتحتلك إعدادات عدم الإزعاج — دوس على المفتاح";
        if (Setting.ACCOUNTS.equals(key)) return "فتحتلك إعدادات الحسابات والمزامنة — دوس من هناك";
        if (Setting.APPS.equals(key)) return "فتحتلك إعدادات التطبيقات — دوس من هناك";
        if (Setting.BATTERY.equals(key)) return "فتحتلك إعدادات البطارية — دوس من هناك";
        if (Setting.STORAGE.equals(key)) return "فتحتلك إعدادات التخزين — دوس من هناك";
        return Setting.NOT_FOUND;
    }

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
            // THE SCREENS THE PHONE PUBLISHES (31 December): the app opens the screen that holds the switch and says
            // which one. It never says the switch happened, because the press is his.
            String action = actionFor(key);
            if (action.length() > 0) {
                Intent i = new Intent(action);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (c.getPackageManager().resolveActivity(i, 0) != null) {
                    c.startActivity(i);
                    return lineFor(key);
                }
            }
            // no public screen for fast charging: saying so is the only honest answer
            return Setting.NOT_FOUND;
        } catch (Throwable t) {
            return Setting.NOT_FOUND;
        }
    }
}
