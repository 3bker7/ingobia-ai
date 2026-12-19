import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.LockNow;

/**
 * «اقفل الشاشة» (owner's decision, 19 December): the power button said out loud, and never a lock setting. The words are
 * narrow, a lock setting is refused by name, and a missing permission is a sentence with where to turn it on - not a
 * dialog the app opens by itself.
 */
public final class LockTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        ok("«اقفل الشاشة» locks", CommandParser.parse("اقفل الشاشة").type == Command.LOCK);
        ok("«اقفل التليفون» too", CommandParser.parse("اقفل التليفون").type == Command.LOCK);
        ok("«اقفل الجهاز» too", CommandParser.parse("اقفل الجهاز").type == Command.LOCK);
        ok("«اقفل الموبايل» too", CommandParser.parse("اقفل الموبايل").type == Command.LOCK);
        // a bare «اقفل» is not this: it closes an app or cancels a reminder
        ok("a bare «اقفل» is not the lock", !LockNow.asks("اقفل"));
        ok("«اقفل التطبيق» is not the lock", !LockNow.asks("اقفل التطبيق"));
        ok("«اقفل التذكير» is not the lock", !LockNow.asks("اقفل التذكير"));
        // a lock setting is refused, not performed
        ok("«اقفل الشاشة بالبصمة» is a setting", LockNow.touchesSettings("اقفل الشاشة بالبصمة"));
        ok("«غير رمز القفل» is a setting", LockNow.touchesSettings("غير رمز القفل"));
        ok("«خلي مهلة القفل دقيقة» is a setting", LockNow.touchesSettings("خلي مهلة القفل دقيقة"));
        Command setting = CommandParser.parse("اقفل الشاشة بالبصمة");
        ok("and the app answers it with the refusal, not the lock",
                setting.type == Command.LOCK && LockNow.NOT_SETTINGS.equals(setting.text));
        // the three answers are sentences he can hear
        ok("a missing permission is explained in one sentence", LockNow.NEEDS_ADMIN.length() > 0);
        // owner's order, 19 December: the same breath says it is optional, where to take it back, and that it has to be
        // taken back before the app can be uninstalled
        ok("and it says the permission is optional", LockNow.ADMIN_NOTE.contains("اختياري"));
        ok("and where it is taken back", LockNow.ADMIN_NOTE.contains("مديري الجهاز"));
        ok("and that it must come off before the app is removed", LockNow.ADMIN_NOTE.contains("قبل ما تشيل التطبيق"));
        ok("a refusal is said out loud", LockNow.CANNOT.length() > 0);
        ok("a lock that happened is said", LockNow.LOCKED.length() > 0);
        System.out.println("LockTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
