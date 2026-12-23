import ai.ingobia.voice.Clock;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * «يوم ٥» is the fifth of the month, not five o'clock.
 *
 * <p>Found 23 December on his own sentences: «فكرني يوم ٥ أدفع الإيجار» asked «الساعة ٥ الصبح ولا بالليل؟», and
 * «ذكرني يوم ١٥» asked «الساعة ١٥ الصبح ولا بالليل؟» - an hour no clock has. Worse than the question: «فكرني يوم ٥
 * الساعة ٩ الصبح» set tomorrow at nine, twelve days away from the day he named, and said nothing about it.
 *
 * <p>The day-of-month reader already existed for «كل شهر يوم ٥»; it only ran when the sentence also said «شهر». The
 * fix lets «يوم» and a number be a date on its own, and the guards here are the words that keep it from being one:
 * «كل يوم ٥» is every day at five and «بعد يوم ٥» is a length of five days.
 */
public class DayOfMonthTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        long now = java.time.ZonedDateTime.of(2026, 12, 23, 23, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
        ShippedPath.fixNow(now);
        KnownApps.load("assets/apps.tsv");
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US);

        // the day he named is kept, and the only thing asked for is the hour the sentence did not say
        String[] asks = {"فكرني يوم ٥ أدفع الإيجار", "فكرني أدفع فاتورة الميه يوم ٥", "نبهني يوم ٥", "ذكرني يوم ١٥",
                "فكرني يوم 5", "صحيني يوم 20"};
        for (int i = 0; i < asks.length; i++) {
            String d = ShippedPath.detail(asks[i]);
            t(d.startsWith("ask=يوم ") && d.contains("الساعة كام؟"),
                    "«" + asks[i] + "» asks for the hour and keeps the day: " + d);
        }
        // a day of the month is never read as a clock hour: fifteen is not an hour, and neither is twenty
        String d15 = ShippedPath.detail("ذكرني يوم ١٥ أدفع الإيجار");
        t(!d15.contains("الساعة ١٥"), "«يوم ١٥» is not read as the hour fifteen: " + d15);

        // with the hour said, the date is the day he named - not tomorrow
        long at = Clock.reminder("فكرني يوم ٥ الساعة ٩ الصبح", now).firesAt;
        t("2027-01-05 09:00".equals(f.format(new java.util.Date(at))),
                "«فكرني يوم ٥ الساعة ٩ الصبح» rings on the fifth, not tomorrow at nine: " + f.format(new java.util.Date(at)));
        long at30 = Clock.reminder("فكرني يوم 30 الساعة ٨ الصبح", now).firesAt;
        t("2026-12-30 08:00".equals(f.format(new java.util.Date(at30))),
                "a day still ahead in this month is this month's: " + f.format(new java.util.Date(at30)));
        long alarm5 = Clock.reminder("حط منبه يوم 5 الساعة 7 الصبح", now).firesAt;
        t("2027-01-05 07:00".equals(f.format(new java.util.Date(alarm5))),
                "an alarm on the fifth is on the fifth: " + f.format(new java.util.Date(alarm5)));

        // the words before «يوم» decide: «كل يوم ٥» is every day at five, «بعد يوم ٥» is five days away
        String daily = ShippedPath.detail("فكرني كل يوم ٥ الصبح");
        t(daily.contains("every=daily") && daily.contains("05:00"),
                "«كل يوم ٥ الصبح» is every day at five, not the fifth of the month: " + daily);
        String dailyNoPart = ShippedPath.detail("فكرني كل يوم 5");
        t(dailyNoPart.contains("every=daily"), "«كل يوم 5» is still every day: " + dailyNoPart);
        String after = ShippedPath.detail("نبهني بعد يوم ٥");
        t(!after.startsWith("ask=يوم "), "«بعد يوم ٥» is a length, not a date: " + after);

        // the shape that already worked keeps working: the month said out loud
        String monthly = ShippedPath.detail("فكرني كل شهر يوم ٥");
        t(monthly.contains("كل شهر") && monthly.contains("يوم ٥"), "a monthly day keeps its repeat in the question: " + monthly);
        long m5 = Clock.reminder("فكرني كل شهر يوم ٥ الساعة ١٠", now).firesAt;
        t("2027-01-05 10:00".equals(f.format(new java.util.Date(m5))),
                "the fifth of every month at ten is still the fifth: " + f.format(new java.util.Date(m5)));
        // a number said as an hour stays an hour: «الساعة ٥» is five o'clock even next to the word «يوم»
        String clockFirst = ShippedPath.detail("فكرني يوم ٥ في الشهر الساعة ١٠");
        t(!clockFirst.contains("الساعة ١٠ الساعة كام"), "the number after «الساعة» is the hour: " + clockFirst);

        System.out.println(bad == 0 ? "DayOfMonthTest: PASS" : "DayOfMonthTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
