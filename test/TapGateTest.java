import ai.ingobia.voice.RoutePlan;
import ai.ingobia.voice.RouteTap;
import ai.ingobia.voice.SafetyGate;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * The reviewer's third finding, pinned so it cannot come back: a route's tap is checked against the app that is
 * really in front, and the screen he approves names the thing that will be pressed, not only the sentence about it.
 */
public class TapGateTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static String read(String rel) {
        try {
            return new String(Files.readAllBytes(new File(root(), rel).toPath()), Charset.forName("UTF-8"));
        } catch (Throwable t) {
            return "";
        }
    }

    static SafetyGate.Node button(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable = true;
        n.id = "com.whatsapp:id/menuitem_search";
        n.label = label == null ? "" : label;
        n.cls = "android.widget.ImageButton";
        return n;
    }

    public static void main(String[] a) {
        // --- the gate itself, on the tap the executor actually makes
        ok("the app the plan named, in front: the tap may happen",
                RouteTap.decide("com.whatsapp", "com.whatsapp", "button", button("بحث")).length() == 0);
        ok("another app in front is refused",
                RouteTap.decide("com.whatsapp", "com.android.settings", "button", button("بحث"))
                        .equals("WRONG_APP"));
        ok("an unreadable foreground app is refused",
                RouteTap.decide("com.whatsapp", "", "button", button("بحث")).equals("NO_PACKAGE"));
        ok("a plan with no package is refused",
                RouteTap.decide("", "com.whatsapp", "button", button("بحث")).equals("NO_PACKAGE"));
        ok("no node is refused", RouteTap.decide("com.whatsapp", "com.whatsapp", "button", null).equals("NO_NODE"));
        ok("a field is not navigation",
                RouteTap.decide("com.whatsapp", "com.whatsapp", "field", button("بحث")).equals("NOT_NAVIGATION"));
        ok("an unknown role is not navigation",
                RouteTap.decide("com.whatsapp", "com.whatsapp", "", button("بحث")).equals("NOT_NAVIGATION"));
        ok("a cancel button is never a route step",
                RouteTap.decide("com.whatsapp", "com.whatsapp", "button", button("إلغاء")).equals("NOT_NAVIGATION"));
        ok("every refusal has a sentence that says it stopped",
                RouteTap.refused("WRONG_APP").indexOf("وقفت") >= 0
                        && RouteTap.refused("NOT_NAVIGATION").indexOf("وقفت") >= 0
                        && RouteTap.refused("NO_PACKAGE").indexOf("وقفت") >= 0
                        && RouteTap.refused("ANYTHING").indexOf("وقفت") >= 0);

        // --- the executor reads the real foreground package and passes it to the gate
        String svc = read("src/ai/ingobia/voice/WhatsAppStatusService.java");
        ok("the service source is readable", svc.length() > 0);
        int tapAt = svc.indexOf("public boolean tapIn(");
        ok("tapIn exists", tapAt > 0);
        String tapBody = tapAt < 0 ? "" : svc.substring(tapAt, Math.min(svc.length(), tapAt + 2600));
        ok("tapIn reads the foreground package from the screen", tapBody.indexOf("getPackageName()") > 0);
        ok("and passes it to RouteTap", tapBody.indexOf("RouteTap.decide(expectedPkg, fg") > 0);
        ok("and builds the node through the safety gate", tapBody.indexOf("gateNode(") > 0);
        ok("the route screen hands the plan's package to tapIn",
                read("src/ai/ingobia/voice/ConfirmRoute.java").indexOf("svc.tapIn(plan.pkg") > 0);

        // --- what he approves is what will be pressed: the label from his screen and the id under it
        RoutePlan p = RoutePlan.parse("{\"pkg\":\"com.whatsapp\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"menuitem_search\","
                + "\"expect_id\":\"search_src_text\",\"why\":\"افتح البحث\"}]}");
        ok("the plan parses", p != null);
        String html = p == null ? "" : p.describeForScreenHtml(new String[]{"بحث"});
        ok("the screen shows the label his own app uses", html.indexOf("بحث") >= 0);
        ok("and the id that will be pressed", html.indexOf("menuitem_search") >= 0);
        ok("the route screen uses the version with the id",
                read("src/ai/ingobia/voice/ConfirmRoute.java").indexOf("describeForScreenHtml(") > 0);

        System.out.println("TapGateTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
