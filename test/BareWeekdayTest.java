import ai.ingobia.voice.Clock;

/**
 * A weekday said without the article is the weekday he said.
 *
 * <p>Found 2 January 2027, sweeping repeats and weekdays: «نبهني جمعة الصبح» was read as no day at all, so both paths
 * set tomorrow morning - said on a Saturday, a Friday alarm rang on the Sunday, five days early, and the line said
 * «أصحيك بكره الساعة ٨ الصبح» as if «بكره» were what he said. «نبهني يوم الجمعة الصبح» was right all along, and so was
 * «نبهني كل جمعة الصبح» on the reminder path, because «كل» and «يوم» were the two words the reader looked for. The day
 * is the day whether or not the article is on it.
 *
 * <p>Only the names that are not also ordinary numbers or ordinary words are read bare: «جمعه»، «سبت»، «خميس»،
 * «ثلاثاء». «حد» is one or someone, «اتنين» is two, «اربع» is four - those still need «يوم» or the article, and the
 * guard at the bottom holds that.
 */
public final class BareWeekdayTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("EEE yyyy-MM-dd HH:mm", java.util.Locale.US);

    public static void main(String[] a) {
        long now = java.time.ZonedDateTime.of(2027, 1, 2, 14, 30, 0, 0,   // a Saturday
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
        String friday = "Fri 2027-01-08 08:00";

        String[] said = {"نبهني جمعة الصبح", "فكرني جمعة الصبح", "نبهني كل جمعة الصبح", "فكرني كل جمعة الصبح"};
        for (int i = 0; i < said.length; i++) {
            Clock.Alarm al = Clock.alarm(said[i], now);
            ok(al.at > 0 && friday.equals(f.format(new java.util.Date(al.at))),
                    "«" + said[i] + "» is Friday the eighth at eight: " + f.format(new java.util.Date(al.at)) + " / " + al.say);
            Clock.Timer t = Clock.reminder(said[i], now);
            ok(t.ms > 0 && friday.equals(f.format(new java.util.Date(t.firesAt))),
                    "«" + said[i] + "» is Friday on the reminder path too: " + (t.ms == 0 ? t.say : f.format(new java.util.Date(t.firesAt))));
            ok(!al.say.contains("بكره") && !al.say.contains("بكرة"),
                    "and the line does not say «بكره» for a day he named: " + al.say);
        }

        // the other two safe names
        Clock.Alarm sat = Clock.alarm("نبهني سبت الصبح", now);
        ok(sat.at > 0 && "Sat 2027-01-09 08:00".equals(f.format(new java.util.Date(sat.at))),
                "«نبهني سبت الصبح» is next Saturday, not today: " + sat.say);
        Clock.Alarm thu = Clock.alarm("نبهني خميس الصبح", now);
        ok(thu.at > 0 && "Thu 2027-01-07 08:00".equals(f.format(new java.util.Date(thu.at))),
                "«نبهني خميس الصبح» is Thursday: " + thu.say);

        // the guard: a word that is also a number is not a weekday. «اتنين» is two, so «بكرة الصبح» still means tomorrow
        Clock.Alarm tomorrow = Clock.alarm("نبهني بكرة الصبح", now);
        ok(tomorrow.at > 0 && "Sun 2027-01-03 08:00".equals(f.format(new java.util.Date(tomorrow.at))),
                "«بكرة الصبح» is still tomorrow morning: " + tomorrow.say);
        Clock.Alarm two = Clock.alarm("نبهني اتنين الصبح", now);
        ok(two.at == 0 || !"Mon 2027-01-04 08:00".equals(f.format(new java.util.Date(two.at))),
                "«اتنين» is not read as Monday: " + (two.at == 0 ? two.say : f.format(new java.util.Date(two.at))));

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
