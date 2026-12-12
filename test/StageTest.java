import ai.ingobia.voice.Stage;

/**
 * The stage record that drives the on-screen label and the timing log. It must not invent a stage, must not keep
 * a stage open when the next one starts, and must name a stage with no words rather than claiming to think.
 */
public class StageTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        Stage.clear();
        ok("nothing is running when nothing started", Stage.current() == null);
        ok("and no words are shown", Stage.label(null).equals(""));

        Stage.begin(Stage.CAPTURING, 1000);
        ok("the open stage is the one that started", Stage.CAPTURING.equals(Stage.current()));
        ok("its words say it is listening", Stage.label(Stage.current()).equals("إنجوبيا بتسمع"));

        Stage.end(Stage.CAPTURING, 1300);
        ok("closing it leaves nothing open", Stage.current() == null);
        ok("and it cost what it cost", Stage.line().contains("capturing=300"));
        ok("the slowest stage is the one just closed", Stage.slowest().equals("capturing 300ms"));

        // a stage that is never closed must not swallow the next one
        Stage.begin(Stage.READING, 2000);
        Stage.begin(Stage.ACTING, 2100);
        ok("a new stage closes the one that was still open", Stage.line().contains("reading=100"));
        ok("and the new one is open", Stage.ACTING.equals(Stage.current()));

        // the two labels that were asked for by name
        Stage.begin(Stage.DECIDING, 3000);
        ok("thinking says thinking", Stage.label(Stage.current()).equals("إنجوبيا بتفكر"));
        Stage.begin(Stage.ACTING, 3100);
        ok("acting says acting", Stage.label(Stage.current()).equals("إنجوبيا بتاخد إجراء"));
        Stage.begin(Stage.WAITING, 3200);
        ok("waiting on a screen says the screen, not thinking",
                Stage.label(Stage.current()).equals("إنجوبيا مستنية الشاشة"));

        // a stage nobody defined is still described honestly
        ok("an unknown stage does not claim to be thinking",
                Stage.label("something-new").equals("إنجوبيا شغالة"));

        // the record is bounded
        Stage.clear();
        for (int i = 0; i < 100; i++) Stage.begin(Stage.READING, 1000 + i);
        ok("the record does not grow without a limit", Stage.size() <= Stage.KEEP);

        // clearing leaves nothing behind
        Stage.clear();
        ok("cleared means nothing open and nothing recorded", Stage.current() == null && Stage.size() == 0);
        ok("and an empty line is still a line", Stage.line().startsWith("STAGES"));

        System.out.println("StageTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
