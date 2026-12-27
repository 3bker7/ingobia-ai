import ai.ingobia.voice.MicSay;

/**
 * The microphone screen: why, what happens if he says no, and the one way back.
 *
 * <p>main, 26 December: «شاشة واحدة تشرح ليه محتاجينه وإيه اللي بيحصل لو رفض، وزر يفتح الإعدادات». The rule worth a test
 * is the last one: when the system will not ask again, pressing must go to the settings page, because a button that
 * asks a question the phone refuses to show does nothing at all.
 */
public class MicSayTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        t(MicSay.REFUSED.equals("من غير المايك مش هسمعك — تقدر تشغله من الإعدادات في أي وقت"),
                "the refusal sentence says the cost and the way back - got «" + MicSay.REFUSED + "»");
        t(MicSay.WHY.contains("أسمعك"), "the why names the microphone, not a permission name");
        t(MicSay.BUTTON.equals("افتح الإعدادات"), "the button says where it goes");
        t(MicSay.line(true).equals(MicSay.ON), "granted reads as working, not as done");
        t(MicSay.line(false).equals(MicSay.REFUSED), "refused reads as the refusal sentence");
        t(!MicSay.line(false).contains("إذن"), "no permission jargon in what he reads");
        t(MicSay.settingsOnly(false, false), "refused and the system will not ask: settings only");
        t(!MicSay.settingsOnly(false, true), "refused but the system will still ask: ask again");
        t(!MicSay.settingsOnly(true, false), "granted: nothing to open");
        t(MicSay.settingsLine().contains(MicSay.REFUSED) && MicSay.settingsLine().contains(MicSay.BUTTON),
                "the settings line says the cost and the button in one sentence");

        System.out.println(bad == 0 ? "PASS MicSayTest" : "FAIL MicSayTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
