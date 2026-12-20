import ai.ingobia.voice.Clock;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * Every weekday with every reminder verb and every shape it is said in: 126 sentences at a fixed clock.
 *
 * <p>Swept on 20 December and one class was wrong: a weekday that is today, with an hour that had already gone, was
 * set for today anyway. «نبهني يوم السبت الصبح» said on Saturday afternoon made an alarm seven hours in the past,
 * which either fires at once or never fires. The test holds the whole sweep: nothing said this way ends in silence,
 * and nothing the app resolves lands in the past.
 */
public class WeekdaySweepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] DAYS = {"الحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة", "السبت"};
    /** The same seven days the way he says them after «كل»: no «ال» on the day. */
    static final String[] BARE = {"حد", "اتنين", "تلات", "أربع", "خميس", "جمعة", "سبت"};
    static final String[] VERBS = {"فكرني", "نبهني", "صحيني"};
    static final String[] FORMS = {"%s يوم %s", "%s %s", "%s يوم %s الجاي", "%s %s الجاي", "%s كل يوم %s",
            "%s يوم %s الصبح"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        long now = java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
        ShippedPath.fixNow(now);
        KnownApps.load("assets/apps.tsv");

        int n = 0, silent = 0, past = 0, resolved = 0;
        for (int f = 0; f < FORMS.length; f++) {
            for (int v = 0; v < VERBS.length; v++) {
                for (int d = 0; d < DAYS.length; d++) {
                    String said = String.format(FORMS[f], VERBS[v], DAYS[d]);
                    n++;
                    String got = ShippedPath.act(said, true, true, new String[1]);
                    if ("NOTHING".equals(got) || got.length() == 0) { silent++; System.out.println("BAD  silence: «" + said + "»"); continue; }
                    if (!"ALARM".equals(got) && !"REMIND".equals(got)) continue;
                    long at = Math.max(Clock.alarm(said, now).at, Clock.reminder(said, now).firesAt);
                    resolved++;
                    if (at <= now) { past++; System.out.println("BAD  in the past: «" + said + "» " + ShippedPath.detail(said)); }
                }
            }
        }
        t(silent == 0, "none of the " + n + " sentences ends in silence (" + silent + " did)");
        t(past == 0, "nothing resolved lands in the past (" + past + " of " + resolved + " resolved moments did)");
        t(resolved > 0, "some of them do resolve, so the check is not passing on an empty set (" + resolved + ")");

        // the row itself: Saturday afternoon, «يوم السبت الصبح» is next Saturday, not seven hours ago
        long sat = Clock.alarm("نبهني يوم السبت الصبح", now).at;
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        t("2026-12-26 08:00".equals(f.format(new java.util.Date(sat))), "Saturday said on Saturday is next Saturday: " + f.format(new java.util.Date(sat)));
        long sun = Clock.alarm("نبهني يوم الحد الصبح", now).at;
        t("2026-12-20 08:00".equals(f.format(new java.util.Date(sun))), "Sunday said on Saturday is tomorrow: " + f.format(new java.util.Date(sun)));

        System.out.println("WeekdaySweepTest: " + n + " sentences, " + resolved + " resolved, " + past
                + " in the past, " + silent + " silent");

        // «كل سبت» has no «ال» on the day, and the repeat reader read it while the date reader did not: the weekly
        // reminder rang on the wrong day (found 20 December, sweeping the weekday × repeat forms). Every day, every
        // verb: the moment it lands on is that day of the week.
        java.util.Calendar cc = java.util.Calendar.getInstance();
        int rep = 0, wrongDay = 0;
        for (int d = 0; d < BARE.length; d++) {
            for (int v = 0; v < VERBS.length; v++) {
                String said = VERBS[v] + " كل " + BARE[d] + " الصبح";
                rep++;
                long at = Math.max(Clock.alarm(said, now).at, Clock.reminder(said, now).firesAt);
                if (at <= 0) { wrongDay++; System.out.println("BAD  no moment: «" + said + "» " + ShippedPath.detail(said)); continue; }
                cc.setTimeInMillis(at);
                if (cc.get(java.util.Calendar.DAY_OF_WEEK) != d + 1) {
                    wrongDay++;
                    System.out.println("BAD  wrong day: «" + said + "» " + ShippedPath.detail(said));
                }
            }
        }
        t(wrongDay == 0, "a day said after «كل» is the day it rings on (" + wrongDay + " of " + rep + " wrong)");

        // a day of the month is a date, not an hour: «كل شهر يوم ٥» was five in the morning tomorrow
        String ask = ShippedPath.detail("فكرني كل شهر يوم ٥");
        t(ask.contains("يوم ٥") && ask.contains("كل شهر"), "a monthly day with no hour keeps the day and the repeat in the question: " + ask);
        long m5 = Clock.reminder("فكرني كل شهر يوم ٥ الساعة ١٠", now).firesAt;
        t("2027-01-05 10:00".equals(f.format(new java.util.Date(m5))), "the fifth of the month at ten is the fifth, not five in the morning: " + f.format(new java.util.Date(m5)));
        long m15 = Clock.reminder("نبهني كل شهر يوم ١٥ الصبح", now).firesAt;
        t("2027-01-15 08:00".equals(f.format(new java.util.Date(m15))), "the fifteenth in the morning is the fifteenth: " + f.format(new java.util.Date(m15)));

        System.out.println(bad == 0 ? "WeekdaySweepTest: PASS" : "WeekdaySweepTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
