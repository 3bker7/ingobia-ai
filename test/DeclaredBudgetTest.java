import ai.ingobia.voice.Budget;
import ai.ingobia.voice.Touch;

/**
 * The declared budget: nothing acts before it is declared, running out is a refusal with a sentence, and an
 * action kind with no declaration does not run at all.
 */
public class DeclaredBudgetTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        Budget b = new Budget();
        b.reset(1000L);

        // nothing is allowed before a budget is declared
        ok("no declaration means no action", !b.allows(Touch.TAP, false, 1100L));
        ok("and the refusal is a sentence", b.refusal(Touch.TAP).length() > 0);

        b.declare(new Budget.Declared(2, 2, 3000L, "خلص الوقت المسموح"));
        ok("a declared read is allowed", b.allows(Touch.TAP, false, 1200L));
        b.attempt(Budget.TAP, false);
        ok("one gesture used, the next is still allowed", b.allows(Touch.TAP, false, 1300L));
        b.attempt(Budget.TAP, false);
        ok("two gestures used is the whole allowance", !b.allows(Touch.TAP, false, 1400L));
        ok("the refusal is the one that was declared", b.refusal(Touch.TAP).equals("خلص الوقت المسموح"));

        // an irreversible action has no retries whatever the declared count says
        Budget b2 = new Budget();
        b2.reset(1000L);
        b2.declare(new Budget.Declared(2, 3, 3000L, "خلص"));
        ok("an irreversible tap may not run on the declared allowance", !b2.allows(Touch.TAP, true, 1100L));

        // a kind nobody declared does not run
        ok("an undeclared action kind does not run", !b2.allows(99, false, 1100L));
        ok("and it says so rather than hanging", b2.refusal(99).length() > 0);

        // the wall clock ends it
        Budget b3 = new Budget();
        b3.reset(1000L);
        b3.declare(new Budget.Declared(5, 5, 1000L, "خلص"));
        ok("inside the wall clock it is allowed", b3.allows(Touch.TAP, false, 1500L));
        ok("past the wall clock it is not", !b3.allows(Touch.TAP, false, 2100L));

        System.out.println("DeclaredBudgetTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
