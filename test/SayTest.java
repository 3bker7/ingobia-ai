import ai.ingobia.voice.Say;

/**
 * The app speaks states, never orders - but a sentence that reports what happened must reach the speaker.
 *
 * <p>Owner's review of every screen, 19 December: «كتبت الرسالة بس ماقدرتش أبعت — ابعت من هناك» was replaced with
 * «مش متأكد من اللي اتقال — مش هعمل حاجة» before it was spoken, so he heard that nothing happened and could not
 * tell the message was written and not sent. The microphone can only pick up an order, and an order starts with the
 * verb.
 */
public final class SayTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        // the report is spoken as it is
        String report = "كتبت الرسالة بس ماقدرتش أبعت — ابعت من هناك";
        ok("a report that carries a command word is spoken as it is", Say.safe(report).equals(report));
        // an order is still replaced, whatever it says
        ok("«ابعت رسالة لماما» is not spoken", !Say.safe("ابعت رسالة لماما").contains("ماما"));
        ok("«كلم ماما» is not spoken", !Say.safe("كلم ماما").contains("ماما"));
        ok("«افتح الواتساب» is not spoken", !Say.safe("افتح الواتساب").contains("الواتساب"));
        // a state that happens to contain a command word is a state
        ok("«بتتكلم معايا» is a state", Say.safe("بتتكلم معايا").equals("بتتكلم معايا"));
        ok("«الرسالة اتكتبت ومتبعتتش» is a state", Say.safe("الرسالة اتكتبت ومتبعتتش").equals("الرسالة اتكتبت ومتبعتتش"));
        // nothing at all still gets an answer
        ok("an empty line is answered", Say.safe("").length() > 0);
        ok("and a missing one too", Say.safe(null).length() > 0);

        System.out.println("SayTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
