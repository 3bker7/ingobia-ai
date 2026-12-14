import ai.ingobia.voice.SettingsSafe;
import ai.ingobia.voice.Utilities;

/**
 * Row 13: the closed list of settings changes, and the three rules around it.
 *
 * <p>The list is the point. A settings surface where the app decides what to touch is worse than one that cannot
 * reach settings at all, so the test asserts the shape rather than a few examples: every allowed change says what
 * it will do before it does it, everything else is refused with a reason, and an id nobody has heard of is refused
 * like any other.
 */
public class SettingsSafeTest {

    static int pass = 0, fail = 0;

    static void ok(boolean c, String label) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    public static void main(String[] a) {
        // the radios and the sound are allowed, and each one says what it will do
        ok(SettingsSafe.allowed(Utilities.WIFI_ON), "wifi on is allowed");
        ok(SettingsSafe.allowed(Utilities.WIFI_OFF), "wifi off is allowed");
        ok(SettingsSafe.allowed(Utilities.BLUETOOTH_ON), "bluetooth on is allowed");
        ok(SettingsSafe.allowed(Utilities.AIRPLANE_ON), "airplane mode is allowed, and it says calls will stop");
        ok(SettingsSafe.confirmLine(Utilities.AIRPLANE_ON).contains("مكالماتك هتقف"),
                "airplane mode warns that calls stop");
        ok(SettingsSafe.allowed(Utilities.DATA_OFF), "mobile data off is allowed");
        ok(SettingsSafe.allowed(Utilities.MUTE), "mute is allowed");

        boolean everyAllowedSpeaks = true;
        for (int i = 0; i < SettingsSafe.ALLOWED.length; i++) {
            String id = SettingsSafe.ALLOWED[i][0];
            String line = SettingsSafe.confirmLine(id);
            if (!SettingsSafe.allowed(id) || line == null || line.trim().length() < 6) everyAllowedSpeaks = false;
            if (SettingsSafe.refusal(id).length() > 0) everyAllowedSpeaks = false;
        }
        ok(everyAllowedSpeaks, "every allowed change has a sentence and is not also refused");
        ok(SettingsSafe.needsConfirm(), "every change needs his press, with no exception");

        // the things that are refused by name
        String[] never = {"ACCOUNTS", "RESET", "DEVELOPER", "PERMISSIONS", "LOCK"};
        boolean allRefused = true;
        for (int i = 0; i < never.length; i++) {
            if (SettingsSafe.allowed(never[i])) allRefused = false;
            if (SettingsSafe.refusal(never[i]).length() == 0) allRefused = false;
        }
        ok(allRefused, "accounts, reset, developer options, permissions and the lock are refused with a reason");
        ok(SettingsSafe.refusal("ACCOUNTS").contains("تخصك"), "and the accounts refusal says why");

        // closed: an id nobody has heard of, an empty id, and a null are all refused
        ok(!SettingsSafe.allowed("SOMETHING_NEW"), "an unknown id is not allowed");
        ok(SettingsSafe.refusal("SOMETHING_NEW").contains("مش في الليستة"), "and it says it is not on the list");
        ok(!SettingsSafe.allowed(""), "an empty id is not allowed");
        ok(!SettingsSafe.allowed(null), "a null id is not allowed");
        ok(SettingsSafe.refusal(null).length() > 0, "and a null is refused in words");

        System.out.println("SettingsSafeTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
