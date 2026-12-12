import ai.ingobia.voice.Retrieve;

/** The intent picks the slice, the slice grows one ring at a time, and the floor never moves. */
public class RetrieveTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String[] a, String v) {
        for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return true;
        return false;
    }

    public static void main(String[] a) {
        ok("a call needs contacts and not the app index",
                Retrieve.includes("CALL", 0, Retrieve.CONTACTS) && !Retrieve.includes("CALL", 0, Retrieve.APP_INDEX));
        ok("a call never gathers routes", !Retrieve.includes("CALL", 2, Retrieve.ROUTES));
        ok("opening an app needs the app list and not contacts",
                Retrieve.includes("OPEN", 0, Retrieve.APPS) && !Retrieve.includes("OPEN", 2, Retrieve.CONTACTS));
        ok("a status needs its route and the accessibility state, not contacts",
                Retrieve.includes("STATUS", 0, Retrieve.STATUS_ROUTE)
                        && Retrieve.includes("STATUS", 0, Retrieve.ACCESSIBILITY)
                        && !Retrieve.includes("STATUS", 2, Retrieve.CONTACTS));
        ok("a send needs contacts and the route, not the app index",
                Retrieve.includes("SEND", 0, Retrieve.CONTACTS) && Retrieve.includes("SEND", 0, Retrieve.ROUTES)
                        && !Retrieve.includes("SEND", 2, Retrieve.APP_INDEX));
        ok("a clock needs only time", Retrieve.slice("CLOCK", 0).length == 1
                && Retrieve.includes("CLOCK", 0, Retrieve.TIME));

        ok("ASK gathers nothing", Retrieve.slice("ASK", 0).length == 0 && Retrieve.ringsFor("ASK") == 0);
        ok("CANNOT gathers nothing", Retrieve.slice("CANNOT", 2).length == 0);
        ok("an unknown intent gathers nothing", Retrieve.slice("NONSENSE", 0).length == 0);

        String[] intents = {"CALL", "OPEN", "STATUS", "SEND", "CLOCK"};
        boolean monotone = true;
        for (int i = 0; i < intents.length; i++) {
            for (int r = 0; r < Retrieve.RINGS - 1; r++) {
                String[] narrow = Retrieve.slice(intents[i], r);
                String[] wide = Retrieve.slice(intents[i], r + 1);
                for (int k = 0; k < narrow.length; k++) if (!has(wide, narrow[k])) monotone = false;
            }
        }
        ok("every wider ring contains the narrower one", monotone);

        ok("a confident answer does not widen", !Retrieve.shouldWiden(0.9, 0.70, "CALL", 0));
        ok("a failed slice widens", Retrieve.shouldWiden(0.4, 0.70, "CALL", 0));
        ok("the last ring does not widen further", !Retrieve.shouldWiden(0.4, 0.70, "CALL", Retrieve.RINGS - 1));
        ok("an unknown intent cannot widen", !Retrieve.shouldWiden(0.1, 0.70, "ASK", 0));
        ok("widen stops at the last ring", Retrieve.widen("CALL", 9) == Retrieve.RINGS - 1);
        ok("widen advances one ring", Retrieve.widen("CALL", 0) == 1);
        ok("the same floor decides every ring",
                Retrieve.shouldWiden(0.69, 0.70, "SEND", 0) && !Retrieve.shouldWiden(0.71, 0.70, "SEND", 0));
        ok("the log line names the ring and the slices",
                Retrieve.line("CALL", 0).indexOf("contacts") > 0 && Retrieve.line("CALL", 0).indexOf("0") > 0);

        System.out.println("RetrieveTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
