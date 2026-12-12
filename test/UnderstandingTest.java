import ai.ingobia.voice.Understanding;

/**
 * The trained path is optional and off by default, and every reason to fall back is a test here: a switch
 * that is off, a model that did not load, a hot phone, a slow answer, an empty one and an unsure one. The
 * rules answering is never a silent event: each case writes its own code.
 */
public class UnderstandingTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Understanding.Guess g(String intent, double score) {
        return new Understanding.Guess(intent, score);
    }

    public static void main(String[] a) {
        Understanding.Guess sure = g("CALL", 0.82);
        Understanding.Guess unsure = g("CALL", 0.31);

        ok("off by default: the rules answer",
                Understanding.decide(false, true, sure, 5, false).path == Understanding.RULES);
        ok("and it says the switch is off", "OFF".equals(Understanding.decide(false, true, sure, 5, false).code));
        ok("no model loaded: the rules answer",
                Understanding.decide(true, false, sure, 5, false).path == Understanding.RULES);
        ok("and it says there is no model", "NO_MODEL".equals(Understanding.decide(true, false, sure, 5, false).code));
        ok("a hot phone: the rules answer", !Understanding.decide(true, true, sure, 5, true).model());
        ok("and it says the phone is hot", "HOT".equals(Understanding.decide(true, true, sure, 5, true).code));
        ok("a slow answer: the rules answer",
                !Understanding.decide(true, true, sure, Understanding.BUDGET_MS + 1, false).model());
        ok("an answer inside the budget is used",
                Understanding.decide(true, true, sure, Understanding.BUDGET_MS, false).model());
        ok("an empty answer falls back", !Understanding.decide(true, true, g("", 0.9), 5, false).model());
        ok("an unsure answer falls back", !Understanding.decide(true, true, unsure, 5, false).model());
        ok("and it says it was under the threshold",
                "LOW".equals(Understanding.decide(true, true, unsure, 5, false).code));
        ok("a sure, quick, cool answer is the model's",
                Understanding.decide(true, true, sure, 20, false).model());
        ok("a null answer is not a crash and not a model",
                !Understanding.decide(true, true, null, 5, false).model());

        // the log line carries the path, the time and the score, which is how the threshold gets set later
        String used = Understanding.decide(true, true, sure, 40, false).line();
        ok("the line names the model path", used.indexOf("الموديل") >= 0);
        ok("the line carries the score", used.indexOf("82%") >= 0);
        ok("the line carries the time", used.indexOf("40") >= 0);
        String fell = Understanding.decide(true, true, unsure, 12, false).line();
        ok("a fallback line still carries the model's score", fell.indexOf("31%") >= 0);
        ok("a fallback line says why", fell.indexOf("تحت الحد") >= 0);
        ok("the off line says the switch is off",
                Understanding.decide(false, false, null, 0, false).line().indexOf("المفتاح مقفول") >= 0);
        ok("the no-model line is different from the off line",
                !Understanding.decide(true, false, null, 0, false).line()
                        .equals(Understanding.decide(false, false, null, 0, false).line()));

        System.out.println("UnderstandingTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
