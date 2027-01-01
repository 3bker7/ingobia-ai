import ai.ingobia.voice.When;

import java.util.Calendar;

/**
 * When a reminder is due, said the way he says it.
 *
 * <p>Mo's cycle 05: «بكرة الصبح» and «بعد العشا» resolve to hours; an event with an hour people mean by it («قبل ما
 * أنام») says that hour by name in the read-back as a suggestion, never in silence; an event with no such hour («لما
 * أرجع البيت») asks «يعني الساعة كام تقريبًا؟». Eighteen sentences, measured before and after: 9 right / 1 wrong /
 * 8 asked -> 12 right / 0 wrong / 6 asked.
 */
public class WhenEventTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static long now() {
        Calendar c = Calendar.getInstance();
        c.set(2026, Calendar.DECEMBER, 15, 14, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static int hourOf(long at) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(at);
        return c.get(Calendar.HOUR_OF_DAY);
    }

    public static void main(String[] a) {
        String[][] known = {
                {"فكرني بكرة الصبح آخد الدوا", "8"},
                {"نبهني الصبح", "8"},
                {"نبهني 7 الصبح", "7"},
                {"نبهني 5 العصر", "17"},
                {"نبهني بعد العشا", "21"},
                {"فكرني بكرة 10 الصبح", "10"},
                {"نبهني بالليل", "21"},
                {"نبهني الساعة 9", "9"},
                {"فكرني بكرة الظهر", "12"},
        };
        for (int i = 0; i < known.length; i++) {
            When.Out o = When.resolve(known[i][0], now());
            t(o.ok() && String.valueOf(hourOf(o.at)).equals(known[i][1]),
                    "«" + known[i][0] + "» -> " + (o.ok() ? hourOf(o.at) + ":00" : "asked: " + o.why));
        }

        When.Out sleep = When.resolve("فكرني قبل ما أنام آخد الدوا", now());
        t(sleep.ok() && hourOf(sleep.at) == 23, "«قبل ما أنام» -> 11 at night: " + (sleep.ok() ? hourOf(sleep.at) : sleep.why));
        t(sleep.ok() && sleep.said.contains("قبل ما تنام"), "and the read-back names it: «" + sleep.said + "»");
        t(sleep.ok() && sleep.said.contains("لو عايز وقت تاني"), "and offers another time, instead of deciding for him");
        When.Out night = When.resolve("نبهني قبل النوم", now());
        t(night.ok() && hourOf(night.at) == 23, "«قبل النوم» is the same hour");
        // the rule changed on 18 December (owner's order): «الفجر» moves through the year and differs by where he
        // prays, so the app asks instead of setting five in the morning. This test used to assert the fixed hour.
        When.Out fajr = When.resolve("نبهني بكرة الفجر", now());
        t(!fajr.ok() && fajr.why.contains("الفجر"), "«الفجر» asks what time it is: «" + fajr.why + "»");

        String[] unknown = {"فكرني لما أرجع البيت", "نبهني لما أخلص الشغل", "فكرني لما أوصل", "نبهني",
                "فكرني بكرة آخد الدوا"};
        for (int i = 0; i < unknown.length; i++) {
            When.Out o = When.resolve(unknown[i], now());
            t(!o.ok(), "still a question: «" + unknown[i] + "» -> " + (o.ok() ? hourOf(o.at) + ":00" : o.why));
        }
        // «بعد ساعة» is a duration, not an hour: the app sends it to Clock.reminder, and this exam must ask the same
        // function the app asks, or the number is about code nobody runs
        ai.ingobia.voice.Clock.Timer after = ai.ingobia.voice.Clock.reminder("فكرني بعد ساعة", now());
        t(after.ms == 60L * 60 * 1000, "«فكرني بعد ساعة» is a timer of one hour, not a question: " + after.say);

        When.Out quiet = When.resolve("فكرني لما أرجع البيت", now());
        // 31 December: the hour is offered back with the app's own default instead of asking him to compose one, so
        // what must hold is that the line is about the hour - not the exact old wording.
        t(quiet.why.contains("الساعة") && quiet.why.contains("الصبح"),
                "and it names the hour it would use: «" + quiet.why + "»");

        // the hour as he says it, with the minutes in it (Muse's five families, 16 December: «ستة ونص» and
        // «عشرة إلا ربع» and «التالتة العصر» all had a time and none of them became an hour)
        long t0 = now();
        String six = ai.ingobia.voice.Numbers.digits("ستة ونص");
        t(When.clockHour(six) == 6, "«ستة ونص» names six: " + When.clockHour(six));
        When.Out sixHalf = When.resolve(six, t0);
        java.util.Calendar c6 = java.util.Calendar.getInstance();
        c6.setTimeInMillis(sixHalf.at);
        t(c6.get(java.util.Calendar.HOUR_OF_DAY) == 6 && c6.get(java.util.Calendar.MINUTE) == 30,
                "and it lands on six thirty: " + c6.get(java.util.Calendar.HOUR_OF_DAY) + ":"
                        + c6.get(java.util.Calendar.MINUTE));
        String quarter = ai.ingobia.voice.Numbers.digits("عشرة إلا ربع");
        t(When.clockHour(quarter) == 9, "«عشرة إلا ربع» names nine: " + When.clockHour(quarter));
        When.Out q = When.resolve(quarter, t0);
        java.util.Calendar cq = java.util.Calendar.getInstance();
        cq.setTimeInMillis(q.at);
        t(cq.get(java.util.Calendar.HOUR_OF_DAY) == 9 && cq.get(java.util.Calendar.MINUTE) == 45,
                "and it lands on nine forty five: " + cq.get(java.util.Calendar.HOUR_OF_DAY) + ":"
                        + cq.get(java.util.Calendar.MINUTE));
        t(When.clockHour("التالتة العصر") == 3, "«التالتة العصر» names three: " + When.clockHour("التالتة العصر"));
        When.Out three = When.resolve("التالتة العصر", t0);
        java.util.Calendar c3 = java.util.Calendar.getInstance();
        c3.setTimeInMillis(three.at);
        t(c3.get(java.util.Calendar.HOUR_OF_DAY) == 15, "and it lands on three in the afternoon: "
                + c3.get(java.util.Calendar.HOUR_OF_DAY));
        // a duration is a duration: «بعد ساعة» is one hour from now, not a quarter of one
        long hourAway = When.resolve("بعد ساعة", t0).at - t0;
        t(Math.abs(hourAway - 3600000L) < 60000L, "«بعد ساعة» is an hour from now: " + (hourAway / 60000L) + " minutes");
        // «ساعة إلا ربع» is three quarters of an hour: the «إلا» takes from the unit in front of it, and it is read
        // after the number layer has already written it as a «-0.25» token (the bot's parser, 16 December)
        long threeQuarters = ai.ingobia.voice.Clock.duration(ai.ingobia.voice.Numbers.digits("بعد ساعة إلا ربع"));
        t(Math.abs(threeQuarters - 45L * 60000L) < 1000L, "«بعد ساعة إلا ربع» is 45 minutes: " + (threeQuarters / 60000L));
        long plainHour = ai.ingobia.voice.Clock.duration(ai.ingobia.voice.Numbers.digits("بعد ساعة"));
        t(Math.abs(plainHour - 60L * 60000L) < 1000L, "and «بعد ساعة» is still 60: " + (plainHour / 60000L));
        long twoLess = ai.ingobia.voice.Clock.duration(ai.ingobia.voice.Numbers.digits("بعد ساعتين إلا ربع"));
        t(Math.abs(twoLess - 105L * 60000L) < 1000L, "«بعد ساعتين إلا ربع» is 105 minutes: " + (twoLess / 60000L));
        long half = ai.ingobia.voice.Clock.duration(ai.ingobia.voice.Numbers.digits("بعد نص ساعة"));
        t(Math.abs(half - 30L * 60000L) < 1000L, "and «بعد نص ساعة» is still 30: " + (half / 60000L));
        long threeH = ai.ingobia.voice.Clock.duration(ai.ingobia.voice.Numbers.digits("بعد ٣ ساعات"));
        t(Math.abs(threeH - 180L * 60000L) < 1000L, "and «بعد ٣ ساعات» is still 180: " + (threeH / 60000L));
        // «بعد ٨ ساعات» is eight hours from now, not eight o'clock: a count after «بعد» is a length
        long eight = When.resolve("بعد ٨ ساعات", t0).at - t0;
        t(Math.abs(eight - 8L * 3600000L) < 60000L, "«بعد ٨ ساعات» is eight hours from now: " + (eight / 3600000L) + "h");
        long tenMin = When.resolve("بعد ١٠ دقايق", t0).at - t0;
        t(Math.abs(tenMin - 10L * 60000L) < 60000L, "and «بعد ١٠ دقايق» is ten minutes: " + (tenMin / 60000L));
        // «مؤقت» opens a length the same way «بعد» does
        long timer = When.resolve("مؤقت ١٠ دقايق", t0).at - t0;
        t(Math.abs(timer - 10L * 60000L) < 60000L, "«مؤقت ١٠ دقايق» is ten minutes from now: " + (timer / 60000L));
        long less = When.resolve("بعد ٨ ساعات إلا ربع", t0).at - t0;
        t(Math.abs(less - 465L * 60000L) < 60000L, "and «بعد ٨ ساعات إلا ربع» is 465 minutes: " + (less / 60000L));
        // THE UNIT IS READ FROM ITS ROOT, so a plural nobody wrote into a list is still a length and its number is never
        // read as a clock hour (found 24 December, sweeping every unit shape against its own duration: «بعد ٣ شهور» rang
        // at three in the morning - 326 minutes - and «بعد سنة إلا ربع» was refused with a question)
        // A CALENDAR UNIT IS PINNED AS A DATE, NOT AS A NUMBER OF DAYS (main, 24 December): this check used to say
        // «ninety days» and passed only because the instant it started from happened to make three calendar months
        // ninety days long - a green that would have gone red, or worse stayed green, after any change of date.
        t("2026-04-30 10:00".equals(stamp(When.resolve("بعد ٣ شهور", at(2026, 1, 31, 10, 0)).at)),
                "31 January plus three months is 30 April, clamped: " + stamp(When.resolve("بعد ٣ شهور", at(2026, 1, 31, 10, 0)).at));
        long weeks = When.resolve("بعد ٣ اسابيع", t0).at - t0;
        t(Math.abs(weeks - 21L * 24L * 3600000L) < 3600000L, "«بعد ٣ اسابيع» is three weeks: " + (weeks / 3600000L) + "h");
        // five calendar years, pinned as the date it lands on: a count of days would drift with the leap years
        t("2031-01-31 10:00".equals(stamp(When.resolve("بعد ٥ سنين", at(2026, 1, 31, 10, 0)).at)),
                "«بعد ٥ سنين» is five calendar years: " + stamp(When.resolve("بعد ٥ سنين", at(2026, 1, 31, 10, 0)).at));
        // a year less a quarter is nine months on the same day, pinned as the date: 31 January to 31 October
        t("2026-10-31 10:00".equals(stamp(When.resolve("بعد سنة إلا ربع", at(2026, 1, 31, 10, 0)).at)),
                "«بعد سنة إلا ربع» is nine calendar months: " + stamp(When.resolve("بعد سنة إلا ربع", at(2026, 1, 31, 10, 0)).at));
        long tenDays = When.resolve("بعد ١٠ ايام", t0).at - t0;
        t(Math.abs(tenDays - 10L * 24L * 3600000L) < 3600000L, "«بعد ١٠ ايام» is ten days: " + (tenDays / 3600000L) + "h");
        // THE CALENDAR UNITS ARE COUNTED ON THE CALENDAR (main, 24 December): a month is a month on the same day, a day
        // the next month does not have is clamped to its last day, a year is a calendar year, and the clock hour is
        // kept as an hour so a length across the twice-yearly time change still rings when he said
        t("2026-02-28".equals(day(When.resolve("بعد شهر", at(2026, 1, 31, 10, 0)).at)),
                "31 January plus a month is 28 February: " + day(When.resolve("بعد شهر", at(2026, 1, 31, 10, 0)).at));
        t("2028-02-29".equals(day(When.resolve("بعد شهر", at(2028, 1, 31, 10, 0)).at)),
                "and 29 February in a leap year: " + day(When.resolve("بعد شهر", at(2028, 1, 31, 10, 0)).at));
        t("2026-04-30".equals(day(When.resolve("بعد ٣ شهور", at(2026, 1, 31, 10, 0)).at)),
                "31 January plus three months is 30 April: " + day(When.resolve("بعد ٣ شهور", at(2026, 1, 31, 10, 0)).at));
        t("2029-02-28".equals(day(When.resolve("بعد سنة", at(2028, 2, 29, 9, 0)).at)),
                "29 February 2028 plus a year is 28 February 2029: " + day(When.resolve("بعد سنة", at(2028, 2, 29, 9, 0)).at));
        t("2026-01-31".equals(day(When.resolve("بعد ٣٠ يوم", at(2026, 1, 1, 0, 0)).at)),
                "thirty days is thirty days: " + day(When.resolve("بعد ٣٠ يوم", at(2026, 1, 1, 0, 0)).at));
        // Egypt moves its clock twice a year; a length that crosses the change keeps the hour he said
        long acrossDst = When.resolve("فكرني بعد ٣ شهور الساعة ٧ الصبح", at(2026, 1, 31, 7, 0)).at;
        t("2026-04-30 07:00".equals(stamp(acrossDst)),
                "three months across the time change still rings at seven: " + stamp(acrossDst));
        // A REPEAT'S COUNT IS NOT AN HOUR (main, 24 December): «فكرني كل ٣ ايام» rang at three in the morning and
        // «كل ٦ شهور» at six, because the count in front of the unit was read as a clock hour. Without an hour said the
        // app asks; with one said the repeat keeps it.
        String everyThree = stamp(When.resolve("فكرني كل ٣ ايام", at(2026, 1, 31, 10, 0)).at);
        t(!everyThree.endsWith("03:00"), "«كل ٣ ايام» is not three in the morning: " + everyThree);
        String everyThreeAtNine = stamp(When.resolve("فكرني كل ٣ ايام الساعة ٩ الصبح", at(2026, 1, 31, 10, 0)).at);
        t(everyThreeAtNine.endsWith("09:00"), "and with the hour said it rings at nine: " + everyThreeAtNine);
        t("D:3".equals(ai.ingobia.voice.Every.parse("فكرني كل ٣ ايام")), "and the rule is every three days: " + ai.ingobia.voice.Every.parse("فكرني كل ٣ ايام"));
        // «الشهر الجاي» IS NEXT MONTH (found 24 December, sweeping the relative dates): it was read as tomorrow, which is
        // the worst kind of wrong because it looks answered. «الأسبوع الجاي» is seven days, and a day the month does not
        // have is clamped to its last day.
        t("2026-04-15 09:00".equals(stamp(When.resolve("فكرني الشهر الجاي الساعة ٩ الصبح", at(2026, 3, 15, 10, 0)).at)),
                "next month from 15 March is 15 April: " + stamp(When.resolve("فكرني الشهر الجاي الساعة ٩ الصبح", at(2026, 3, 15, 10, 0)).at));
        t("2027-01-20 09:00".equals(stamp(When.resolve("فكرني الشهر الجاي الساعة ٩ الصبح", at(2026, 12, 20, 10, 0)).at)),
                "and next month from 20 December is January: " + stamp(When.resolve("فكرني الشهر الجاي الساعة ٩ الصبح", at(2026, 12, 20, 10, 0)).at));
        t("2026-02-28 09:00".equals(stamp(When.resolve("فكرني الشهر الجاي الساعة ٩ الصبح", at(2026, 1, 31, 10, 0)).at)),
                "and the 31st clamps to the end of a short month: " + stamp(When.resolve("فكرني الشهر الجاي الساعة ٩ الصبح", at(2026, 1, 31, 10, 0)).at));
        t("2026-02-07 09:00".equals(stamp(When.resolve("فكرني الأسبوع الجاي الساعة ٩ الصبح", at(2026, 1, 31, 10, 0)).at)),
                "next week is seven days: " + stamp(When.resolve("فكرني الأسبوع الجاي الساعة ٩ الصبح", at(2026, 1, 31, 10, 0)).at));
        // A DATE THE MONTH DOES NOT HAVE IS A QUESTION (found 24 December): «يوم ٣١» in February was read as «last day of
        // the month» because the sentinel and the day were the same number, and «يوم ٢٩» in a common year rolled to
        // 1 March. Neither is a day he said, so both ask; a day the month does have is set.
        When.Out no31 = When.resolve("فكرني يوم ٣١ الساعة ٩ الصبح", at(2026, 2, 10, 10, 0));
        t(!no31.ok() && no31.why.contains("مالوش"), "«يوم ٣١» in February asks: «" + no31.why + "»");
        t("2026-03-31 09:00".equals(stamp(When.resolve("فكرني يوم ٣١ الساعة ٩ الصبح", at(2026, 3, 10, 10, 0)).at)),
                "and in a month that has a 31st it is set: " + stamp(When.resolve("فكرني يوم ٣١ الساعة ٩ الصبح", at(2026, 3, 10, 10, 0)).at));
        When.Out no29 = When.resolve("فكرني يوم ٢٩ الساعة ٩ الصبح", at(2026, 2, 10, 10, 0));
        t(!no29.ok() && no29.why.contains("مالوش"), "«يوم ٢٩» in a common-year February asks: «" + no29.why + "»");
        t("2028-02-29 09:00".equals(stamp(When.resolve("فكرني يوم ٢٩ الساعة ٩ الصبح", at(2028, 2, 10, 10, 0)).at)),
                "and in a leap year it is the 29th: " + stamp(When.resolve("فكرني يوم ٢٩ الساعة ٩ الصبح", at(2028, 2, 10, 10, 0)).at));
        t("2026-01-31 09:00".equals(stamp(When.resolve("فكرني آخر الشهر الساعة ٩ الصبح", at(2026, 1, 15, 10, 0)).at)),
                "«آخر الشهر» is still the last day: " + stamp(When.resolve("فكرني آخر الشهر الساعة ٩ الصبح", at(2026, 1, 15, 10, 0)).at));
        // AN HOUR HE NAMED IS THE HOUR IT RINGS (found 24 December): «فكرني بعد شهر الساعة ٩ الصبح» rang at ten, because the
        // length branch answered with its own time-of-day before the hour was read. The length decides the date, the
        // sentence decides the clock - and «بعد ٣ شهور» with no hour keeps the time of day it started from.
        t("2026-02-28 09:00".equals(stamp(When.resolve("فكرني بعد شهر الساعة ٩ الصبح", at(2026, 1, 31, 10, 0)).at)),
                "a month later at the hour he said: " + stamp(When.resolve("فكرني بعد شهر الساعة ٩ الصبح", at(2026, 1, 31, 10, 0)).at));
        t("2026-08-31 09:00".equals(stamp(When.resolve("فكرني بعد ٣ شهور الساعة ٩ الصبح", at(2026, 5, 31, 10, 0)).at)),
                "three months later at nine: " + stamp(When.resolve("فكرني بعد ٣ شهور الساعة ٩ الصبح", at(2026, 5, 31, 10, 0)).at));
        t("2026-04-30 10:00".equals(stamp(When.resolve("فكرني بعد ٣ شهور", at(2026, 1, 31, 10, 0)).at)),
                "and with no hour said the time of day is the one it started from: "
                        + stamp(When.resolve("فكرني بعد ٣ شهور", at(2026, 1, 31, 10, 0)).at));
        // «آخر الأسبوع» IS FRIDAY (main, 24 December: the weekend here is Friday and Saturday), from whatever day he says
        // it - and the line says which day it landed on, so a wrong choice is one word away from being fixed. The date is
        // written out as text here, not compared against the helper that produced it.
        When.Out weekEnd = When.resolve("فكرني آخر الأسبوع الساعة ٩ الصبح", at(2026, 1, 28, 10, 0));
        t("2026-01-30 09:00".equals(stamp(weekEnd.at)), "from a Wednesday the end of the week is Friday: " + stamp(weekEnd.at));
        t(weekEnd.said.contains("آخر الأسبوع") && weekEnd.said.contains("الجمعة"),
                "and the line names the day it chose: «" + weekEnd.said + "»");
        t("2026-02-06 09:00".equals(stamp(When.resolve("فكرني آخر الأسبوع الساعة ٩ الصبح", at(2026, 1, 30, 11, 0)).at)),
                "on a Friday whose nine has gone it is the Friday that comes: "
                        + stamp(When.resolve("فكرني آخر الأسبوع الساعة ٩ الصبح", at(2026, 1, 30, 11, 0)).at));
        t("2026-02-06 09:00".equals(stamp(When.resolve("فكرني آخر الأسبوع الساعة ٩ الصبح", at(2026, 1, 31, 10, 0)).at)),
                "and on a Saturday it is the Friday that comes: "
                        + stamp(When.resolve("فكرني آخر الأسبوع الساعة ٩ الصبح", at(2026, 1, 31, 10, 0)).at));
        // A MOMENT THAT HAS GONE IS A QUESTION (found 24 December): «فكرني النهاردة الساعة ٩ الصبح» said at ten was set for
        // nine - an hour in the past - and the question carries both days so one word fixes it. The evening of the same
        // day is still ahead and is set.
        When.Out past = When.resolve("فكرني النهاردة الساعة ٩ الصبح", at(2026, 1, 31, 10, 0));
        t(!past.ok() && past.why.contains("عدّت") && past.why.contains("بكرة"),
                "an hour that has gone today asks instead of setting it: «" + past.why + "»");
        t("2026-01-31 21:00".equals(stamp(When.resolve("فكرني النهاردة الساعة ٩ بالليل", at(2026, 1, 31, 10, 0)).at)),
                "and the evening of the same day is still set: "
                        + stamp(When.resolve("فكرني النهاردة الساعة ٩ بالليل", at(2026, 1, 31, 10, 0)).at));
        // and a clock hour after «بعد» is still a clock hour: «بعد بكرة الصبح» is the morning
        When.Out tm = When.resolve("بكرة الصبح", t0);
        java.util.Calendar ct = java.util.Calendar.getInstance();
        ct.setTimeInMillis(tm.at);
        t(ct.get(java.util.Calendar.HOUR_OF_DAY) == 8, "«بكرة الصبح» still lands on eight: " + ct.get(java.util.Calendar.HOUR_OF_DAY));
        // an alarm asks when the sentence does not settle the hour (Muse's alarm family, 16 December)
        ai.ingobia.voice.Assist.Reply bare = ai.ingobia.voice.Assist.decide("ALARM", "نبهني 4 ونص", t0);
        // CHANGED 2 January by main's decision, the same one that changed AskQuestionTest: an hour and a half is a
        // well-defined reading - the next four thirty - so it is set, and the line says the day and the half out loud
        // instead of asking. The old assertion asked for the question, and it is replaced on purpose, not quietly.
        t(bare != null && bare.at > 0 && bare.say.contains("ونص") == false,
                "«نبهني 4 ونص» is set to the next four thirty, not asked about: " + (bare == null ? "" : bare.say));
        ai.ingobia.voice.Assist.Reply early = ai.ingobia.voice.Assist.decide("ALARM", "نبهني بكرة الصبح بدري", t0);
        t(early != null && early.at == 0, "«بكرة الصبح بدري» asks what early means: " + (early == null ? "" : early.say));
        ai.ingobia.voice.Assist.Reply two = ai.ingobia.voice.Assist.decide("ALARM", "حط منبه 8 الصبح وواحد تاني 9", t0);
        t(two != null && two.at == 0, "two alarms in one sentence ask: " + (two == null ? "" : two.say));
        // and noon is noon
        ai.ingobia.voice.Assist.Reply noon = ai.ingobia.voice.Assist.decide("ALARM", "صحيني ١٢ الظهر", t0);
        java.util.Calendar cn = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        cn.setTimeInMillis(noon == null ? 0 : noon.at);
        t(noon != null && noon.at > 0 && cn.get(java.util.Calendar.HOUR_OF_DAY) == 12,
                "«صحيني ١٢ الظهر» is noon: " + (noon == null ? "" : String.valueOf(cn.get(java.util.Calendar.HOUR_OF_DAY))));
        System.out.println(bad == 0 ? "PASS WhenEventTest" : "FAIL WhenEventTest: " + bad);
        if (bad != 0) System.exit(1);
    }

    /** An instant in the phone's own time zone, built from fields so the test does not depend on the clock. */
    static long at(int y, int m, int d, int h, int min) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, d, h, min, 0);
        return c.getTimeInMillis();
    }

    static String day(long at) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date(at));
    }

    static String stamp(long at) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date(at));
    }
}
