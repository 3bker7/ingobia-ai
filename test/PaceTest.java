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
        ok("a step that finished goes again immediately", Pace.afterStep() <= 100);
        ok("a screen that changed is looked at again inside 200 ms", Pace.next(true, 5) < 200);
        ok("a first look with nothing new is short", Pace.next(false, 1) <= Pace.STILL_ONE);
        ok("patience grows when nothing moves", Pace.next(false, 2) > Pace.next(false, 1));
        ok("and settles at the old fixed wait", Pace.next(false, 9) == Pace.STILL_MANY);
        ok("the slowest wait is the loop's own 800, never more", Pace.STILL_MANY <= 800);

        // the arithmetic of a five-step flow that is ready each time, against the old fixed 800 ms
        long adaptive = 0;
        for (int i = 0; i < 5; i++) adaptive += Pace.next(true, 0);
        long before = 5 * 800;
        ok("five ready steps cost far less than five fixed waits", adaptive < before / 2);
        ok("the saving is real and named", (before - adaptive) >= 3000);

        // and a flow where nothing ever changes still waits, but no longer than before
        long worst = 0;
        for (int i = 0; i < 5; i++) worst += Pace.next(false, i + 3);
        ok("a stuck flow costs no more than the old loop", worst <= before);

        ok("the log line names the wait and the reason",
                Pace.line(Pace.STILL_TWO, 2).indexOf("500") >= 0 && Pace.line(Pace.STILL_TWO, 2).indexOf("2") >= 0);

        System.out.println("PaceTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
