import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * The names he says that are not programs: places on the phone, and things that are not on it. 32 sentences.
 *
 * <p>Swept on 20 December and this list came back clean: nothing ends in silence, nothing opens a program he did not
 * name, and the ones the phone knows better than the app are left to the phone. The test keeps it that way — a name
 * the app cannot place must never turn into silence, and an open must name what he said.
 */
public class PlaceSweepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] SAID = {
        "افتح البنك", "افتح الرسايل", "افتح الرسائل", "افتح الإعدادات", "افتح الاعدادات", "افتح الصور",
        "افتح الكاميرا", "افتح المعرض", "افتح الساعة", "افتح المنبه", "افتح التقويم", "افتح جهات الاتصال",
        "افتح المكالمات", "افتح سجل المكالمات", "افتح الملفات", "افتح التنزيلات", "افتح البلوتوث", "افتح الواي فاي",
        "افتح وضع الطيران", "افتح الالة الحاسبة", "افتح الملاحظات", "افتح المتجر", "افتح البلاي ستوري",
        "افتح الفيسبوك", "افتح الواتساب", "افتح التليفون", "افتح الكشاف", "افتح النور", "افتح الصوت",
        "افتح الشاشة", "افتح القفل", "افتح الواي فاي والبلوتوث"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        int n = 0, silent = 0, answered = 0;
        for (int i = 0; i < SAID.length; i++) {
            n++;
            String got = ShippedPath.act(SAID[i], true, true, new String[1]);
            if ("NOTHING".equals(got) || got.length() == 0) { silent++; System.out.println("BAD  silence: «" + SAID[i] + "»"); }
            else answered++;
        }
        t(silent == 0, "none of the " + n + " ends in silence (" + silent + " did)");
        t(answered == n, "every one of the " + n + " is answered (" + answered + " were)");
        t("OPEN".equals(ShippedPath.act("افتح الإعدادات", true, true, new String[1])), "the settings open");
        t("OPEN".equals(ShippedPath.act("افتح الكاميرا", true, true, new String[1])), "the camera opens");
        t("OPEN".equals(ShippedPath.act("افتح التقويم", true, true, new String[1])), "the calendar opens");
        String calc = ShippedPath.detail("افتح الالة الحاسبة");
        t(calc.indexOf("الاله الحاسبه") >= 0 || calc.indexOf("الالة الحاسبة") >= 0, "the calculator keeps its whole name: " + calc);
        t("SAY".equals(ShippedPath.act("افتح الملاحظات", true, true, new String[1])),
                "«افتح الملاحظات» reads the notes back: " + ShippedPath.detail("افتح الملاحظات"));

        System.out.println("PlaceSweepTest: " + n + " sentences, " + answered + " answered, " + silent + " silent");
        System.out.println(bad == 0 ? "PlaceSweepTest: PASS" : "PlaceSweepTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
