import ai.ingobia.voice.Clock;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * Every wake and alarm verb with a day and with a part of the day: the owner's rule of 20 December.
 *
 * <p>He said the same words and got two answers: «نبهني يوم الأربع الصبح» set Wednesday at eight, and «صحيني يوم الأربع
 * الصبح» asked «المنبه الساعة كام؟». The cause was the corrector, which rewrote «الأربع» as «الا ربع» — a time it knows —
 * so the day disappeared before anything read it. The rule now: a day plus a part of the day sets it, whatever the verb;
 * a day on its own still asks the hour.
 */
public class WakeVerbTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] VERBS = {"صحيني", "نبهني", "حط منبه", "حطلي منبه", "اعملي منبه"};
    static final String[] DAYS = {"الأربع", "الخميس", "السبت", "الاتنين", "التلات", "الجمعة", "الحد"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        long now = java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
        ShippedPath.fixNow(now);
        KnownApps.load("assets/apps.tsv");

        int n = 0, asked = 0, silent = 0, set = 0;
        for (int v = 0; v < VERBS.length; v++) {
            for (int d = 0; d < DAYS.length; d++) {
                String said = VERBS[v] + " يوم " + DAYS[d] + " الصبح";
                n++;
                String got = ShippedPath.act(said, true, true, new String[1]);
                if ("NOTHING".equals(got) || got.length() == 0) { silent++; System.out.println("BAD  silence: «" + said + "»"); }
                else if ("ASK".equals(got)) { asked++; System.out.println("BAD  asked for a time it was given: «" + said + "» " + ShippedPath.detail(said)); }
                else {
                    set++;
                    long at = Clock.alarm(said, now).at;
                    java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
                    c.setTimeInMillis(at);
                    if (c.get(java.util.Calendar.HOUR_OF_DAY) != 8 || at <= now) {
                        System.out.println("BAD  not eight in the morning or in the past: «" + said + "» " + ShippedPath.detail(said));
                        bad++;
                    }
                }
            }
        }
        t(silent == 0, "none of the " + n + " ends in silence (" + silent + " did)");
        t(asked == 0, "a day with a part of the day is set, not asked about (" + asked + " of " + n + " asked)");
        t(set == n, "all " + n + " set it (" + set + " did)");

        // every part of the day keeps its own hour: the question was answering «بالليل» with «٨ الصبح»
        // (parent, 20 December), and a time put in his mouth is the defect this whole row is about
        // «العصر» and «المغرب» are prayers as well as parts of the day: they ask the hour instead of keeping 15 and
        // 18 (main's decision, 31 December), and the check for them is right below this loop.
        String[][] parts = {{"الصبح", "8"}, {"الظهر", "12"}, {"بالليل", "21"}};
        int partRows = 0, partBad = 0;
        for (int i = 0; i < parts.length; i++) {
            String said = "صحيني يوم الأربع " + parts[i][0];
            partRows++;
            String got = ShippedPath.act(said, true, true, new String[1]);
            long at = Clock.alarm(said, now).at;
            java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
            c.setTimeInMillis(at);
            String hour = String.valueOf(c.get(java.util.Calendar.HOUR_OF_DAY));
            if (!"ALARM".equals(got) || !parts[i][1].equals(hour)) {
                partBad++;
                System.out.println("BAD  «" + said + "» is " + got + " at " + hour + ", not " + parts[i][1] + ": " + ShippedPath.detail(said));
            }
        }
        t(partBad == 0, "every part of the day keeps its own hour (" + (partRows - partBad) + " of " + partRows + ")");

        // A PRAYER'S HOUR IS ASKED, NOT KEPT (main, 31 December): with a weekday in the sentence too, and the day is
        // in the question he hears.
        String[][] prayer = {{"صحيني يوم الأربع العصر", "العصر عندك كام الاربع؟"},
                {"صحيني يوم الأربع المغرب", "المغرب عندك كام الاربع؟"}};
        for (int i = 0; i < prayer.length; i++) {
            long at = Clock.alarm(prayer[i][0], now).at;
            String say = Clock.alarm(prayer[i][0], now).say;
            t(at == 0 && prayer[i][1].equals(say),
                    "the prayer asks, and the day is in the question: «" + prayer[i][0] + "» → " + say + " (at " + at + ")");
        }

        // main, 31 December: a day he named with no hour is set at eight in the morning and the line says which hour
        // it used - the question was a turn spent on a word the app already has, and one word changes the alarm.
        t(ShippedPath.detail("صحيني الأحد الجاي").startsWith("at="),
                "«صحيني الأحد الجاي» is set at the app's hour: " + ShippedPath.detail("صحيني الأحد الجاي"));

        System.out.println("WakeVerbTest: " + n + " sentences, " + set + " set, " + asked + " asked, " + silent + " silent");
        System.out.println(bad == 0 ? "WakeVerbTest: PASS" : "WakeVerbTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
