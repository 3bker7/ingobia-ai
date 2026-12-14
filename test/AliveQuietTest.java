import ai.ingobia.voice.Alive;

/**
 * A rebind is not a stop.
 *
 * <p>Measured 14 December 2026: the accessibility setting was written twice in the same second, the framework
 * bound, unbound and rebound the service, and the app posted «الخدمة وقفت» twice at launch for a service that had
 * never been up long enough to do anything. The same thing happens on a phone that rebinds accessibility for its
 * own reasons, so the guard is a fix and not a workaround for a runner.
 *
 * <p>The test is the two sides of the line: a destroy inside the window says nothing, a destroy after the service
 * has been up says the notice.
 */
public final class AliveQuietTest {

    private static int passed = 0, failed = 0;

    private static void t(boolean ok, String what) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("BAD  " + what); }
    }

    public static void main(String[] a) {
        long now = 1_000_000L;
        Alive.clear();
        t(Alive.upMs(now) == 0, "a service that was never started has no uptime");
        t(!Alive.worthNoticing(0), "and a death with no uptime is not worth a notice");

        // the rebind: up for a second, then gone
        Alive.start(now);
        t(Alive.upMs(now + 1000) == 1000, "one second up is one second of uptime");
        t(!Alive.worthNoticing(Alive.upMs(now + 1000)), "a rebind inside the window says nothing");
        t(!Alive.worthNoticing(Alive.MIN_UPTIME_TO_NOTICE_MS - 1), "and so does anything just under the window");

        // the real stop: up long enough to have been doing something
        t(Alive.worthNoticing(Alive.MIN_UPTIME_TO_NOTICE_MS), "the window itself is enough");
        Alive.start(now);
        t(Alive.worthNoticing(Alive.upMs(now + 60_000)), "a minute up is a real stop and gets the notice");

        // and stop() clears the uptime, so a second destroy cannot reuse the first one's clock
        Alive.stop(now + 61_000, "DESTROYED");
        t(Alive.upMs(now + 62_000) == 0, "after a stop there is no uptime left to notice");
        t(Alive.stopSentence(now + 62_000).contains("وقفت"), "and the sentence is still available for the report");

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
