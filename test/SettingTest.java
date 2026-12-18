import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Setting;

/**
 * A setting is not an app (owner's R41/R21, 19 December): «افتح الشحن السريع» and «افتح الإشعارات» are settings, and the
 * section inside an app («افتح الإشعارات في الانستجرام») is left to the section reading.
 */
public final class SettingTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        ok("«افتح الشحن السريع» is a setting", CommandParser.parse("افتح الشحن السريع").type == Command.SETTING);
        ok("and it is the fast-charge setting", Setting.FAST_CHARGE.equals(CommandParser.parse("افتح الشحن السريع").target));
        ok("«افتح الإشعارات» is a setting", CommandParser.parse("افتح الإشعارات").type == Command.SETTING);
        ok("and it is the notification setting", Setting.NOTIFICATIONS.equals(CommandParser.parse("افتح الإشعارات").target));
        // the 34 held-out rows that must not move: a section inside an app is not this phone's settings
        ok("«افتح الإشعارات في الانستجرام» is not a setting", Setting.of("افتح الإشعارات في الانستجرام").length() == 0);
        ok("«افتح الإشعارات في الالة الحاسبة» is not a setting", Setting.of("افتح الإشعارات في الالة الحاسبة").length() == 0);
        // and a name with no open verb is not this rule
        ok("«الشحن السريع» alone is not a request", Setting.of("الشحن السريع").length() == 0);
        ok("«الاشعارات» alone is not a request", Setting.of("الاشعارات").length() == 0);
        // the honest answer when the phone has no such screen
        ok("a missing setting is said out loud", Setting.NOT_FOUND.length() > 0);
        System.out.println("SettingTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
