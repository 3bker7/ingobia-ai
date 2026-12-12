import ai.ingobia.voice.Format;

/**
 * Two rules, unequal on purpose: the status is bold, the message is untouched. Written before either was wired.
 */
public class FormatTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    public static void main(String[] a) {
        eq("a status is wrapped in asterisks", Format.forStatus("صلي على النبي"), "*صلي على النبي*");
        eq("and it is not wrapped twice", Format.forStatus("*صلي على النبي*"), "*صلي على النبي*");
        eq("an empty status stays empty", Format.forStatus(""), "");
        eq("null stays empty", Format.forStatus(null), "");
        eq("spaces alone are not wrapped", Format.forStatus("   "), "   ");

        eq("a message is sent exactly as said", Format.forMessage("انا في الطريق"), "انا في الطريق");
        eq("a message with an asterisk is not touched", Format.forMessage("٥ * ٣ = ١٥"), "٥ * ٣ = ١٥");
        eq("a message is never wrapped even if it looks like markup",
                Format.forMessage("*اهلا*"), "*اهلا*");
        eq("an empty message stays empty", Format.forMessage(""), "");

        eq("the confirmation shows the words without the markers",
                Format.shown("*صلي على النبي*"), "صلي على النبي");
        eq("and a plain message is shown as it is", Format.shown("انا في الطريق"), "انا في الطريق");

        String marked = Format.forStatus("صلي على النبي");
        boolean lookalike = false;
        for (int i = 0; i < marked.length(); i++) {
            char c = marked.charAt(i);
            // the mathematical alphabet that fakes bold lives outside the basic plane, so it arrives as a pair
            if (c >= '\uD800' && c <= '\uDFFF') lookalike = true;
            if (c >= '\uFF21' && c <= '\uFF5A') lookalike = true;
        }
        ok("bold does not swap the letters for lookalikes", !lookalike);
        ok("the words survive the markup", Format.shown(marked).equals("صلي على النبي"));

        ok("the status is bold", Format.STATUS_BOLD);
        ok("an ordinary message is never styled", !Format.MESSAGE_STYLED);

        System.out.println("FormatTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
