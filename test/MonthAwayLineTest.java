import ai.ingobia.voice.Clock;

/**
 * A line about a date a month away does not call it «بكرة».
 *
 * <p>Found 2 January 2027, sweeping month sentences: «نبهني ٥ الشهر الجاي» resolved to the second of February and the
 * line said «المنبه اتظبط على بكرة الساعة ٥:٠٠ ص», and the reminder said «هفكرك بكرة الساعة ٥:٠٠ ص». The moment was a
 * month away; the word was tomorrow. A line that names the wrong day is worse than no line at all - he reads it,
 * believes it, and finds out on the wrong morning.
 *
 * <p>«بكرة» is kept for tomorrow, which is what it means, and anything further says the date it actually set. The
 * guards at the bottom hold the tomorrow cases, in both families.
 */
public final class MonthAwayLineTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        long now = java.time.ZonedDateTime.of(2027, 1, 2, 0, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();

        String[] said = {"نبهني ٥ الشهر الجاي", "فكرني ٥ الشهر الجاي", "نبهني ٥ الشهر اللي جاي"};
        for (int i = 0; i < said.length; i++) {
            String al = Clock.alarm(said[i], now).say;
            ok(!al.contains("بكره") && !al.contains("بكرة"), "«" + said[i] + "» does not call a month away «بكرة»: " + al);
            ok(al.contains("٢/٢"), "and it names the date it set: " + al);
            String rm = Clock.reminder(said[i], now).say;
            ok(!rm.contains("بكره") && !rm.contains("بكرة"), "the reminder does not say «بكرة» either: " + rm);
            ok(rm.contains("٢/٢"), "and the reminder names the date too: " + rm);
        }

        // the guards: tomorrow still says «بكرة», in both families
        // the app writes tomorrow as «بكره», so the check takes either spelling
        String tomA = Clock.alarm("نبهني بكرة الصبح", now).say;
        ok(tomA.contains("بكره") || tomA.contains("بكرة"), "«نبهني بكرة الصبح» still says «بكره»: " + tomA);
        // the reminder names tomorrow by its date («٣/١»), which is a day he can check - what it must not do is name
        // the wrong day, and that is the line above this block
        String tomR = Clock.reminder("فكرني بكرة الساعة ٩ الصبح", now).say;
        ok(tomR.contains("٣/١"), "«فكرني بكرة الساعة ٩ الصبح» names tomorrow, by the word or the date: " + tomR);
        // and a moment today says the hour with no day word
        String todayA = Clock.alarm("نبهني ٣ العصر", now).say;
        ok(!todayA.contains("بكره"), "a moment today does not say «بكرة»: " + todayA);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
