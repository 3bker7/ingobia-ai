import ai.ingobia.voice.Clock;

/**
 * A length of zero is a length he said, not a missing one.
 *
 * <p>Found 2 January 2027 by probing the two paths: «نبهني بعد صفر دقايق» set an alarm ONE MINUTE away, and «بعد صفر
 * ساعات» set one an HOUR away. The count in front of the unit was read only when it was above zero, so a zero fell
 * through to the rule that reads a bare unit as one («بعد دقيقة» is a minute), and the zero he said became the one he
 * did not say. The timer family had already been taught this on 1 January («مؤقت صفر ثانية» asked for the length
 * instead of becoming one second); the length inside «بعد» never got the same rule.
 *
 * <p>What the app says now, on both paths: zero means now, and now is not something to guess - it asks, with the
 * reading it is about to take, so a yes is one word and a different length is one sentence.
 */
public final class ZeroLengthTest {

    static final long NOW = 1797685200000L;   // Saturday 19 December 2026, 15:00 Cairo
    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        String[] zero = {"نبهني بعد صفر دقايق", "نبهني بعد صفر دقيقة", "نبهني بعد ٠ دقايق",
            "فكرني بعد صفر دقايق", "فكرني بعد صفر ساعات", "نبهني بعد صفر ساعات"};
        for (int i = 0; i < zero.length; i++) {
            Clock.Alarm al = Clock.alarm(zero[i], NOW);
            ok(al.at == 0 && al.say.contains("صفر"),
                    "«" + zero[i] + "» asks about the zero instead of setting a length: " + al.say);
            Clock.Timer tm = Clock.reminder(zero[i], NOW);
            ok(tm.ms == 0 && tm.say.contains("صفر"),
                    "«" + zero[i] + "» asks on the reminder path too: " + tm.say);
        }

        // the timer family keeps the rule it was given on 1 January, and it keeps it through the same fix
        ok(Clock.timer("مؤقت صفر ثانية", NOW).ms == 0, "«مؤقت صفر ثانية» still asks for the length");

        // a length he really said is still a length: the fix must not turn every length into a question
        ok(Clock.alarm("نبهني بعد ٥ دقايق", NOW).at == NOW + 5L * 60 * 1000, "«بعد ٥ دقايق» is still five minutes");
        ok(Clock.alarm("نبهني بعد دقيقة", NOW).at == NOW + 60L * 1000, "«بعد دقيقة» is still one minute");
        ok(Clock.reminder("فكرني بعد ساعتين", NOW).ms == 2L * 60 * 60 * 1000, "«بعد ساعتين» is still two hours");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
