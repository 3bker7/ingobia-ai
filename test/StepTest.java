import ai.ingobia.voice.Step;

/**
 * Waiting is a decision about numbers: quiet, polling, a ceiling, and a spinner that is never a success.
 *
 * <p>Ahmed and the review, 16 December: no fixed sleeps; a step that has not shown its postcondition by the ceiling has
 * failed, and it says so.
 */
public class StepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static Step.Now now(long elapsed, long quiet, boolean post, boolean spinner) {
        return new Step.Now(elapsed, quiet, post, spinner);
    }

    public static void main(String[] a) {
        // the floors and ceilings
        t(Step.settle(0) == Step.MIN_SETTLE_MS, "a sheet cannot ask for less than the floor");
        t(Step.settle(900) == 900, "and it can ask for more");
        t(Step.timeout(0) == Step.DEFAULT_TIMEOUT_MS, "no timeout in the sheet means the default");
        t(Step.timeout(60000) == Step.MAX_TIMEOUT_MS, "and a huge one is capped");

        // done: the postcondition holds and the screen has been quiet long enough
        t(Step.DONE.equals(Step.decide(now(1000, 900, true, false), 300, 8000)), "quiet and true is done");
        t(Step.WAIT.equals(Step.decide(now(1000, 100, true, false), 300, 8000)), "true but still moving: wait");
        t(Step.WAIT.equals(Step.decide(now(500, 900, false, false), 300, 8000)), "quiet but not true: wait");

        // a spinner still turning is never done, even when the text is there
        t(Step.WAIT.equals(Step.decide(now(1000, 900, true, true), 300, 8000)), "a turning spinner is never done");
        t(Step.FAILED.equals(Step.decide(now(9000, 900, true, true), 300, 8000)), "and at the ceiling it is a failure");

        // the ceiling is a failure, not a longer wait
        t(Step.FAILED.equals(Step.decide(now(8000, 900, false, false), 300, 8000)), "the ceiling passed without the proof");
        t(Step.FAILED.equals(Step.decide(null, 300, 8000)), "nothing to look at is a failure");

        // the reason it gives is the real one
        t(Step.failLine(now(9000, 0, false, true), 8000).indexOf("بتحمّل") > 0, "a spinner failure says it was still loading");
        t(Step.failLine(now(9000, 0, false, false), 8000).indexOf("مظهرتش") > 0, "and a missing thing says it never appeared");
        System.out.println(bad == 0 ? "STEP: PASS" : "STEP: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
