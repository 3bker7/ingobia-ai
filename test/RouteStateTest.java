import ai.ingobia.voice.RouteState;

/**
 * The two halves of the S3 rule, pinned so a refactor cannot quietly lose either: three successes in one
 * sitting are one session, and even a CONFIRMED route still needs his press.
 */
public class RouteStateTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // one sitting, three observations, one token: it stays OBSERVED
        int state = RouteState.PROPOSED;
        int sessions = 0;
        for (int i = 0; i < 5; i++) {
            boolean fresh = RouteState.newSession("token-a", "token-a");   // the same session
            state = RouteState.afterObservation(state, sessions, fresh);
            if (state != RouteState.CONFIRMED && fresh) sessions++;
        }
        ok("five successes in one sitting do not confirm a route", state != RouteState.CONFIRMED);
        ok("and the session count stayed at one", sessions <= 1);

        // three separate sessions confirm it
        int s2 = RouteState.PROPOSED;
        int n2 = 0;
        String[] tokens = {"t1", "t2", "t3"};
        String stored = "";
        for (int i = 0; i < tokens.length; i++) {
            boolean fresh = RouteState.newSession(stored, tokens[i]);
            s2 = RouteState.afterObservation(s2, n2, fresh);
            if (fresh) n2++;
            stored = tokens[i];
        }
        ok("three separate sessions confirm a route", s2 == RouteState.CONFIRMED);
        ok("and it took three of them", n2 == RouteState.CONFIRM_SESSIONS);

        // the same token twice in a row is not a new session
        ok("a repeated token is not a new session", !RouteState.newSession("t1", "t1"));
        ok("a different token is", RouteState.newSession("t1", "t2"));
        ok("nothing stored is a new session", RouteState.newSession("", "t1"));

        // a confirmed route still needs his press
        ok("a confirmed route still needs his press",
                !RouteState.mayAct(RouteState.CONFIRMED, false) && RouteState.mayAct(RouteState.CONFIRMED, true));
        ok("an observed route needs it too",
                !RouteState.mayAct(RouteState.OBSERVED, false) && RouteState.mayAct(RouteState.OBSERVED, true));
        ok("a proposed route cannot act at all", !RouteState.mayAct(RouteState.PROPOSED, true));
        ok("a suspended route cannot act", !RouteState.mayAct(RouteState.SUSPENDED, true));
        ok("both usable states are asked for confirmation",
                RouteState.needsConfirmation(RouteState.OBSERVED) && RouteState.needsConfirmation(RouteState.CONFIRMED));

        // an app update drops it back
        ok("an app update drops a confirmed route", RouteState.afterAppUpdate(RouteState.CONFIRMED) == RouteState.PROPOSED);
        ok("and an observed one", RouteState.afterAppUpdate(RouteState.OBSERVED) == RouteState.PROPOSED);

        System.out.println("RouteStateTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
