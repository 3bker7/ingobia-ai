import ai.ingobia.voice.ChatIdentity;

import java.util.ArrayList;
import java.util.List;

/**
 * The check that stops a message going to the wrong person.
 *
 * Every case here is a screen: the chat header WhatsApp actually draws, a different contact's chat, and a
 * screen that will not say whose it is. The refusal is the point of the class, so the wrong and the unknown
 * cases are as important as the match.
 */
public class ChatIdentityTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static List<String> screen(String... rows) {
        List<String> l = new ArrayList<String>();
        for (int i = 0; i < rows.length; i++) l.add(rows[i]);
        return l;
    }

    public static void main(String[] a) {
        String number = "+201012345678";
        String name = "سمر";

        // the header shows the name the confirmation named
        ok("a chat with her name is her chat",
                ChatIdentity.check(screen("سمر", "متصل دلوقتي", "اكتب رسالة"), number, name) == ChatIdentity.OK);

        // an unsaved contact shows the number instead, in any of the shapes a phone writes it
        ok("the number in international form",
                ChatIdentity.check(screen("+20 101 234 5678", "اكتب رسالة"), number, name) == ChatIdentity.OK);
        ok("the number without the plus",
                ChatIdentity.check(screen("201012345678", "اكتب رسالة"), number, name) == ChatIdentity.OK);
        ok("the number with the local zero",
                ChatIdentity.check(screen("01012345678", "اكتب رسالة"), number, name) == ChatIdentity.OK);
        ok("the number in Arabic-Indic digits",
                ChatIdentity.check(screen("٠١٠١٢٣٤٥٦٧٨", "اكتب رسالة"), number, name) == ChatIdentity.OK);

        // somebody else's chat: a different number in the header is a stop
        ok("a different number is somebody else",
                ChatIdentity.check(screen("+20 122 222 2222", "اكتب رسالة"), number, name) == ChatIdentity.WRONG);
        ok("a different name is not her chat",
                ChatIdentity.check(screen("محمد حسن", "اكتب رسالة"), number, name) == ChatIdentity.UNKNOWN);

        // a screen that says nothing about whose chat it is: no typing at all
        ok("a screen with no name and no number is unknown",
                ChatIdentity.check(screen("اكتب رسالة", "إرسال"), number, name) == ChatIdentity.UNKNOWN);
        ok("an empty screen is unknown",
                ChatIdentity.check(screen(), number, name) == ChatIdentity.UNKNOWN);

        // a number mentioned in a message further down is not a claim about the header
        ok("a number inside a message does not make it somebody else",
                ChatIdentity.check(screen("سمر", "الرسالة اللي فيها رقم 01099998888", "اكتب رسالة"),
                        number, name) == ChatIdentity.OK);

        // the sentences he hears say what happened, and are not empty
        ok("the wrong-chat sentence is a sentence", ChatIdentity.said(ChatIdentity.WRONG).length() > 15);
        ok("the unknown sentence is a sentence", ChatIdentity.said(ChatIdentity.UNKNOWN).length() > 15);
        ok("an OK verdict has nothing to say", ChatIdentity.said(ChatIdentity.OK).length() == 0);

        System.out.println("ChatIdentityTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
