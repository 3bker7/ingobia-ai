import ai.ingobia.voice.CloseApp;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * «قفل واتساب»: the home screen and the truth.
 *
 * <p>Android does not let one app close another, so the honest answer is the home screen plus a sentence that says
 * the program is still open in the background (owner's decision, 20 December). A line that said «قفلت واتساب»
 * would be a lie he can check in one press, so the test holds both halves: it takes him home, and it does not
 * claim the program closed.
 */
public class CloseAppTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        t(CloseApp.is("قفل واتساب"), "«قفل واتساب» is a request to close a program");
        t("واتساب".equals(CloseApp.name("قفل واتساب")), "and it names the program: «" + CloseApp.name("قفل واتساب") + "»");
        t(CloseApp.is("اقفل الفيسبوك"), "«اقفل الفيسبوك» too");
        t(!CloseApp.is("اقفل الشاشة"), "«اقفل الشاشة» is the lock, not a program");
        t(!CloseApp.is("اقفل الباب"), "«اقفل الباب» names no program");

        t(CloseApp.LINE.indexOf("لسه مفتوح") >= 0, "the line says the program is still open: «" + CloseApp.LINE + "»");
        t(CloseApp.LINE.indexOf("قفلت") < 0, "and never claims it closed it");

        String got = ShippedPath.act("قفل واتساب", true, true, new String[1]);
        String d = ShippedPath.detail("قفل واتساب");
        t("HOME".equals(got), "the path takes him home rather than refusing: " + got);
        t(d.indexOf("واتساب") >= 0, "and the detail names the program: " + d);

        // a house appliance is not a program, and the list of them lives in one place (Cannot): «اقفل التلاجة» was
        // refused while «اقفل الغسالة» went home, because «الغسالة» was found as an app name (found 21 December on
        // the second held-out set - the same words, two answers)
        t(!CloseApp.is("اقفل الغسالة"), "a house appliance is not a program to close");
        t("CANNOT".equals(ShippedPath.act("اقفل الغسالة", true, true, new String[1])),
                "«اقفل الغسالة» is refused, like «اقفل التلاجة»");
        t("CANNOT".equals(ShippedPath.act("اقفل التلاجة", true, true, new String[1])), "and «اقفل التلاجة» still is");
        t("HOME".equals(ShippedPath.act("اقفل الواتساب", true, true, new String[1])),
                "a real program still takes him home");
        // and a request with the thing left out is answered before any path into an app: «افتح حاجة تانية» opened a
        // place inside an app called «حاجة تانية» while «افتح حاجة» asked
        t("ASK".equals(ShippedPath.act("افتح حاجة تانية", true, true, new String[1])), "«افتح حاجة تانية» asks");

        System.out.println(bad == 0 ? "CloseAppTest: PASS" : "CloseAppTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
