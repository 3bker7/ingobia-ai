package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Permissions as a rule, not as a patch: three states, an authoritative check per permission, and a sentence
 * and a fix for each state.
 *
 * The complaint is precise: the app sometimes believes it holds a permission that it does not, or the reverse.
 * Two causes produce that, and both are closed here.
 *
 *   1. A cached boolean. Every permission is read from the system at the moment it matters. The list of what
 *      that read is, per permission, is in `what()` and it is asserted by a test, because a comment is not a
 *      rule.
 *   2. Only two states. Granted and denied are not enough: ColorOS turns the accessibility service off after an
 *      update, and a permission can be withdrawn while the app is in the background. So the third state,
 *      REVOKED_SINCE_LAST_CHECK, is the one that says "it was there when I last acted, and it is not there now",
 *      which is exactly the case he is describing, and it gets its own sentence and its own fix.
 *
 * Nothing here touches Android: it decides, and PermsCheck does the asking.
 */
public final class Perms {

    // what the app depends on
    public static final String MIC = "mic";
    public static final String CONTACTS = "contacts";
    public static final String CALL = "call";
    public static final String PHONE_STATE = "phone_state";
    public static final String CALL_LOG = "call_log";
    public static final String NOTIFICATIONS = "notifications";
    public static final String OVERLAY = "overlay";
    public static final String WRITE_SETTINGS = "write_settings";
    public static final String ACCESSIBILITY = "accessibility";
    public static final String BATTERY = "battery";
    public static final String INSTALL = "install";

    public static final String[] ALL = {MIC, CONTACTS, CALL, PHONE_STATE, CALL_LOG, NOTIFICATIONS,
            OVERLAY, WRITE_SETTINGS, ACCESSIBILITY, BATTERY, INSTALL};

    // the three states
    public static final int GRANTED = 0;
    public static final int DENIED = 1;
    public static final int REVOKED_SINCE_LAST_CHECK = 2;

    private Perms() { }

    /** The authoritative check for each permission: what the app must ask, and never remember instead. */
    public static String what(String kind) {
        if (MIC.equals(kind) || CONTACTS.equals(kind) || CALL.equals(kind)
                || PHONE_STATE.equals(kind) || CALL_LOG.equals(kind)) {
            return "Context.checkSelfPermission";
        }
        if (NOTIFICATIONS.equals(kind)) return "NotificationManagerCompat.areNotificationsEnabled";
        if (OVERLAY.equals(kind)) return "Settings.canDrawOverlays";
        if (WRITE_SETTINGS.equals(kind)) return "Settings.System.canWrite";
        if (ACCESSIBILITY.equals(kind)) return "Settings.Secure ENABLED_ACCESSIBILITY_SERVICES holds this service";
        if (BATTERY.equals(kind)) return "PowerManager.isIgnoringBatteryOptimizations";
        if (INSTALL.equals(kind)) return "PackageManager.canRequestPackageInstalls";
        return "";
    }

    /** What it is for, said to him, in one line, before the work rather than after it fails. */
    public static String why(String kind) {
        if (MIC.equals(kind)) return "عشان يسمعك";
        if (CONTACTS.equals(kind)) return "عشان يعرف مين محمود ولمين يبعت";
        if (CALL.equals(kind)) return "عشان يتصل لوحده بعد ما توافق";
        if (PHONE_STATE.equals(kind)) return "عشان يقولك مين بيتصل";
        if (CALL_LOG.equals(kind)) return "عشان يقولك آخر حد كلمك";
        if (NOTIFICATIONS.equals(kind)) return "عشان تشوف اللي بيعمله وتوقف السماع بضغطة";
        if (OVERLAY.equals(kind)) return "عشان الزرار العايم";
        if (WRITE_SETTINGS.equals(kind)) return "عشان يغيّر إعداد محتاج كتابة";
        if (ACCESSIBILITY.equals(kind)) return "عشان ينشر الحالة ويقرا الشاشة اللي انت واقف عليها";
        if (BATTERY.equals(kind)) return "عشان النظام ما يقفلوش وهو شغال";
        if (INSTALL.equals(kind)) return "عشان يحدّث نفسه من جوه";
        return "";
    }

