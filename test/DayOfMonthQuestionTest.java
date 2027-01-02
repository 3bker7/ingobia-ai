import ai.ingobia.voice.Clock;

/**
 * The question about a day of the month says the day once.
 *
 * <p>Found 2 January 2027, sweeping month and day-of-month sentences: «نبهني كل شهر يوم ٥» was answered «كل شهر يوم ٥
 * يوم ٥ الساعة كام؟» in both families - the repeat reader had already written the day into the repeat it keeps («كل شهر
 * يوم ٥», so a daily reminder stays daily), and the question put the day in again. It is not a wrong time, it is the app
 * saying his sentence back to him with a stutter, and a person hearing it cannot tell whether the app read one day or
 * two.
 */
public final class DayOfMonthQuestionTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** How many times the phrase appears. */
    static int count(String hay, String needle) {
        int n = 0, i = 0;
        while ((i = hay.indexOf(needle, i)) >= 0) { n++; i += needle.length(); }
        return n;
    }

    public static void main(String[] a) {
        long now = java.time.ZonedDateTime.of(2027, 1, 2, 14, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();

        String[] said = {"نبهني كل شهر يوم ٥", "فكرني كل شهر يوم ٥"};
        for (int i = 0; i < said.length; i++) {
            String al = Clock.alarm(said[i], now).say;
            ok(count(al, "يوم ٥") == 1, "«" + said[i] + "» says the day once on the alarm path: " + al);
            ok(al.contains("الساعة كام"), "and it still asks for the hour: " + al);
            String rm = Clock.reminder(said[i], now).say;
            ok(count(rm, "يوم ٥") == 1, "«" + said[i] + "» says the day once on the reminder path: " + rm);
            ok(rm.contains("الساعة كام"), "and the reminder asks the same question: " + rm);
            ok(al.equals(rm), "the two paths ask the same question word for word: " + al + " / " + rm);
        }

        // a day of the month with no repeat keeps its own question, once
        ok(count(Clock.alarm("نبهني يوم ٥", now).say, "يوم ٥") == 1,
                "«نبهني يوم ٥» asks once too: " + Clock.alarm("نبهني يوم ٥", now).say);
        // and the repeat he said is still in the question, or the reminder has lost what makes it monthly
        ok(Clock.alarm("نبهني كل شهر يوم ٥", now).say.contains("كل شهر"),
                "the repeat is still in the question: " + Clock.alarm("نبهني كل شهر يوم ٥", now).say);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
