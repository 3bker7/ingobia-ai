import ai.ingobia.voice.Postcondition;

/**
 * Typed postconditions: each kind of action is checked by its own evidence, and nothing unverified is ever
 * reported as success.
 */
public class PostconditionTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // navigation: the destination is there, or it is not
        ok("a destination that is there is verified",
                Postcondition.navigation(true, true) == Postcondition.VERIFIED);
        ok("a destination that is not there failed",
                Postcondition.navigation(false, true) == Postcondition.FAILED);
        ok("an unreadable screen is unverified, not a success",
                Postcondition.navigation(true, false) == Postcondition.UNVERIFIED);

        // toggle: the state he asked for, whatever it was before
        ok("a switch that flipped is verified",
                Postcondition.toggle(true, Boolean.TRUE) == Postcondition.VERIFIED);
        ok("a switch that did not flip failed",
                Postcondition.toggle(true, Boolean.FALSE) == Postcondition.FAILED);
        ok("an unreadable switch is unverified",
                Postcondition.toggle(true, null) == Postcondition.UNVERIFIED);

        // message: in the thread AND the box empty
        ok("a message in the thread with an empty box is verified",
                Postcondition.message(true, true, true) == Postcondition.VERIFIED);
        ok("a typed message still in the box is a failure",
                Postcondition.message(false, false, true) == Postcondition.FAILED);
        ok("a message in the thread but text left in the box is a failure",
                Postcondition.message(true, false, true) == Postcondition.FAILED);
        ok("an unreadable chat is unverified",
                Postcondition.message(true, true, false) == Postcondition.UNVERIFIED);

        // call: a call, not a dialler
        ok("a connected call is verified", Postcondition.call(Integer.valueOf(2), true) == Postcondition.VERIFIED);
        ok("a ringing phone is not a completed call",
                Postcondition.call(Integer.valueOf(1), true) == Postcondition.FAILED);
        ok("an unreadable call state is unverified",
                Postcondition.call(null, true) == Postcondition.UNVERIFIED);

        // launch: the package in front
        ok("the right app in front is verified",
                Postcondition.launch("com.whatsapp", "com.whatsapp") == Postcondition.VERIFIED);
        ok("another app in front failed",
                Postcondition.launch("com.android.chrome", "com.whatsapp") == Postcondition.FAILED);
        ok("no readable package is unverified",
                Postcondition.launch("", "com.whatsapp") == Postcondition.UNVERIFIED);

        // the notification, and the rule about learning
        ok("verified says it happened", Postcondition.said(Postcondition.VERIFIED).length() > 0);
        ok("failed says it did not", Postcondition.said(Postcondition.FAILED).length() > 0);
        ok("unverified says it is not known, and never claims success",
                Postcondition.said(Postcondition.UNVERIFIED).indexOf("مش متأكد") >= 0);
        ok("only a verified action is learnable", Postcondition.learnable(Postcondition.VERIFIED)
                && !Postcondition.learnable(Postcondition.FAILED)
                && !Postcondition.learnable(Postcondition.UNVERIFIED));
        ok("a typed-but-not-sent message is never learnable",
                !Postcondition.learnable(Postcondition.message(false, false, true)));

        // the codes the decision line uses
        ok("the codes are the three states", "verified".equals(Postcondition.code(Postcondition.VERIFIED))
                && "failed".equals(Postcondition.code(Postcondition.FAILED))
                && "unverified".equals(Postcondition.code(Postcondition.UNVERIFIED)));
        ok("the kinds have names", Postcondition.kindName(Postcondition.MESSAGE).equals("message"));

        System.out.println("PostconditionTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
