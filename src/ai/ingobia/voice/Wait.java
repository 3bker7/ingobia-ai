package ai.ingobia.voice;

/**
 * Waiting for a state, never for a guessed number of milliseconds.
 *
 * <p>Main, 25 December: «أي نومة ثابتة قبل قراءة حالة = عيب، مش تقدير». A fixed sleep is a number about something
 * nobody asked: the app slept 1200 ms and then decided the app had opened, so a cold start said «مش قادر أفتح» while
 * the program was still coming up, and a blank screen was read as «مش لاقي القسم». The truth is the state itself, so
 * the app asks the state until it holds, and gives up at a cap rather than deciding for it.
 *
 * <p>Pure, so the waiting itself is testable off the device: the caller hands in the condition and the clock.
 */
public final class Wait {

    /** How often the state is asked. Short enough that a slow app is not punished, long enough not to spin. */
    public static final long STEP_MS = 200;

    /** How long the app is willing to wait for a program to come to the front. A cold start, not a guess. */
    public static final long CAP_MS = 6000;

    /** The state being waited for. */
    public interface Cond {
        boolean holds();
    }

    private Wait() { }

    /** True as soon as the condition holds, false when the cap runs out first. */
    public static boolean until(Cond c, long stepMs, long capMs) {
        if (c == null) return false;
        long step = stepMs <= 0 ? STEP_MS : stepMs;
        long cap = capMs < 0 ? 0 : capMs;
        long started = System.currentTimeMillis();
        while (true) {
            if (c.holds()) return true;
            if (System.currentTimeMillis() - started >= cap) return false;
            try {
                Thread.sleep(step);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
    }

    /** The same, with the app's own step and cap. */
    public static boolean until(Cond c) { return until(c, STEP_MS, CAP_MS); }
}
