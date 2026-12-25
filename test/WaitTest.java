import ai.ingobia.voice.Wait;

/**
 * Waiting for a state, not for a guessed number of milliseconds.
 *
 * <p>Main, 25 December: «أي نومة ثابتة قبل قراءة حالة = عيب، مش تقدير». The pair this pins: a slow app is not called
 * unopenable, and a screen that has not drawn is not called a missing section.
 */
public class WaitTest {
    static int pass = 0, fail = 0;
    static void ok(String label, boolean c) { if (c) pass++; else { fail++; System.out.println("FAIL " + label); } }

    static final class Count implements Wait.Cond {
        int asked;
        final int trueAt;
        Count(int trueAt) { this.trueAt = trueAt; }
        public boolean holds() { asked++; return asked >= trueAt; }
    }

    public static void main(String[] a) {
        // holds at once: no waiting wasted
        Count now = new Count(1);
        ok("a state that already holds returns at once", Wait.until(now, 10, 1000));
        ok("and it was asked once", now.asked == 1);

        // a slow app: the condition flips late, and the wait follows it instead of a fixed number
        Count slow = new Count(5);
        ok("a slow state is waited for, not guessed", Wait.until(slow, 10, 2000));
        ok("it asked until it held: " + slow.asked, slow.asked == 5);

        // never holds: the cap ends it, and the answer is false rather than a promise
        Count never = new Count(1000000);
        long t0 = System.currentTimeMillis();
        ok("a state that never holds ends at the cap", !Wait.until(never, 10, 120));
        long took = System.currentTimeMillis() - t0;
        ok("and it waited about the cap, not forever: " + took + " ms", took >= 100 && took < 1500);

        // a zero cap asks once and decides on the answer
        Count once = new Count(1);
        ok("a zero cap still asks the state", Wait.until(once, 10, 0));

        ok("no condition is not a wait", !Wait.until(null, 10, 100));

        System.out.println("WaitTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
