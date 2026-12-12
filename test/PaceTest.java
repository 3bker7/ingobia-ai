import ai.ingobia.voice.Pace;

/** The loop waits for the screen, not for the clock. */
public class PaceTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("a step that finished goes again after the human pause, not at once", Pace.afterStep() == Pace.STEP_MS);
        ok("the human pause is a pause, not a machine gap", Pace.STEP_MS >= 250 && Pace.STEP_MS <= 500);
        ok("the pace after a changed screen is the same human pause", Pace.CHANGED == Pace.STEP_MS);
        ok("waiting on a screen that has not moved is still patient, not slower than before",
                Pace.next(false, 0) == Pace.MOVED && Pace.next(false, 9) == Pace.STILL_MANY);
        ok("the human pause is shorter than the old fixed patience", Pace.STEP_MS < Pace.STILL_MANY);
        // this used to assert a look inside 200 ms. He then described how he uses the phone himself, and the gap
        // after an action became a person's pause: the old rule was faster than a person and was replaced.
        ok("a screen that changed is looked at again after the human pause, not at once",
                Pace.next(true, 5) == Pace.STEP_MS && Pace.next(true, 5) > 200);
        ok("a first look with nothing new is short", Pace.next(false, 1) <= Pace.STILL_ONE);
        ok("patience grows when nothing moves", Pace.next(false, 2) > Pace.next(false, 1));
        ok("and settles at the old fixed wait", Pace.next(false, 9) == Pace.STILL_MANY);
        ok("the slowest wait is the loop's own 800, never more", Pace.STILL_MANY <= 800);

        // the arithmetic of a five-step flow that is ready each time, against the old fixed 800 ms
        long adaptive = 0;
        for (int i = 0; i < 5; i++) adaptive += Pace.next(true, 0);
        long before = 5 * 800;
        ok("five ready steps cost far less than five fixed waits", adaptive < before / 2);
        // the saving is smaller than when the loop raced at 150 ms, because the step now carries a person's pause
        ok("the saving is real and named", (before - adaptive) >= 2000);

        // and a flow where nothing ever changes still waits, but no longer than before
        long worst = 0;
        for (int i = 0; i < 5; i++) worst += Pace.next(false, i + 3);
        ok("a stuck flow costs no more than the old loop", worst <= before);

        ok("the log line names the wait and the reason",
                Pace.line(Pace.STILL_TWO, 2).indexOf("500") >= 0 && Pace.line(Pace.STILL_TWO, 2).indexOf("2") >= 0);

        // the retry gap: wait for the app's own voice, not for a fixed 300 ms
        long now = 50000000L;
        ok("a retry right after the app spoke waits for the voice",
                Pace.retryGap(now, now - 100) == 300);
        ok("and keeps waiting while it may still be talking",
                Pace.retryGap(now, now - Pace.OWN_VOICE_MS + 50) == 300);
        ok("once it has been quiet, the gap is short", Pace.retryGap(now, now - Pace.OWN_VOICE_MS - 1) == 80);
        ok("a command where the app never spoke pays the short gap", Pace.retryGap(now, 0) == 80);
        ok("the short gap is not zero, so it does not hear itself", Pace.retryGap(now, 0) > 0);

        System.out.println("PaceTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
