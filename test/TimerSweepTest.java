import ai.ingobia.voice.Clock;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * The timer and the counter: set it, stop it, resume it, ask what is left. 27 sentences.
 *
 * <p>Swept on 20 December. Setting one worked and «مؤقت ساعة» and «مؤقت دقيقة» did not (a bare unit with no number was
 * not a length), and every other shape was answered «يعني الساعة كام تقريبًا؟» or sent to the alarm list. The test
 * holds both halves: a length he says is read, and a timer the app cannot stop or measure is said so plainly.
 */
public class TimerSweepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] SET = {"حطلي مؤقت ١٠ دقايق", "حط مؤقت ١٠ دقايق", "اعمل مؤقت ٥ دقايق", "مؤقت ٣ دقايق",
            "عد تنازلي ٤ دقايق", "حطلي مؤقت ساعة", "حطلي مؤقت نص ساعة", "حطلي مؤقت دقيقة", "حطلي مؤقت ٩٠ دقيقة",
            "حطلي عدّاد ٥ دقايق"};
    static final String[] STOP = {"اقفل المؤقت", "وقف المؤقت", "الغي المؤقت", "بطل المؤقت", "شيل المؤقت",
            "كمّل المؤقت", "ارجع المؤقت", "شغل المؤقت تاني", "وقف العدّاد", "كمّل العدّاد"};
    static final String[] LEFT = {"باقي كام على المؤقت", "فاضل كام في المؤقت", "المؤقت وصل فين", "باقي كام على العدّاد"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        int setOk = 0, silent = 0, timeAsk = 0;
        for (int i = 0; i < SET.length; i++) {
            String got = ShippedPath.act(SET[i], true, true, new String[1]);
            if ("TIMER".equals(got) && Clock.duration(SET[i]) > 0) setOk++;
            else System.out.println("BAD  a length not read: «" + SET[i] + "» " + got + " " + ShippedPath.detail(SET[i]));
        }
        t(setOk == SET.length, "every length he says is read (" + setOk + " of " + SET.length + ")");

        int stopOk = 0;
        for (int i = 0; i < STOP.length; i++) {
            String got = ShippedPath.act(STOP[i], true, true, new String[1]);
            String d = ShippedPath.detail(STOP[i]);
            if ("CANNOT".equals(got) && d.indexOf("مش بعرف") >= 0) stopOk++;
            else System.out.println("BAD  a timer stop is not said plainly: «" + STOP[i] + "» " + got + " " + d);
        }
        t(stopOk == STOP.length, "every stop or resume is answered plainly (" + stopOk + " of " + STOP.length + ")");

        int leftOk = 0;
        for (int i = 0; i < LEFT.length; i++) {
            String got = ShippedPath.act(LEFT[i], true, true, new String[1]);
            String d = ShippedPath.detail(LEFT[i]);
            if ("CANNOT".equals(got) && d.indexOf("الباقي") >= 0) leftOk++;
            else System.out.println("BAD  the remaining time is not answered: «" + LEFT[i] + "» " + got + " " + d);
        }
        t(leftOk == LEFT.length, "the remaining time is answered (" + leftOk + " of " + LEFT.length + ")");

        // a timer rings once: the app has no repeating timer
        t(ShippedPath.detail("حطلي مؤقت ١٠ دقايق").indexOf("every=no") >= 0,
                "a timer is not reported as repeating: " + ShippedPath.detail("حطلي مؤقت ١٠ دقايق"));

        System.out.println("TimerSweepTest: " + SET.length + " set, " + STOP.length + " stop, " + LEFT.length
                + " left; " + setOk + " lengths read, " + stopOk + " stops answered, " + leftOk + " left answered");
        System.out.println(bad == 0 ? "TimerSweepTest: PASS" : "TimerSweepTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
