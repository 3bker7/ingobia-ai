package ai.ingobia.voice;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

/**
 * The asking half of Perms: every permission read from the system at the moment it matters, never from a
 * boolean kept anywhere, plus the one press that opens the right settings screen.
 *
 * The remembered value is not a cache of the permission: it is the record of what the answer was the last time
 * this permission mattered, and its only use is telling "never given" apart from "was given and has been taken
 * away". Nothing in the app may act on it instead of asking.
 */
public final class PermsCheck {

    private static final String PREFS = "ingobia_perms";
    private static final String LAST_SEEN = "seen_";
    private static final String LAST_AT = "at_";

    private PermsCheck() { }

    /** The live answer for one permission, from the authoritative source named in Perms.what(). */
    public static boolean grantedNow(Context c, String kind) {
        if (c == null || kind == null) return false;
        try {
            if (Perms.MIC.equals(kind)) return runtime(c, android.Manifest.permission.RECORD_AUDIO);
            if (Perms.CONTACTS.equals(kind)) return runtime(c, android.Manifest.permission.READ_CONTACTS);
            if (Perms.CALL.equals(kind)) return runtime(c, android.Manifest.permission.CALL_PHONE);
            if (Perms.PHONE_STATE.equals(kind)) return runtime(c, android.Manifest.permission.READ_PHONE_STATE);
            if (Perms.CALL_LOG.equals(kind)) return runtime(c, android.Manifest.permission.READ_CALL_LOG);
            if (Perms.NOTIFICATIONS.equals(kind)) {
                if (Build.VERSION.SDK_INT < 24) return true;
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                return nm != null && nm.areNotificationsEnabled();
            }
            if (Perms.OVERLAY.equals(kind)) {
                return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c);
            }
            if (Perms.WRITE_SETTINGS.equals(kind)) {
                return Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(c);
            }
            if (Perms.ACCESSIBILITY.equals(kind)) {
                WhatsAppStatusService s = WhatsAppStatusService.instance();
                if (s != null) return true;
                String flat = Settings.Secure.getString(c.getContentResolver(),
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                if (flat == null) return false;
                String me = c.getPackageName() + "/" + WhatsAppStatusService.class.getName();
                String shortMe = c.getPackageName() + "/.WhatsAppStatusService";
                return flat.contains(me) || flat.contains(shortMe);
            }
            if (Perms.BATTERY.equals(kind)) {
                if (Build.VERSION.SDK_INT < 23) return true;
                PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
                return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
            }
            if (Perms.INSTALL.equals(kind)) {
                if (Build.VERSION.SDK_INT < 26) return true;
                return c.getPackageManager().canRequestPackageInstalls();
            }
        } catch (Throwable t) {
            // an unreadable answer is not a granted permission
            return false;
        }
        return false;
    }

    /** A short local time, for "last verified at". */
    static String stamp(long now) {
        try {
            return new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.US).format(new java.util.Date(now));
        } catch (Throwable t) {
            return "";
        }
    }

    private static boolean runtime(Context c, String permission) {
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    /** The three-state answer, and the record of this check is kept so a revocation can be recognised. */
    public static int state(Context c, String kind) {
        boolean now = grantedNow(c, kind);
        Boolean before = null;
        try {
            android.content.SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (sp.contains(LAST_SEEN + kind)) before = Boolean.valueOf(sp.getBoolean(LAST_SEEN + kind, false));
        } catch (Throwable ignored) { }
        int st = Perms.state(now, before);
        try {
            android.content.SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            sp.edit().putBoolean(LAST_SEEN + kind, now)
                    .putString(LAST_AT + kind, stamp(System.currentTimeMillis()))
                    .commit();
        } catch (Throwable ignored) { }
        if (st != Perms.GRANTED) SafeLog.add("PERM", kind, Perms.code(st));
        return st;
    }

    /** The states of everything one action needs, so a flow can check before it starts rather than after. */
    public static java.util.Map<String, Integer> statesFor(Context c, String[] kinds) {
        java.util.Map<String, Integer> m = new java.util.HashMap<String, Integer>();
        if (kinds == null) return m;
        for (int i = 0; i < kinds.length; i++) m.put(kinds[i], Integer.valueOf(state(c, kinds[i])));
        return m;
    }

    /** The pre-flight for one action: the missing permissions, in his words, or an empty list. */
    public static java.util.List<String> missing(Context c, String action) {
        String[] needs;
        if ("call".equals(action)) needs = new String[]{Perms.CALL, Perms.CONTACTS};
        else if ("send".equals(action)) needs = new String[]{Perms.CONTACTS};
        else if ("status".equals(action)) needs = new String[]{Perms.ACCESSIBILITY};
        else if ("listen".equals(action)) needs = new String[]{Perms.MIC, Perms.NOTIFICATIONS};
        else if ("update".equals(action)) needs = new String[]{Perms.INSTALL};
        else needs = new String[0];
        return Perms.missingFor(action, statesFor(c, needs));
    }

    /** When this permission was last verified, for the self-check screen. */
    public static String lastVerified(Context c, String kind) {
        try {
            return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(LAST_AT + kind, "");
        } catch (Throwable t) {
            return "";
        }
    }

    /** The one press that opens the right settings screen for this permission. */
    public static void fix(Context c, String kind) {
        if (c == null || kind == null) return;
        try {
            Intent i = null;
            if (Perms.ACCESSIBILITY.equals(kind)) i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            else if (Perms.OVERLAY.equals(kind)) i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + c.getPackageName()));
            else if (Perms.WRITE_SETTINGS.equals(kind)) i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:" + c.getPackageName()));
            else if (Perms.NOTIFICATIONS.equals(kind)) i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName());
            else if (Perms.BATTERY.equals(kind)) i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            else if (Perms.INSTALL.equals(kind)) i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + c.getPackageName()));
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
            }
        } catch (Throwable t) {
            SafeLog.add("PERM", kind, "NO_SCREEN");
        }
    }
}
