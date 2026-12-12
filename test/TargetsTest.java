import ai.ingobia.voice.Targets;

/**
 * The three outcomes of a spoken name, held apart: nobody, exactly one, more than one.
 * The rule is his, and the test is written so a path that starts guessing between two people goes red.
 */
public class TargetsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("nobody fits -> NONE", Targets.decide(false, false) == Targets.NONE);
        ok("one person -> ONE, no question asked", Targets.decide(true, false) == Targets.ONE);
        ok("more than one -> ASK", Targets.decide(true, true) == Targets.ASK);
        ok("a name too close to call is a question, not a best guess",
                Targets.decide(true, true) != Targets.ONE);

        ok("only ONE acts", Targets.acts(Targets.ONE)
                && !Targets.acts(Targets.ASK) && !Targets.acts(Targets.NONE));
        ok("only ASK asks", Targets.asks(Targets.ASK)
                && !Targets.asks(Targets.ONE) && !Targets.asks(Targets.NONE));
        ok("nothing acts and nothing asks for NONE",
                !Targets.acts(Targets.NONE) && !Targets.asks(Targets.NONE));

        ok("the one case says nothing at all", Targets.said(Targets.ONE, "محمود").length() == 0);
        ok("nobody says the name back", Targets.said(Targets.NONE, "محمود").indexOf("محمود") >= 0);
        ok("and says it was not found", Targets.said(Targets.NONE, "محمود").indexOf("مش لاقي") >= 0);
        ok("no name is its own sentence", Targets.said(Targets.NONE, " ").equals("مفيش اسم"));
        ok("more than one is a question, not a statement",
                Targets.said(Targets.ASK, "محمود").indexOf("مين فيهم") >= 0);
        ok("and the question names who he said", Targets.said(Targets.ASK, "محمود").indexOf("محمود") >= 0);
        ok("an empty name still asks a question", Targets.said(Targets.ASK, "").indexOf("مين فيهم") >= 0);

        ok("the three codes are distinct", !Targets.code(Targets.NONE).equals(Targets.code(Targets.ONE))
                && !Targets.code(Targets.ONE).equals(Targets.code(Targets.ASK))
                && !Targets.code(Targets.NONE).equals(Targets.code(Targets.ASK)));
        ok("the codes are tokens, not sentences", Targets.code(Targets.ASK).indexOf(' ') < 0);

        System.out.println("TargetsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
