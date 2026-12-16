import ai.ingobia.voice.Mic;

/** Nothing is heard unless he presses, and letting go closes the ear. */
public final class MicGateTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("closed with nothing pressed", Mic.OFF.equals(Mic.mode(false, false)) && !Mic.listening(false, false));
        ok("open while he holds it", Mic.ONCE.equals(Mic.mode(false, true)) && Mic.listening(false, true));
        ok("always-on is his own choice and wins", Mic.CONTINUOUS.equals(Mic.mode(true, false)) && Mic.listening(true, false));

        // --- the gate the service reads
        ok("the engine opens on a press", Mic.mayOpen(false, true));
        ok("and does not open after he lets go", !Mic.mayOpen(false, false));
        ok("always-on keeps it open with nothing pressed", Mic.mayOpen(true, false));
        ok("and a stopped service is closed even with always-on", !Mic.mayOpen(false, false));

        // --- what the screen says
        ok("the closed line says it is closed: " + Mic.closedLine(), Mic.closedLine().contains("مش سامع"));
        ok("holding says it hears him", Mic.openLine(false, true).contains("سامع"));
        ok("nothing pressed says it hears nothing", Mic.openLine(false, false).contains("مش سامع"));
        ok("the warning about always-on is there with its price",
                Mic.WARN.contains("بيغلط") && Mic.WARN.contains("بيسخّن"));

        System.out.println("MicGateTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
