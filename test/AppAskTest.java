import ai.ingobia.voice.AppAsk;

/**
 * The name the app asked about, kept for the answer and spent exactly once.
 *
 * <p>Main, 25 December: a question with no path is the same defect as a claim with no proof. This pins the holder the
 * yes runs on: it waits inside its window, it is spent on the answer, and a question that went stale answers nothing.
 */
public class AppAskTest {
    static int pass = 0, fail = 0;
    static void ok(String label, boolean c) { if (c) pass++; else { fail++; System.out.println("FAIL " + label); } }

    public static void main(String[] a) {
        long now = 1000000L;
        AppAsk.clear();
        ok("nothing is waiting before a question", !AppAsk.waiting(now));
        AppAsk.offer("يوتوب", now);
        ok("the name is kept", AppAsk.waiting(now) && AppAsk.name().equals("يوتوب"));
        ok("still waiting inside the window", AppAsk.waiting(now + AppAsk.LIFE_MS - 1));
        ok("spent after the window", !AppAsk.waiting(now + AppAsk.LIFE_MS + 1));
        AppAsk.clear();
        ok("clear spends it", !AppAsk.waiting(now) && AppAsk.name().length() == 0);
        AppAsk.offer("  ", now);
        ok("an empty name is not a question", !AppAsk.waiting(now));
        AppAsk.offer("سي أي بي", now + 10);
        ok("a second question replaces the first", AppAsk.name().equals("سي أي بي"));
        System.out.println("AppAskTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