    /**
     * The state, from the live answer and from what the app recorded the last time it acted.
     *
     * @param grantedNow what the authoritative check says right now
     * @param grantedBefore what the app recorded the last time this permission mattered, or null if never
     */
    public static int state(boolean grantedNow, Boolean grantedBefore) {
        if (grantedNow) return GRANTED;
        if (grantedBefore != null && grantedBefore.booleanValue()) return REVOKED_SINCE_LAST_CHECK;
        return DENIED;
    }

    /** He is told what happened and what to do about it, in his words, and the two are never the same sentence. */
    public static String said(String kind, int state) {
        String what = why(kind);
        if (state == GRANTED) return "";
        if (state == REVOKED_SINCE_LAST_CHECK) {
            return "الإذن اللي كان شغال اتقفل — " + what + ". دوس الزرار وافتحه تاني";
        }
        return "محتاج إذن: " + what + ". دوس الزرار وافتحه";
    }

    /** The one press. Its label is the permission's own words, so he knows what he is about to allow. */
    public static String fixLabel(String kind) {
        if (MIC.equals(kind)) return "افتح إذن المايك";
        if (CONTACTS.equals(kind)) return "افتح إذن جهات الاتصال";
        if (CALL.equals(kind)) return "افتح إذن الاتصال";
        if (PHONE_STATE.equals(kind)) return "افتح إذن حالة التليفون";
        if (CALL_LOG.equals(kind)) return "افتح إذن سجل المكالمات";
        if (NOTIFICATIONS.equals(kind)) return "افتح إذن الإشعارات";
        if (OVERLAY.equals(kind)) return "افتح إذن الظهور فوق البرامج";
        if (WRITE_SETTINGS.equals(kind)) return "افتح إذن تعديل الإعدادات";
        if (ACCESSIBILITY.equals(kind)) return "افتح خدمة الوصول";
        if (BATTERY.equals(kind)) return "افتح إعفاء البطارية";
        if (INSTALL.equals(kind)) return "افتح إذن تثبيت التحديثات";
        return "افتح الإذن";
    }

    /** One token for the machine log: never a sentence, never a name. */
    public static String code(int state) {
        if (state == GRANTED) return "granted";
        if (state == REVOKED_SINCE_LAST_CHECK) return "revoked";
        return "denied";
    }

    /**
     * The pre-flight answer: what is missing before this action may start, or an empty list when nothing is.
     * A flow that runs into a permission wall and reports a generic failure is what this replaces.
     */
    public static List<String> missingFor(String action, java.util.Map<String, Integer> states) {
        List<String> missing = new ArrayList<String>();
        if (states == null) return missing;
        String[] needs;
        if ("call".equals(action)) needs = new String[]{CALL, CONTACTS};
        else if ("send".equals(action)) needs = new String[]{CONTACTS};
        else if ("status".equals(action)) needs = new String[]{ACCESSIBILITY};
        else if ("listen".equals(action)) needs = new String[]{MIC, NOTIFICATIONS};
        else if ("update".equals(action)) needs = new String[]{INSTALL};
        else needs = new String[0];
        for (int i = 0; i < needs.length; i++) {
            Integer s = states.get(needs[i]);
            if (s == null || s.intValue() != GRANTED) missing.add(needs[i]);
        }
        return missing;
    }

    /** The line the self-check screen shows for one permission: state, when it was last verified. */
    public static String line(String kind, int state, String lastVerified) {
        String mark = state == GRANTED ? "✓" : state == REVOKED_SINCE_LAST_CHECK ? "!" : "✗";
        String when = lastVerified == null || lastVerified.length() == 0 ? "لسه ماتأكدتش" : "آخر تأكيد " + lastVerified;
        return mark + " " + why(kind) + " · " + when;
    }
}
