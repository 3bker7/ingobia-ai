package ai.ingobia.voice;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

/** One tap to the exact system screen, and an honest answer when a phone will not open it. */
public final class Shortcuts {

    public static class Step {
        public final boolean opened;
        public final String message;
        public Step(boolean o, String m) { opened = o; message = m; }
    }

    /**
     * Manufacturer autostart screens. The phone's own family is tried first: some phones carry another
     * brand's settings package as well, and opening that one shows a screen that does not belong there.
     * Row: {family, label, package, activity}.
     */
    private static final String[][] AUTOSTART = {
            // OPPO / realme / ColorOS
            {"oppo", "ColorOS", "com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
            {"oppo", "ColorOS", "com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
            {"oppo", "ColorOS", "com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
            {"oppo", "ColorOS", "com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"},
            {"oppo", "ColorOS", "com.coloros.safecenter", "com.coloros.safecenter.permission.PermissionManagerActivity"},
            // Xiaomi / Redmi / POCO
            {"xiaomi", "MIUI", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
            // Huawei / Honor
            {"huawei", "EMUI", "com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
            {"huawei", "EMUI", "com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
            // vivo / iQOO
            {"vivo", "Funtouch", "com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
            {"vivo", "Funtouch", "com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"},
            // OnePlus
            {"oneplus", "OxygenOS", "com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"},
            // Samsung
            {"samsung", "One UI", "com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"},
            {"samsung", "One UI", "com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity"},
            // Meizu
            {"meizu", "Flyme", "com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity"},
            // Asus / Lenovo / Letv
            {"asus", "Asus", "com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"},
            {"lenovo", "Lenovo", "com.lenovo.security", "com.lenovo.security.purebackground.PureBackgroundActivity"},
            {"letv", "Letv", "com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity"},
    };

    /** The phone's own family, from what the system reports. */
    static String family() {
        String m = (Build.MANUFACTURER == null ? "" : Build.MANUFACTURER).toLowerCase(java.util.Locale.ROOT);
        String b = (Build.BRAND == null ? "" : Build.BRAND).toLowerCase(java.util.Locale.ROOT);
        String s = m + " " + b;
        if (s.contains("oppo") || s.contains("realme")) return "oppo";
        if (s.contains("oneplus")) return "oneplus";
        if (s.contains("xiaomi") || s.contains("redmi") || s.contains("poco")) return "xiaomi";
        if (s.contains("huawei") || s.contains("honor")) return "huawei";
        if (s.contains("vivo") || s.contains("iqoo")) return "vivo";
        if (s.contains("samsung")) return "samsung";
        if (s.contains("meizu")) return "meizu";
        if (s.contains("asus")) return "asus";
        if (s.contains("lenovo") || s.contains("motorola")) return "lenovo";
        if (s.contains("letv")) return "letv";
        return "";
    }

    /**
     * The written route for this phone, from the dictionary's oem_path rows: the row for its own skin,
     * in Arabic, with the honest line when the row is only a model's guess. A skin the table does not
     * name gets the general path and is told that it is general.
     */
    public static String manual(Context c, String need, String fallback) {
        String skin = OemPath.skin(Build.MANUFACTURER, Build.BRAND);
        OemPath.Guide g = OemPath.forDevice(Dicts.get(c), Profile.current(c), need, "إنجوبيا AI");
        if (g.missing) return fallback;
        return g.intro() + " — " + g.all();
    }

    /** The written route to autostart, for when no screen opens or the screen does not hold the switch. */
    public static String manualAutostart(Context c) {
        return manual(c, OemPath.AUTOSTART,
                "الإعدادات › التطبيقات › إدارة التطبيقات › إنجوبيا AI › «التشغيل التلقائي» = شغال، "
                        + "و«السماح بالنشاط في الخلفية» = شغال");
    }

    /** The written route to the accessibility switch, for when the settings screen will not open. */
    public static String manualAccessibility(Context c) {
        return manual(c, OemPath.A11Y, "الإعدادات › إمكانية الوصول › إنجوبيا AI");
    }

    /** The written route to the battery exemption, for when the battery screen will not open. */
    public static String manualBattery(Context c) {
        return manual(c, OemPath.BATTERY, "الإعدادات › البطارية › تحسين استهلاك البطارية › إنجوبيا AI");
    }

    private Shortcuts() { }

    private static Step openIntent(Context c, Intent i, String okText, String failText) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(c.getPackageManager()) == null) return new Step(false, failText);
            c.startActivity(i);
            return new Step(true, okText);
        } catch (Throwable t) {
            return new Step(false, failText);
        }
    }

    public static Step appDetails(Context c) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + c.getPackageName()));
        return openIntent(c, i, "فتحت شاشة البرنامج في الإعدادات",
                "مش قادر أفتح شاشة البرنامج — الإعدادات › التطبيقات › إنجوبيا AI");
    }

    public static Step battery(Context c) {
        Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + c.getPackageName()));
        Step s = openIntent(c, i, "فتحت شاشة إعفاء البطارية — دوس «سماح»",
                null);
        if (s.opened) return s;
        Intent j = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
        return openIntent(c, j, "فتحت قايمة البطارية — اختار إنجوبيا AI ووقّف التحسين",
                "مش قادر أفتح شاشة البطارية — " + manualBattery(c));
    }

    public static Step notifications(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName());
            Step s = openIntent(c, i, "فتحت إشعارات البرنامج", null);
            if (s.opened) return s;
        }
        Intent j = new Intent("android.settings.APP_NOTIFICATION_SETTINGS");
        j.putExtra("app_package", c.getPackageName());
        j.putExtra("app_uid", c.getApplicationInfo().uid);
        Step s2 = openIntent(c, j, "فتحت إشعارات البرنامج", null);
        if (s2.opened) return s2;
        return appDetails(c);
    }

    public static Step accessibility(Context c) {
        Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        i.putExtra(":settings:fragment_args_key",
                new ComponentName(c, WhatsAppStatusService.class).flattenToString());
        Step s = openIntent(c, i, "فتحت إمكانية الوصول — فعّل «إنجوبيا AI» من القايمة", null);
        if (s.opened) return s;
        Intent j = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        return openIntent(c, j, "فتحت إمكانية الوصول — اختار إنجوبيا AI وفعّلها",
                "مش قادر أفتح إمكانية الوصول — " + manualAccessibility(c));
    }

    /**
     * Tries the phone's own autostart screen first, then the others. It only says a screen opened when
     * a component really resolved and started, and it never claims a brand it did not open.
     */
    public static Step autostart(Context c) {
        String mine = family();
        // two passes: the phone's own family first, then everything else
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < AUTOSTART.length; i++) {
                boolean same = mine.length() > 0 && mine.equals(AUTOSTART[i][0]);
                if (pass == 0 && !same) continue;
                if (pass == 1 && same) continue;
                try {
                    Intent intent = new Intent();
                    intent.setComponent(new ComponentName(AUTOSTART[i][2], AUTOSTART[i][3]));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    if (intent.resolveActivity(c.getPackageManager()) == null) continue;
                    c.startActivity(intent);
                    if (same) {
                        return new Step(true, "فتحت شاشة التشغيل التلقائي — شغّل إنجوبيا AI");
                    }
                    // it opened, but it is not this phone's own screen: say that instead of a brand name
                    return new Step(true, "فتحت شاشة إعدادات — لو مش شاشة التشغيل التلقائي اللي فيها إنجوبيا AI، "
                            + "ارجع واستخدم الطريق اليدوي: " + manualAutostart(c));
                } catch (Throwable ignored) { }
            }
        }
        return new Step(false, "تليفونك مش بيفتح شاشة التشغيل التلقائي من برّه. الطريق اليدوي: " + manualAutostart(c));
    }
}
