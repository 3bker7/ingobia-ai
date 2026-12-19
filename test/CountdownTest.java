import ai.ingobia.voice.Countdown;
import java.io.File;

/**
 * A timer that closes a question must be seen and heard (Ahmed, 19 December).
 *
 * <p>His decision on the screens that closed themselves: the call confirm and the name choice lose the timer
 * altogether - those two are the dangerous ones - and the rest keep it only if the wait is shown on the screen and
 * said out loud, with a chance to press before it ends. This holds the words and the wiring.
 */
public final class CountdownTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static String read(File r, String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(new File(r, path).toPath()),
                    java.nio.charset.Charset.forName("UTF-8"));
        } catch (Exception e) {
            System.out.println("could not read " + path + ": " + e);
            return "";
        }
    }

    static boolean has(File r, String path, String needle) { return read(r, path).indexOf(needle) >= 0; }

    public static void main(String[] a) {
        // --- the seconds: rounded up, so the last second still says one and never zero while the screen is open
        ok("nothing left is zero", Countdown.secondsLeft(0) == 0);
        ok("and a negative is zero too", Countdown.secondsLeft(-500) == 0);
        ok("20000 ms is twenty seconds", Countdown.secondsLeft(20000) == 20);
        ok("and 1500 ms is two, not one: the last second is still a second", Countdown.secondsLeft(1500) == 2);

        // --- the line is in his digits and in his words
        ok("the line reads «فاضل ٢٠ ثانية»: " + Countdown.line(20), "فاضل ٢٠ ثانية".equals(Countdown.line(20)));
        ok("the digits are the ones he reads", "٤٥".equals(Countdown.digits(45)));
        ok("and nothing in it is Latin", !Countdown.line(20).matches(".*[A-Za-z0-9].*"));

        // --- the warning says what to press, not only that time is short
        ok("the warning is a sentence", Countdown.warn().length() > 10);
        ok("it says the time is short", Countdown.warn().indexOf("عشر ثواني") >= 0);
        ok("and it says what he can do about it", Countdown.warn().indexOf("اضغط") >= 0);
        ok("the warning has no Latin letters", !Countdown.warn().matches(".*[A-Za-z].*"));

        // --- what it says when it closes: nothing happened, in the words the plan screen already uses
        ok("closing says nothing was done", Countdown.done().indexOf("مفيش حاجة اتعملت") >= 0);
        ok("and it says the question was closed", Countdown.done().indexOf("قفلت") >= 0);

        // --- the wiring: the two dangerous screens have no timer at all, and the rest show it and say it
        File r = root();
        ok("the call confirm has no timer", !has(r, "src/ai/ingobia/voice/ConfirmCall.java", "AUTO_CLOSE_MS"));
        ok("the name choice has no timer", !has(r, "src/ai/ingobia/voice/ChooseContact.java", "AUTO_CLOSE_MS"));
        String[] timed = {"src/ai/ingobia/voice/ConfirmStatus.java",
                "src/ai/ingobia/voice/ConfirmRoute.java",
                "src/ai/ingobia/voice/ChooseApp.java"};
        for (int i = 0; i < timed.length; i++) {
            ok("the wait is shown in " + timed[i], has(r, timed[i], "CountdownWatch.start("));
            ok("and it is on a line on the screen in " + timed[i], has(r, timed[i], "clock"));
            ok("and the timer is the one the screen declares in " + timed[i], has(r, timed[i], "AUTO_CLOSE_MS"));
        }
        ok("the watch says the warning", has(r, "src/ai/ingobia/voice/CountdownWatch.java", "Countdown.warn()"));
        ok("and says what happened before it closes", has(r, "src/ai/ingobia/voice/CountdownWatch.java", "Countdown.done()"));

        System.out.println("CountdownTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
