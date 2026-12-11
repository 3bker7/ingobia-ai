import ai.ingobia.voice.Action;
import ai.ingobia.voice.Actions;

import java.util.ArrayList;
import java.util.List;

/**
 * What the confirmation screen says for a message and for a call: the name and the words exactly as they
 * will be sent, and never a number for a person.
 */
public class SendConfirmTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    static Action send(String name, String body) {
        List<String> args = new ArrayList<String>();
        if (body.length() > 0) args.add(body);
        return new Action(Action.SEND, name, args);
    }

    public static void main(String[] a) {
        // ---- the name and the text, exactly as they will be sent ----
        String line = Actions.describe(send("محمود", "أنا في الطريق، هتأخر ١٠ دقايق؟"), "محمود", "01012345678");
        ok("the confirmation names the person", has(line, "محمود"));
        ok("and carries the words exactly", has(line, "أنا في الطريق، هتأخر ١٠ دقايق؟"));
        ok("it never shows the number", !has(line, "01012345678"));
        ok("it says the sending is his", has(line, "إرسال"));

        // ---- the resolved contact wins over what was said, because that is who it goes to ----
        String resolved = Actions.describe(send("محمود", "تمام"), "محمود عبد الرحمن", "01012345678");
        ok("the resolved name is the one shown", has(resolved, "محمود عبد الرحمن"));

        // ---- an empty body is a message with nothing in it, said as such ----
        String empty = Actions.describe(send("سارة", ""), "سارة", "01099999999");
        ok("an empty message does not pretend to have words", !has(empty, "«»"));
        ok("and the person is still named", has(empty, "سارة"));

        // ---- a call: the name, never the number ----
        Action call = new Action(Action.CALL, "ماما", new ArrayList<String>());
        String callLine = Actions.describe(call, "ماما", "01012345678");
        ok("a call confirmation names the person", has(callLine, "ماما"));
        // a call is the one place the number is shown on purpose: it is the last chance to see that the
        // name and the number belong together before the phone dials
        ok("a call confirmation shows the number so he can check it", has(callLine, "01012345678"));

        System.out.println("SendConfirmTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
