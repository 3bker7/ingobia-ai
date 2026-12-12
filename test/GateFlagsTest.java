import ai.ingobia.voice.SafetyGate;

/**
 * The four context flags the gate's rules depend on, and the two rules that were dead because nothing ever
 * assigned them.
 *
 * Before this test, SafetyGate declared dismissable, inForm, inConfirm and destructiveContext and no line in
 * the app ever set one, so R3 never fired for a dialog's own button or a confirmation, and R2 never fired for
 * a field, a form or a destructive row. These cases are written as the screens they come from: a settings
 * form, a delete dialog, and an ordinary list.
 */
public class GateFlagsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static SafetyGate.Node node(String label, boolean clickable) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable("com.example:id/row", label, "");
        n.clickable = clickable;
        n.enabled = true;
        n.visible = true;
        n.navScore = 100;
        return n;
    }

    public static void main(String[] a) {
        // ---- a row inside a form: R2, never tapped
        SafetyGate.Node inForm = node("التالي", true);
        ok("without context the form flag is never set", !inForm.inForm);
        SafetyGate.context(inForm, "", "", "android.widget.LinearLayout android.widget.EditText");
        ok("the form flag is set from the ancestor class", inForm.inForm);
        ok("a row inside a form is R2", SafetyGate.risk(inForm) == SafetyGate.R2);

        // ---- a dialog's own button: R3
        SafetyGate.Node dialogButton = node("تم", true);
        SafetyGate.context(dialogButton, "متأكد إنك عايز تحذف المحادثة؟", "", "android.app.Dialog");
        ok("a dialog's short answer is dismissable", dialogButton.dismissable);
        ok("a dialog's own button is R3", SafetyGate.risk(dialogButton) == SafetyGate.R3);

        // ---- a destructive row next to a harmless one: only the destructive one is R2
        SafetyGate.Node delete = node("حذف المحادثة", true);
        SafetyGate.context(delete, "", "أرشفة المحادثة", "android.widget.LinearLayout");
        ok("a destructive row is flagged", delete.destructiveContext);
        ok("a destructive row is never tapped", SafetyGate.risk(delete) != SafetyGate.R1);

        // ---- and the ordinary screen stays navigable: no flag, still R1
        SafetyGate.Node plain = node("الإعدادات", true);
        SafetyGate.context(plain, "الإعدادات", "الواي فاي", "android.widget.LinearLayout");
        ok("an ordinary row is not flagged as a form", !plain.inForm);
        ok("an ordinary row is not flagged as destructive", !plain.destructiveContext);
        ok("an ordinary row is not a dialog answer", !plain.dismissable);

        // ---- a confirmation screen outside a dialog is not a confirmation of the node
        SafetyGate.Node listRow = node("متابعة", true);
        SafetyGate.context(listRow, "هل انت متأكد", "", "android.widget.FrameLayout");
        ok("a confirm question outside a dialog does not make the row a dialog button", !listRow.dismissable);

        System.out.println("GateFlagsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
