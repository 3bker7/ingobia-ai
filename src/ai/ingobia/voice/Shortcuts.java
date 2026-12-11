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

    /** Manufacturer autostart screens, most common first. Each is tried by its real component name. */
    private static final String[][] AUTOSTART = {
            // OPPO / realme / ColorOS
            {"أوبو (ColorOS)", "com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
            {"أوبو (ColorOS)", "com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
            {"أوبو (ColorOS)", "com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
            {"أوبو (ColorOS)", "com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"},
            // Xiaomi / Redmi / POCO
            {"شاومي (MIUI)", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
            // Huawei / Honor
            {"هواوي", "com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
            {"هواوي", "com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
            // vivo / iQOO
            {"فيفو", "com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
            {"فيفو", "com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"},
            // OnePlus
            {"ون بلس", "com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"},
            // Samsung
            {"سامسونج", "com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"},
            {"سامسونج", "com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity"},
            // Meizu
            {"ميزو", "com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity"},
            // Asus / Nokia / Lenovo / Letv
            {"أسوس", "com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"},
            {"لينوفو", "com.lenovo.security", "com.lenovo.security.purebackground.PureBackgroundActivity"},
            {"ليت في", "com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity"},
    };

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
                "مش قادر أفتح شاشة البطارية — الإعدادات › البطارية › تحسين استهلاك البطارية");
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
                "مش قادر أفتح إمكانية الوصول — الإعدادات › إمكانية الوصول › إنجوبيا AI");
    }

    /** Tries every known autostart screen; returns the first that actually opened. */
    public static Step autostart(Context c) {
        for (int i = 0; i < AUTOSTART.length; i++) {
            try {
                Intent intent = new Intent();
                intent.setComponent(new ComponentName(AUTOSTART[i][1], AUTOSTART[i][2]));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (intent.resolveActivity(c.getPackageManager()) == null) continue;
                c.startActivity(intent);
                return new Step(true, "فتحت شاشة التشغيل التلقائي بتاعة " + AUTOSTART[i][0] + " — شغّل إنجوبيا AI");
            } catch (Throwable ignored) { }
        }
        return new Step(false, "تليفونك مش بيفتح شاشة التشغيل التلقائي من برّه. الطريق اليدوي: "
                + "الإعدادات › التطبيقات › إدارة التطبيقات › إنجوبيا AI › «التشغيل التلقائي» = شغال، "
                + "و«السماح بالنشاط في الخلفية» = شغال، وبعدين في شاشة التطبيقات الأخيرة اقفل كارت إنجوبيا.");
    }
}
