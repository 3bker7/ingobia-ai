import ai.ingobia.voice.Dest;
import ai.ingobia.voice.RoutePlan;
import ai.ingobia.voice.RouteState;
import ai.ingobia.voice.RouteTap;
import ai.ingobia.voice.SafetyGate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * The four findings of the external review (S1-S4), each one a test that would have failed before the fix.
 *
 * Two kinds live here. Where the decision is pure it is called directly, so the test is about behaviour.
 * Where the decision sits inside an Android service that cannot run in this JVM (the tap itself, the status
 * screen), the test reads the source and holds the line that was crossed: that is a guard against the code
 * drifting back, not proof that the phone behaves - the report says which is which.
 */
public class ReviewTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    /** The body of one method, from its signature to the closing brace of its own indentation. */
    static String body(String src, String signature, String nextSignature) {
        int at = src.indexOf(signature);
        if (at < 0) return "";
        int end = nextSignature == null ? src.length() : src.indexOf(nextSignature, at + signature.length());
        if (end < 0) end = src.length();
        return src.substring(at, end);
    }

    static SafetyGate.Node node(String id, String label, String cls, boolean clickable) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.id = id;
        n.label = label;
        n.cls = cls;
        n.clickable = clickable;
        n.navScore = 0;                       // a route does not bring a navigation score, and must not need one
        return n;
    }

    public static void main(String[] a) throws Exception {
        // ---- S1: a plan's tap passes the safety classes, and the screen shows the id it presses ----
        SafetyGate.Node nav = node("com.app:id/btn_search", "بحث", "android.widget.Button", true);
        ok("S1 a plain navigation button may be pressed",
                RouteTap.decide("com.app", "com.app", "button", nav).length() == 0);
        SafetyGate.Node send = node("com.app:id/send", "إرسال", "android.widget.Button", true);
        ok("S1 a send button is refused whatever the plan says",
                RouteTap.decide("com.app", "com.app", "button", send).equals("RISK_R3"));
        SafetyGate.Node del = node("com.app:id/delete", "حذف", "android.widget.ImageButton", true);
        ok("S1 a delete control is refused", RouteTap.decide("com.app", "com.app", "image", del).equals("RISK_R3"));
        SafetyGate.Node pay = node("com.app:id/pay", "دفع", "android.widget.Button", true);
        ok("S1 a payment button is refused", RouteTap.decide("com.app", "com.app", "button", pay).equals("RISK_R3"));
        SafetyGate.Node okBtn = node("com.app:id/ok", "موافق", "android.widget.Button", true);
        ok("S1 a confirmation word is refused", RouteTap.decide("com.app", "com.app", "button", okBtn).equals("RISK_R3"));
        SafetyGate.Node cancel = node("com.app:id/cancel", "إلغاء", "android.widget.Button", true);
        ok("S1 a cancel button is refused", RouteTap.decide("com.app", "com.app", "button", cancel).equals("NOT_NAVIGATION"));
        SafetyGate.Node field = node("com.app:id/box", "", "android.widget.EditText", true);
        field.editable = true;
        ok("S1 a text field is refused", RouteTap.decide("com.app", "com.app", "field", field).equals("NOT_NAVIGATION"));
        SafetyGate.Node sw = node("com.app:id/toggle", "تشغيل", "android.widget.Switch", true);
        sw.checkable = true;
        ok("S1 a switch is refused", RouteTap.decide("com.app", "com.app", "switch", sw).equals("NOT_NAVIGATION"));
        SafetyGate.Node blank = node("", "", "android.widget.Button", true);
        ok("S1 an unnamed control is refused", RouteTap.decide("com.app", "com.app", "button", blank).equals("RISK_R2"));
        SafetyGate.Node hidden = node("com.app:id/x", "بحث", "android.widget.Button", true);
        hidden.visible = false;
        ok("S1 a node that is not visible is refused", RouteTap.decide("com.app", "com.app", "button", hidden).length() > 0);
        // and the screen he approves carries the id, not only the model's sentence
        RoutePlan plan = RoutePlan.parse("{\"pkg\":\"com.app\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"btn_search\","
                + "\"expect_id\":\"composer\",\"why\":\"هفتح البحث\"}]}");
        ok("S1 a plan still parses", plan != null);
        ok("S1 the confirmation carries the id it will press",
                plan != null && plan.describeForScreenHtml(null).indexOf("btn_search") >= 0);
        ok("S1 and it still shows his sentence", plan != null && plan.describeForScreen().indexOf("هفتح البحث") >= 0);

        // ---- S2: the app in front is the app the plan was confirmed for ----
        ok("S2 another app in front is refused",
                RouteTap.decide("com.app", "com.android.settings", "button", nav).equals("WRONG_APP"));
        ok("S2 an app that cannot be read is refused",
                RouteTap.decide("com.app", "", "button", nav).equals("NO_PACKAGE"));
        ok("S2 a plan with no package is refused",
                RouteTap.decide("", "com.app", "button", nav).equals("NO_PACKAGE"));
        ok("S2 a null node is refused", RouteTap.decide("com.app", "com.app", "button", null).equals("NO_NODE"));

        // ---- S3: a confirmed route still needs his press, and a session is a real token ----
        ok("S3 a confirmed route does not act on its own", !RouteState.mayAct(RouteState.CONFIRMED, false));
        ok("S3 a confirmed route acts with his press", RouteState.mayAct(RouteState.CONFIRMED, true));
        ok("S3 an observed route still needs his press", !RouteState.mayAct(RouteState.OBSERVED, false));
        ok("S3 a confirmed route needs the confirmation screen", RouteState.needsConfirmation(RouteState.CONFIRMED));
        ok("S3 a proposal never acts", !RouteState.mayAct(RouteState.PROPOSED, true));
        ok("S3 the same session is not a new one", !RouteState.newSession("abc", "abc"));
        ok("S3 a different session is a new one", RouteState.newSession("abc", "def"));
        ok("S3 a route never seen before counts as a new session", RouteState.newSession("", "def"));
        ok("S3 three presses in one session do not confirm",
                RouteState.afterObservation(RouteState.OBSERVED, 2, false) == RouteState.OBSERVED);
        ok("S3 the third separate session confirms",
                RouteState.afterObservation(RouteState.OBSERVED, 2, true) == RouteState.CONFIRMED);

        // ---- S4: opening a confirmation screen is not a result ----
        String runner = read("src/ai/ingobia/voice/Runner.java");
        String statusBody = body(runner, "private static void status(Context ctx", "private static void message(Context ctx");
        ok("S4 the status path exists", statusBody.length() > 0);
        ok("S4 opening the confirmation screen does not report done", statusBody.indexOf("done(true") < 0);
        ok("S4 it says the screen is waiting instead", statusBody.indexOf("اتأكد من الحالة الأول") >= 0);
        String confirm = read("src/ai/ingobia/voice/ConfirmStatus.java");
        ok("S4 the result comes from the screen that posted it", confirm.indexOf("statusResult(") >= 0);
        String listen = read("src/ai/ingobia/voice/ListeningService.java");
        String resultBody = body(listen, "public static void statusResult(", "private void learn(Command c, String said)");
        ok("S4 a failed or cancelled post teaches nothing", resultBody.indexOf("if (!ok") >= 0);
        ok("S4 a real post is learned", resultBody.indexOf("learn(") >= 0);

        // ---- the tap itself: the guard is inside the method that presses ----
        String svc = read("src/ai/ingobia/voice/WhatsAppStatusService.java");
        String tapBody = body(svc, "public boolean tapIn(", "public static boolean alive()");
        ok("S1/S2 the route tap is the one that checks", tapBody.length() > 0);
        ok("S2 the route tap reads the package in front", tapBody.indexOf("getPackageName") >= 0);
        ok("S1 the route tap asks the gate", tapBody.indexOf("RouteTap.decide") >= 0);
        ok("S1 nothing is pressed before the gate answers", tapBody.indexOf("click(target)") > tapBody.indexOf("RouteTap.decide"));
        String walkBody = body(svc, "if (d.code == Walk.PRESS)", "if (d.code == Walk.RETRY)");
        ok("S1 the learned walk presses through the same gate", walkBody.indexOf("RouteTap.decide") >= 0);
        ok("S1 and does not press when it is refused", walkBody.indexOf("RouteTap.refused") >= 0);

        // ---- the confirmation names the target in his words, with the id small underneath ----
        RoutePlan labelled = RoutePlan.parse("{\"pkg\":\"com.app\",\"ask_end\":2,\"steps\":["
                + "{\"tap_id\":\"search_button\",\"expect_id\":\"x\",\"why\":\"هفتح البحث\"},"
                + "{\"tap_id\":\"attach\",\"expect_id\":\"y\",\"why\":\"هفتح المرفقات\"}]}");
        ok("a two-step plan parses", labelled != null);
        String[] labels = {"خانة البحث", ""};
        String shown = labelled == null ? "" : labelled.describeForScreen(labels);
        ok("the confirmation shows the label he can read", shown.indexOf("خانة البحث") >= 0);
        ok("and never a bare view id as the target", shown.indexOf("search_button") < 0);
        String html = labelled == null ? "" : labelled.describeForScreenHtml(labels);
        ok("the id is there, small", html.indexOf("<small>(search_button)</small>") >= 0);
        ok("the label is the bold line", html.indexOf("<b>خانة البحث</b>") >= 0);
        // a control with no name is described by what it is, not by its id
        ok("a nameless icon is named by kind", labelled != null
                && labelled.describeForScreen(labels).indexOf("حاجة بدون اسم على الشاشة") >= 0);
        RoutePlan byRole = RoutePlan.parse("{\"pkg\":\"com.app\",\"ask_end\":1,\"steps\":["
                + "{\"tap_role\":\"image\",\"tap_cell\":\"1,2\",\"expect_id\":\"x\",\"why\":\"هفتح الحاجة\"}]}");
        ok("a nameless icon by role says what it is", byRole != null
                && byRole.describeForScreen(new String[]{""}).indexOf("أيقونة بدون اسم") >= 0);

        // ---- the ring does not read every contact on the main thread ----
        String announcer = read("src/ai/ingobia/voice/CallerAnnouncer.java");
        ok("the ring answers off the main thread", announcer.indexOf("goAsync()") >= 0);
        ok("and asks the phone's index for one number", announcer.indexOf("nameForNumber") >= 0);
        ok("and never reads the whole contact list", announcer.indexOf("Contacts.all") < 0);

        // ---- S6: an id that merely contains a short word is not the destination ----
        List<Dest.Cand> menu = new ArrayList<Dest.Cand>();
        menu.add(new Dest.Cand("com.x:id/menu_item", "", "", "TextView", "", true, -1));
        ok("S6 an id containing «me» inside «menu» is not the profile", !Dest.find(menu, Dest.PROFILE).found());
        List<Dest.Cand> realMe = new ArrayList<Dest.Cand>();
        realMe.add(new Dest.Cand("com.x:id/me", "", "", "ImageView", "", true, -1));
        ok("S6 an id that ends in «/me» still is", Dest.find(realMe, Dest.PROFILE).found());
        List<Dest.Cand> media = new ArrayList<Dest.Cand>();
        media.add(new Dest.Cand("com.x:id/media_grid", "", "", "View", "", true, -1));
        ok("S6 «media» is not «me»", !Dest.find(media, Dest.PROFILE).found());
        List<Dest.Cand> word = new ArrayList<Dest.Cand>();
        word.add(new Dest.Cand("com.x:id/search_history", "", "", "View", "", true, -1));
        ok("S6 a whole segment still counts", Dest.find(word, Dest.SEARCH).found());

        // ---- S7: a tie of three is a tie ----
        List<Dest.Cand> three = new ArrayList<Dest.Cand>();
        three.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        three.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        three.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        Dest.Pick t3 = Dest.find(three, Dest.SEARCH);
        ok("S7 three indistinguishable candidates are ambiguous", !t3.found() && t3.ambiguous);
        List<Dest.Cand> twoPlusOne = new ArrayList<Dest.Cand>();
        twoPlusOne.add(new Dest.Cand("com.x:id/search", "", "", "", "", true, -1));
        twoPlusOne.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        twoPlusOne.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        ok("S7 an exact id still settles it", Dest.find(twoPlusOne, Dest.SEARCH).found());

        // ---- S11: a decoded plan longer than the format allows is refused ----
        StringBuilder longPlan = new StringBuilder("pkg=com.app");
        for (int i = 0; i < 9; i++) longPlan.append("\n").append(i + 1).append("\ta").append(i).append("\t\t\tid=x\tخطوة");
        ok("S11 nine steps do not decode", RoutePlan.decode(longPlan.toString()) == null);

        // ---- S8, S14, S15, S16: the guards inside the Android code ----
        String planRun = read("src/ai/ingobia/voice/PlanRun.java");
        String typeBody = body(planRun, "private static String typeSearch(", "private static boolean hasRoute(");
        ok("S8 typing is refused on a screen that is not the mapped one", typeBody.indexOf("screenSignature()") >= 0);
        ok("S14 a refusal he can act on is spoken", listen.indexOf("Gate.reason(gateCode)") >= 0);
        String postBody = body(svc, "public void postStatus(", "public void ");
        ok("S15 a second operation is refused while one runs", postBody.indexOf("if (running)") >= 0);
        String dict = read("src/ai/ingobia/voice/AppDictionary.java");
        String keyBody = body(dict, "private String keyFor(App a, List<Installed> onPhone)", "private List<Installed> allFor(");
        // the installed package still comes back by name; what is gone is the last-resort return of a key
        // the phone does not have
        ok("S16 an app the phone does not have is not named", keyBody.indexOf("return \"\";") >= 0
                && keyBody.indexOf("onPhone.get(i).pkg)) return a.key;") >= 0);

        // ---- the sentence and the target must share a word, or the step is refused ----
        ok("a sentence and a label that share a word agree", RoutePlan.agrees("هفتح البحث", "بحث"));
        ok("a longer label and a shorter sentence still agree",
                RoutePlan.agrees("هكتب الاسم في خانة البحث", "خانة البحث"));
        ok("a sentence that names the wrong control does not agree",
                !RoutePlan.agrees("هفتح البحث", "إرسال"));
        ok("a label with nothing to compare against passes", RoutePlan.agrees("هفتح البحث", ""));
        ok("a sentence that names no control passes", RoutePlan.agrees("", "إرسال"));
        RoutePlan two = RoutePlan.parse("{\"pkg\":\"com.app\",\"ask_end\":2,\"steps\":["
                + "{\"tap_id\":\"search_button\",\"expect_id\":\"x\",\"why\":\"هفتح البحث\"},"
                + "{\"tap_id\":\"send\",\"expect_id\":\"y\",\"why\":\"هفتح البحث\"}]}");
        ok("the disagreeing step is found", two != null && two.disagreement(new String[]{"بحث", "إرسال"}) == 1);
        ok("a matching pair passes", two != null && two.disagreement(new String[]{"بحث", "بحث"}) < 0);
        ok("the refusal says which step and that nothing runs",
                RoutePlan.mismatchSaid(1).indexOf("الخطوة ٢") >= 0
                        && RoutePlan.mismatchSaid(1).indexOf("مش هنفذ") >= 0);

        // ---- the pack must not demand space the phone never needs at once ----
        long zip = ai.ingobia.voice.PackRules.ZIP_BYTES;
        long unpacked = ai.ingobia.voice.PackRules.UNPACKED_BYTES;
        ok("the pack needs room for the zip and the unpacked model",
                ai.ingobia.voice.PackRules.neededBytes() >= zip + unpacked);
        // the parts and the joined file are both on disk at the join, so the ask counts them twice: a
        // download that dies there for want of 60 MB costs him the whole thing
        ok("and for the parts and the joined file both, which is the real peak",
                ai.ingobia.voice.PackRules.neededBytes() == zip * 2 + unpacked);
        ok("the refusal names the number it means",
                ai.ingobia.voice.PackRules.MSG_NO_SPACE.indexOf(
                        String.valueOf(ai.ingobia.voice.PackRules.neededBytes() / (1024L * 1024L))) >= 0);

        System.out.println("ReviewTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
