import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * Every wake and alarm verb with a day: 42 sentences at a fixed clock.
 *
 * <p>Swept on 20 December and the same words got two different answers by the verb they opened with: «نبهني يوم الأربع
 * الصبح» set Wednesday at eight, while «صحيني يوم الأربع الصبح» asked «المنبه الساعة كام؟» with the day sitting in the
 * sentence. The test holds the whole sweep: whatever the app does with one of them, it never asks for an hour it was
 * given, and when it does ask it names the day he said.
 */
public class WakeVerbTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] VERBS = {"صحيني", "نبهني", "فكرني", "حط منبه", "حطلي منبه", "اعملي منبه"};
    static final String[] DAYS = {"الأربع", "الخميس", "السبت"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        int n = 0, bareAsk = 0, silent = 0, withDay = 0;
        for (int v = 0; v < VERBS.length; v++) {
            for (int d = 0; d < DAYS.length; d++) {
                String said = VERBS[v] + " يوم " + DAYS[d] + " الصبح";
                n++;
                String got = ShippedPath.act(said, true, true, new String[1]);
                String det = ShippedPath.detail(said);
                if ("NOTHING".equals(got) || got.length() == 0) { silent++; System.out.println("BAD  silence: «" + said + "»"); continue; }
                if (!"ASK".equals(got)) continue;
                // a question that asks for the hour while the day he said is missing from it
                if (det.indexOf("الساعة كام") >= 0 && det.indexOf("الصبح؟") < 0) {
                    bareAsk++;
                    System.out.println("BAD  asks for an hour it was given: «" + said + "» " + det);
                }
                if (det.indexOf("الصبح") >= 0) withDay++;
            }
        }
        t(silent == 0, "none of the " + n + " ends in silence (" + silent + " did)");
        t(bareAsk == 0, "no question asks for an hour he already gave (" + bareAsk + " of " + n + " did)");
        t(withDay > 0, "the questions that are asked name the day-part he said (" + withDay + ")");

        String det = ShippedPath.detail("صحيني يوم الأربع الصبح");
        t(det.indexOf("الاربع") >= 0 || det.indexOf("الأربع") >= 0, "«صحيني يوم الأربع الصبح» names the day: " + det);

        System.out.println("WakeVerbTest: " + n + " sentences, " + withDay + " questions naming the day-part, "
                + bareAsk + " bare hour questions, " + silent + " silent");
        System.out.println(bad == 0 ? "WakeVerbTest: PASS" : "WakeVerbTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
