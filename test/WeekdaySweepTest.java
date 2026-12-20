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
        System.out.println(bad == 0 ? "WeekdaySweepTest: PASS" : "WeekdaySweepTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
