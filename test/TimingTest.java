import ai.ingobia.voice.Timing;

/** The two numbers that decide which engine stays: said once, and only when both exist. */
public class TimingTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    public static void main(String[] a) {
        Timing.reset();
        ok("nothing to compare yet", Timing.line().length() == 0);
        ok("and no code either", Timing.code().length() == 0);

        Timing.device(520);
        ok("one number alone is not a comparison", Timing.line().length() == 0);
        ok("but it is a code", Timing.code().equals("DEVICE520MS"));

        Timing.local(340);
        ok("with both, the line names both numbers", has(Timing.line(), "المقارنة"));
        ok("and says which was faster", has(Timing.line(), "أسرع"));
        ok("the code carries both", Timing.code().equals("LOCAL340MS_DEVICE520MS"));

        Timing.reset();
        Timing.local(900);
        Timing.device(300);
        ok("slower is said plainly, not hidden", has(Timing.line(), "أبطأ"));

        Timing.reset();
        Timing.device(0);
        Timing.local(0);
        ok("a zero is not a measurement", Timing.line().length() == 0);

        System.out.println("TimingTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
