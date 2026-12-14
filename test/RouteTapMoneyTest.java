import ai.ingobia.voice.RouteTap;
import ai.ingobia.voice.SafetyGate;

/**
 * A route tap does not land in an app that holds money.
 *
 * <p>The live tap path had no money rule at all: the floating bubble hid on a money screen and the spoken sentence
 * was checked by MoneyGuard, but the tap that a route performs went through RouteTap.decide with nothing money-shaped
 * in it. An outside review measured the gap (plan row 120, docs/TECH-AUDIT.md), and this is the rule on the live path.
 */
public final class RouteTapMoneyTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static SafetyGate.Node node(String label, String cls) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.label = label;
        n.id = "com.bank.app:id/send";
        n.cls = cls;
        n.clickable = true;
        return n;
    }

    public static void main(String[] a) {
        String why = RouteTap.decide("com.bank.app", "com.bank.app", "button", node("تحويل", "android.widget.Button"));
        ok("a tap into a money app is refused on the live gate: " + why, "MONEY_APP".equals(why));
        ok("and he is told why, not given a silent stop",
                RouteTap.refused("MONEY_APP").indexOf("فلوس") >= 0);

        String ok2 = RouteTap.decide("com.whatsapp", "com.whatsapp", "button",
                node("التالي", "android.widget.Button"));
        // the money rule must not fire outside a money app; whether this particular node passes the rest of the gate
        // is SafetyGate's business and is tested where it lives
        ok("the money rule does not fire for an ordinary app: " + ok2, !"MONEY_APP".equals(ok2));

        String other = RouteTap.decide("com.whatsapp", "com.other.app", "button",
                node("التالي", "android.widget.Button"));
        ok("and a different app is still WRONG_APP: " + other, "WRONG_APP".equals(other));

        String moving = RouteTap.decide("com.whatsapp", "com.whatsapp", "button",
                node("التالي", "android.widget.Button"), true);
        ok("a screen that moved since the last step refuses the tap: " + moving, "MOVING_SCREEN".equals(moving));
        ok("and he is told to wait rather than given a silent stop",
                RouteTap.refused("MOVING_SCREEN").indexOf("تتحرك") >= 0);

        ok("nothing refused means no sentence: " + RouteTap.refused(""),
                RouteTap.refused("").length() == 0);
        ok("an unknown code still gets a sentence", RouteTap.refused("SOMETHING").length() > 0);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
