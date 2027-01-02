import ai.ingobia.voice.Clock;

/**
 * The question an ambiguous hour is asked back in the digits he reads everywhere else in the app.
 *
 * <p>Found 2 January 2027, sweeping day words against hours: «نبهني النهاردة ٥ ونص» answered «الساعة 5 ونص الصبح ولا
 * بالليل؟» - a Latin five inside an Arabic question, while every confirmation in the same app says «٥:٣٠ م». The hour
 * in the question came from String.valueOf, which is the one place in the clock that never went through the digit
 * converter. It is the same sentence in both families, so the question is checked in both.
 */
public final class HourQuestionDigitsTest {

    static final long NOW = 1797685200000L;   // Saturday 19 December 2026, 15:00 Cairo
    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** No Latin digit anywhere in the line: the app writes its numbers in Arabic-Indic. */
    static boolean noLatinDigits(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') return false;
        }
        return true;
    }

    public static void main(String[] a) {
        String[] said = {"نبهني النهاردة ٥ ونص", "فكرني النهاردة ٥ ونص", "نبهني بكرة ٧", "فكرني بكرة ٧",
            "نبهني السبت ١٠", "فكرني النهاردة ١١"};
        for (int i = 0; i < said.length; i++) {
            String al = Clock.alarm(said[i], NOW).say;
            ok(noLatinDigits(al), "«" + said[i] + "» asks in Arabic digits on the alarm path: " + al);
            String rm = Clock.reminder(said[i], NOW).say;
            ok(noLatinDigits(rm), "«" + said[i] + "» asks in Arabic digits on the reminder path: " + rm);
        }
        // and the question still carries the half he said, in words
        String half = Clock.alarm("نبهني النهاردة ٥ ونص", NOW).say;
        ok(half.contains("٥") && half.contains("ونص"), "the question keeps the hour and the half he said: " + half);
        // a bare hour is the same question with the same digits
        String bare = Clock.alarm("نبهني السبت ١٠", NOW).say;
        ok(bare.contains("١٠"), "the question names the hour he said, in Arabic digits: " + bare);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
