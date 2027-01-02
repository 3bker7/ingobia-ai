import ai.ingobia.voice.Clock;

/**
 * A time he named that has already gone today is one question, asked the same way in both families.
 *
 * <p>Found 2 January 2027, sweeping day words against hours: «نبهني النهاردة ٣ العصر» said at 23:30 got the alarm's
 * offer - «الساعة ٣ عدّت النهاردة — أفكرك بكرة ٣/١ الساعة ٣:٠٠ م؟» - and the SAME sentence on the reminder path got
 * «قوللي بعد قد إيه — مثلاً «فكرني بعد ساعة»», a question about a length for a sentence that named a clock. The
 * reminder read the clock, saw the answer was not usable, and threw the reason away instead of saying it. One
 * sentence, two answers, and the reminder's answer is the one that makes him say the whole thing again.
 */
public final class PassedTodayBothPathsTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static long at(int h, int m) {
        return java.time.ZonedDateTime.of(2027, 1, 2, h, m, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
    }

    public static void main(String[] a) {
        String[] said = {"نبهني النهاردة ٣ العصر", "فكرني النهاردة ٣ العصر", "نبهني النهاردة ١١ بالليل",
            "فكرني النهاردة ١١ بالليل"};
        long late = at(23, 30);
        for (int i = 0; i < said.length; i++) {
            String al = Clock.alarm(said[i], late).say;
            ok(al.contains("عدّت النهاردة") && al.contains("بكرة"),
                    "«" + said[i] + "» at 23:30 offers tomorrow on the alarm path: " + al);
            String rm = Clock.reminder(said[i], late).say;
            ok(rm.contains("عدّت النهاردة") && rm.contains("بكرة"),
                    "«" + said[i] + "» at 23:30 offers tomorrow on the reminder path too: " + rm);
            ok(!rm.contains("قوللي بعد قد إيه"),
                    "and the reminder does not ask for a length for a sentence that named a clock: " + rm);
        }

        // the same sentences while the time has NOT gone are still set, on both paths, with no question
        long early = at(6, 30);
        ok(Clock.alarm("نبهني النهاردة ٣ العصر", early).at > early, "before three, «النهاردة ٣ العصر» is still set");
        ok(Clock.reminder("فكرني النهاردة ٣ العصر", early).ms > 0,
                "before three, the reminder is still set: " + Clock.reminder("فكرني النهاردة ٣ العصر", early).say);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
