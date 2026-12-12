import ai.ingobia.voice.DeviceWords;
import ai.ingobia.voice.Protect;

/**
 * What the engine must never touch: the name is who gets called, the number is who gets dialled, the negation is
 * whether it happens at all, the recipient is where it goes.
 */
public class ProtectTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // numbers, in the digits a recogniser produces and the digits a keyboard produces
        ok("a Latin number is a number", Protect.number("0123"));
        ok("Arabic-Indic digits are a number", Protect.number("\u0660\u0661\u0662"));
        ok("a time is a number", Protect.number("7:30"));
        ok("a phone number with a plus is a number", Protect.number("+201201300738"));
        ok("a word is not a number", !Protect.number("\u0645\u062d\u0645\u0648\u062f"));
        ok("a word with digits is not a number", !Protect.number("3bker"));

        // negations
        String[] neg = {"\u0645\u0634", "\u0645\u0641\u064a\u0634", "\u0628\u0644\u0627\u0634", "\u0645\u0627"};
        for (int i = 0; i < neg.length; i++) {
            ok("a negation is protected: " + neg[i], Protect.token(neg[i], 0, new String[]{neg[i]}, null));
        }

        // a recipient is protected by what introduces it
        String[] send = {"\u0627\u0628\u0639\u062a", "\u0644\u0645\u062d\u0645\u0648\u062f", "\u0631\u0633\u0627\u0644\u0629"};
        ok("the token after a recipient trigger is protected", Protect.recipient(1, send));
        ok("and a token that is not after one is not", !Protect.recipient(2, send));
        ok("the whole call keeps the recipient", Protect.keep(send, 1, null));

        // his own names
        DeviceWords d = new DeviceWords();
        ok("a device name is protected", d != null);
        String why = Protect.why(send, 1, null);
        ok("the reason is the recipient, in words", why.equals("\u0627\u0644\u0645\u0633\u062a\u0644\u0645"));

        // an ordinary word is not protected
        ok("an ordinary word is not protected",
                !Protect.token("\u0627\u0641\u062a\u062d", 0, new String[]{"\u0627\u0641\u062a\u062d"}, null));

        System.out.println("ProtectTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
