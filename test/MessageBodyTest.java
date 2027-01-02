import ai.ingobia.voice.Addressed;

/**
 * The message that would be sent is what he wants said, not the sentence that asked for it.
 *
 * <p>Found 2 January 2027, sweeping the send family: «قول لماما إني جاي» was read with the body starting at the first
 * marker in the sentence - «قول» - which in that sentence is the command, not the message. The confirmation would have
 * shown «هبعت لماما: قول لماما إني جاي», and mama would have received the whole instruction. The marker only starts the
 * body when it comes after the person he named.
 *
 * <p>What is held too: a sentence with no message in it stays empty («قول لمحمود» has nothing to say), so the gate can
 * ask instead of sending an empty message.
 */
public final class MessageBodyTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        String[][] bodies = {
            {"قول لماما إني جاي", "إني جاي"},
            {"قول لماما إن العشا جاهز", "إن العشا جاهز"},
            {"ابعت رسالة لمحمود إني هتأخر", "إني هتأخر"},
            {"ابعت واتساب لبابا إنه يجي", "إنه يجي"},
            {"ابعت لمحمود إني هتأخر", "إني هتأخر"},
            {"ابعت رسالة لـ«أحمد» إني وصلت", "إني وصلت"},
        };
        for (int i = 0; i < bodies.length; i++) {
            String got = Addressed.body(bodies[i][0]);
            ok(got.equals(bodies[i][1]), "«" + bodies[i][0] + "» carries «" + bodies[i][1] + "», got: [" + got + "]");
            ok(!got.contains("قول ") && !got.contains("ابعت"), "and it carries none of the command: [" + got + "]");
            ok(!got.contains("ماما") && !got.contains("محمود") && !got.contains("بابا") && !got.contains("احمد"),
                    "and none of the name: [" + got + "]");
        }

        // a sentence with nothing to say stays empty: the gate asks rather than sending an empty message
        String[] nothing = {"قول لمحمود", "ابعت رسالة لمحمود", "ابعت رسالة لمحمود بكرة", "ابعت رسالة"};
        for (int i = 0; i < nothing.length; i++) {
            String got = Addressed.body(nothing[i]);
            ok(got.length() == 0, "«" + nothing[i] + "» has nothing to pass on: [" + got + "]");
        }

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
