import ai.ingobia.voice.Chain;

/**
 * The three-stage chain: the weakest link decides, and nothing is ever averaged.
 */
public class ChainTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // everything holds: it goes ahead, and the log still names the weakest stage
        Chain.Decision good = Chain.decide(0.92, 0.88, Boolean.TRUE);
        ok("a clean chain goes ahead", good.ok);
        ok("and names a weakest link anyway", good.weakest.length() > 0);
        ok("nothing to say when it held", good.said().length() == 0);

        // the case the whole class exists for: a confident reading of a target that is not confident
        Chain.Decision split = Chain.decide(0.95, 0.40, Boolean.TRUE);
        ok("a high understanding does not carry a low target", !split.ok);
        ok("and the refusal names the target", Chain.TARGET.equals(split.weakest));
        ok("it is not an average", Math.round((0.95 + 0.40) / 2 * 100) != Math.round(split.understand * 100)
                && split.understand == 0.95);
        ok("the sentence is about the target, not about hearing", split.said().equals(Chain.NOT_FOUND));

        // an unreadable sentence stops before anything else is looked at
        Chain.Decision unheard = Chain.decide(0.30, 0.99, Boolean.TRUE);
        ok("a low understanding stops", !unheard.ok && Chain.UNDERSTAND.equals(unheard.weakest));
        ok("and says it did not hear him", unheard.said().equals(Chain.NOT_SURE));

        // an action that ran but was not verified is not a success
        Chain.Decision unverified = Chain.decide(0.90, 0.90, null);
        ok("an unverified landing is not a success", !unverified.ok);
        ok("and the notification says exactly that", unverified.said().equals(Chain.NOT_VERIFIED));
        Chain.Decision failed = Chain.decide(0.90, 0.90, Boolean.FALSE);
        ok("a landing that did not happen is not a success", !failed.ok);
        ok("and it is named as the weakest link", Chain.LANDING.equals(failed.weakest));

        // the log line carries the three numbers
        String line = good.line();
        ok("the log line has all three", line.indexOf("فهم") >= 0 && line.indexOf("هدف") >= 0
                && line.indexOf("نتيجة") >= 0);
        ok("the log line names the weakest link", line.indexOf(good.weakest) >= 0);

        System.out.println("ChainTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
