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

    /** «2027-01-31T09:00» in the phone's own zone, for the month-length rows. */
    static long instant(String iso) throws Exception {
        return new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm").parse(iso).getTime();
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

        // A DAY THE MONTH DOES NOT HAVE IS ITS LAST DAY, NOT THE NEXT MONTH'S THIRD (found 25 December, sweeping the
        // repeat axis): «فكرني كل شهر يوم ٣١» said on 31 January was set for 3 March - February has no 31st and the
        // calendar rolled the overflow into March. Main's calendar rule (22 December): the day is clamped to the
        // month's last day. The month he is IN still asks, which is the 24 December rule and is checked above.
        long jan31 = instant("2027-01-31T09:00");
        long feb28 = instant("2027-02-28T09:00");
        ai.ingobia.voice.When.Out r31 = ai.ingobia.voice.When.resolve("فكرني كل شهر يوم ٣١ الساعة ٩ الصبح", jan31);
        t(r31.at == feb28, "«كل شهر يوم ٣١» from 31 January is 28 February, not 3 March: "
                + (r31.at > 0 ? f.format(new java.util.Date(r31.at)) : r31.why));
        ai.ingobia.voice.When.Out r30 = ai.ingobia.voice.When.resolve("فكرني كل شهر يوم ٣٠ الساعة ٩ الصبح", jan31);
        t(r30.at == feb28, "«كل شهر يوم ٣٠» from 31 January is 28 February too: "
                + (r30.at > 0 ? f.format(new java.util.Date(r30.at)) : r30.why));
        ai.ingobia.voice.When.Out rApr = ai.ingobia.voice.When.resolve("فكرني كل شهر يوم ٣١ الساعة ٩ الصبح", instant("2027-03-31T09:00"));
        t(rApr.at == instant("2027-04-30T09:00"), "and from 31 March it is 30 April: "
                + (rApr.at > 0 ? f.format(new java.util.Date(rApr.at)) : rApr.why));
        ai.ingobia.voice.When.Out feb29 = ai.ingobia.voice.When.resolve("فكرني يوم ٢٩ الساعة ٩ الصبح", instant("2027-02-01T09:00"));
        t(!feb29.ok(), "a day this month does not have still asks: " + feb29.why);

        // THE DAY HE NAMED IS KEPT ACROSS THE SERIES (main, 25 December): each fire is counted from the anchor, so a
        // short month cannot move the day for ever. 31 January, 28 February, 31 March, 30 April, 31 May.
        long chain = instant("2027-01-31T09:00");
        String[] wantChain = {"2027-02-28 09:00", "2027-03-31 09:00", "2027-04-30 09:00", "2027-05-31 09:00",
                "2027-06-30 09:00"};
        long step = chain;
        for (int i = 0; i < wantChain.length; i++) {
            step = ai.ingobia.voice.Every.next(step, "M:1", 31);
            String got = f.format(new java.util.Date(step));
            t(wantChain[i].equals(got), "a monthly 31st, fire " + (i + 1) + ": " + got + " (wanted " + wantChain[i] + ")");
        }
        // a leap year has its own February
        long leap = instant("2028-01-31T09:00");
        long feb = ai.ingobia.voice.Every.next(leap, "M:1", 31);
        long mar = ai.ingobia.voice.Every.next(feb, "M:1", 31);
        t("2028-02-29 09:00".equals(f.format(new java.util.Date(feb))), "31 January 2028 is 29 February: "
                + f.format(new java.util.Date(feb)));
        t("2028-03-31 09:00".equals(f.format(new java.util.Date(mar))), "and then back to the 31st: "
                + f.format(new java.util.Date(mar)));
        // short, then long, then short, on the 30th
        long s1 = ai.ingobia.voice.Every.next(instant("2027-02-28T09:00"), "M:1", 30);
        long s2 = ai.ingobia.voice.Every.next(s1, "M:1", 30);
        t("2027-03-30 09:00".equals(f.format(new java.util.Date(s1))), "a 30th comes back in March: "
                + f.format(new java.util.Date(s1)));
        t("2027-04-30 09:00".equals(f.format(new java.util.Date(s2))), "and April has a 30th too: "
                + f.format(new java.util.Date(s2)));

        // the saved reminder carries the anchor, and an old saved line gets the day of its next fire - nothing already
        // saved is broken and nothing is moved to a day he never said
        ai.ingobia.voice.Reminders.decode("1798261200000\tالكهربا\tM:1\told-id\n");
        ai.ingobia.voice.Reminders.Item oldItem = ai.ingobia.voice.Reminders.list().get(0);
        t(oldItem.anchor == 26, "an old saved reminder takes the day of its next fire: " + oldItem.anchor);
        ai.ingobia.voice.Reminders.decode("1798261200000\tالكهربا\tM:1\tnew-id\t31\n");
        ai.ingobia.voice.Reminders.Item kept = ai.ingobia.voice.Reminders.list().get(0);
        t(kept.anchor == 31, "and the saved anchor is read back: " + kept.anchor);
        t(ai.ingobia.voice.Reminders.encode().indexOf("\t31") > 0, "and written back: " + ai.ingobia.voice.Reminders.encode());
        ai.ingobia.voice.Reminders.decode("");

        System.out.println(bad == 0 ? "DayOfMonthTest: PASS" : "DayOfMonthTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
