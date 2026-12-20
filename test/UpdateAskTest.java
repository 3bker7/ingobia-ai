import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.UpdateAsk;

/**
 * A question about the update is answered, not met with silence.
 *
 * <p>Owner's seventh set (20 December): «امتى التحديث الجديد»، «فيه تحديث جديد»، «التحديث فين» all reached no command
 * and the app said nothing - and silence is the worst answer it can give. Since 7.83 it checks nothing in the
 * background, which is what he asked for, so the answer is where the answer is: the card in the app, its size, and
 * that nothing downloads without his press.
 */
public class UpdateAskTest {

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

        String[] about = {"امتى التحديث الجديد", "فيه تحديث جديد", "التحديث فين", "عايز أعرف حاجة عن التحديث"};
        for (String s : about) {
            String got = ShippedPath.act(s, true, true, new String[1]);
            t("SAY".equals(got), "«" + s + "» is answered: " + got);
            t(ShippedPath.detail(s).indexOf("كارت التحديث") >= 0, "and the answer says where it is: " + ShippedPath.detail(s));
        }
        t(!UpdateAsk.is("افتح واتساب"), "opening an app is not this question");
        t(!UpdateAsk.is("حدّث واتساب"), "updating an app he named is not this question either");
        t(UpdateAsk.LINE.indexOf("مش بينزّل غير لما تدوس") >= 0, "the line keeps his rule: nothing downloads without a press");

        System.out.println(bad == 0 ? "UpdateAskTest: PASS" : "UpdateAskTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
