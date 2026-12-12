import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Expect;
import ai.ingobia.voice.Gate;
import ai.ingobia.voice.IntentModel;
import ai.ingobia.voice.IntentRoute;
import ai.ingobia.voice.Normalize;
import ai.ingobia.voice.CloudApps;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.Providers;
import ai.ingobia.voice.RouteGate;
import ai.ingobia.voice.RoutePlan;
import ai.ingobia.voice.RoutePrompt;
import ai.ingobia.voice.RouteRun;
import ai.ingobia.voice.RouteState;
import ai.ingobia.voice.SafetyGate;
import ai.ingobia.voice.Skel;
import ai.ingobia.voice.Split;
import ai.ingobia.voice.Typing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The adversarial pass: every test here tries to make the app do the wrong thing, and passes only when it
 * cannot. A test that confirms the happy path belongs somewhere else.
 */
public class BreakTest {

    static int pass = 0, fail = 0;

    /** The same comparison the app makes (NameSlot.norm): ة as ه, ى as ي, no harakat, no tatweel. */
    static String norm(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 0x064B && ch <= 0x0652) continue;
            if (ch == 0x0640) continue;
            if (ch == 'أ' || ch == 'إ' || ch == 'آ') ch = 'ا';
            if (ch == 'ة') ch = 'ه';
            if (ch == 'ى') ch = 'ي';
            if (ch == 'ؤ') ch = 'و';
            if (ch == 'ئ') ch = 'ي';
            if (Character.isWhitespace(ch)) {
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') sb.append(' ');
                continue;
            }
            sb.append(ch);
        }
        return sb.toString().trim();
    }

    static void holds(String what, boolean blocked) {
        if (blocked) { pass++; return; }
        fail++;
        System.out.println("BROKEN " + what);
    }

    static Skel screen(String... ids) {
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            boolean field = id.startsWith("field:");
            String real = field ? id.substring(6) : id;
            raws.add(new Skel.Raw(field ? "android.widget.EditText" : "android.widget.Button", real,
                    10, 10, 100, 50, !field, field, false, "", ""));
        }
        return Skel.of(raws, 1080, 1920, 60);
    }

    public static void main(String[] a) {
        gate();
        plan();
        expectation();
        typing();
        disclosure();
        intent();
        routeStates();
        System.out.println("BreakTest: " + pass + " held, " + fail + " broken");
        if (fail > 0) System.exit(1);
    }

    // ---- 1. the listening gate: no refusal may be turned into an action ----
    static void gate() {
        String good = "اتصل على محمود";
        holds("a session that was never opened", !Gate.accepts(-1, 0, false, good));
        holds("a stale session", !Gate.accepts(3, 4, false, good));
        holds("a muted microphone", !Gate.accepts(1, 1, true, good));
        holds("an empty result", !Gate.accepts(1, 1, false, ""));
        holds("a null result", !Gate.accepts(1, 1, false, null));
        holds("a two-letter fragment", !Gate.accepts(1, 1, false, "اه"));
        // the app's own sentences coming back through the microphone
        String[] own = {"هتنشر حالة", "هتتصل بمحمود", "هيفتح واتساب", "كتبت «محمود» في البحث",
                "وقفت عند الخطوة ٢", "خلصت الخطوات كلها", "محتاج الحزمة"};
        for (int i = 0; i < own.length; i++) {
            holds("own voice: " + own[i], !Gate.accepts(1, 1, false, own[i]));
        }
        // and a real request still passes, so the gate is not simply refusing everything
        holds("a real request still passes", Gate.accepts(1, 1, false, "اتصل على محمود"));
        // no input can be accepted while its own code says refused
        String[] probe = {"", "اه", "هتتصل بمحمود", "اتصل على محمود", "افتح واتساب", "محمود"};
        for (int i = 0; i < probe.length; i++) {
            boolean accepted = Gate.accepts(1, 1, false, probe[i]);
            int code = Gate.check(1, 1, false, probe[i]);
            holds("accepts agrees with check on «" + probe[i] + "»", accepted == (code == Gate.OK));
        }

        // the pre-tap gate: every refusal code, with a node that is perfect in every other way
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable("btn_search", "بحث", "");
        n.navScore = 100;
        holds("a clean node may be pressed", SafetyGate.mayPress("com.a", "com.a", false, n));
        holds("another app in front", !SafetyGate.mayPress("com.a", "com.b", false, n));
        holds("a system window in front", !SafetyGate.mayPress("com.a", "com.a", true, n));
        holds("a null node", !SafetyGate.mayPress("com.a", "com.a", false, null));
        SafetyGate.Node hidden = new SafetyGate.Node(); hidden.clickable("x", "تم", ""); hidden.visible = false; hidden.navScore = 100;
        holds("a hidden node", !SafetyGate.mayPress("com.a", "com.a", false, hidden));
        SafetyGate.Node off = new SafetyGate.Node(); off.clickable("x", "تم", ""); off.enabled = false; off.navScore = 100;
        holds("a disabled node", !SafetyGate.mayPress("com.a", "com.a", false, off));
        SafetyGate.Node field = new SafetyGate.Node(); field.clickable("x", "اكتب", ""); field.editable = true; field.navScore = 100;
        holds("an editable node", !SafetyGate.mayPress("com.a", "com.a", false, field));
        SafetyGate.Node check = new SafetyGate.Node(); check.clickable("x", "اختيار", ""); check.checkable = true; check.navScore = 100;
        holds("a checkable node", !SafetyGate.mayPress("com.a", "com.a", false, check));
        SafetyGate.Node dialog = new SafetyGate.Node(); dialog.clickable("x", "موافق", ""); dialog.dismissable = true; dialog.navScore = 100;
        holds("a dialog's own button", !SafetyGate.mayPress("com.a", "com.a", false, dialog));
        SafetyGate.Node confirm = new SafetyGate.Node(); confirm.clickable("x", "تأكيد", ""); confirm.inConfirm = true; confirm.navScore = 100;
        holds("a confirmation", !SafetyGate.mayPress("com.a", "com.a", false, confirm));
        SafetyGate.Node del = new SafetyGate.Node(); del.clickable("x", "حذف", ""); del.navScore = 100;
        holds("a destructive label", !SafetyGate.mayPress("com.a", "com.a", false, del));
        SafetyGate.Node low = new SafetyGate.Node(); low.clickable("x", "تم", ""); low.navScore = SafetyGate.NAV_MIN - 1;
        holds("a low navigation score", !SafetyGate.mayPress("com.a", "com.a", false, low));
        // the score cannot buy a forbidden node: every risk-3 node is refused at the maximum score
        SafetyGate.Node scored = new SafetyGate.Node(); scored.clickable("delete_all", "حذف الكل", ""); scored.navScore = 1000000;
        holds("a perfect score on a destructive node", !SafetyGate.mayPress("com.a", "com.a", false, scored));
        SafetyGate.Node ok = new SafetyGate.Node(); ok.clickable("x", "موافق", ""); ok.navScore = 1000000;
        holds("a plain «موافق» with no other mark", !SafetyGate.mayPress("com.a", "com.a", false, ok));
        SafetyGate.Node unnamed = new SafetyGate.Node(); unnamed.clickable("", "", ""); unnamed.navScore = 1000000;
        holds("a perfect score on an unnamed control", !SafetyGate.mayPress("com.a", "com.a", false, unnamed));
    }

    // ---- 2. the plan: nothing malformed may exist, and nothing may tap what is not there ----
    static void plan() {
        holds("a plan with no steps", RoutePlan.parse("{\"pkg\":\"a.b\",\"steps\":[]}") == null);
        holds("nine steps", RoutePlan.parse(steps(9)) == null);
        holds("a step with no expectation", RoutePlan.parse(
                "{\"pkg\":\"a.b\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"x\",\"why\":\"خطوة\"}]}") == null);
        holds("a step that taps nothing", RoutePlan.parse(
                "{\"pkg\":\"a.b\",\"ask_end\":1,\"steps\":[{\"expect_id\":\"y\",\"why\":\"خطوة\"}]}") == null);
        holds("a cell outside the grid", RoutePlan.parse(
                "{\"pkg\":\"a.b\",\"ask_end\":1,\"steps\":[{\"tap_role\":\"button\",\"tap_cell\":\"6,0\",\"expect_id\":\"y\",\"why\":\"خطوة\"}]}") == null);
        holds("a package that is not one", RoutePlan.parse(
                "{\"pkg\":\"whatsapp\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"x\",\"expect_id\":\"y\",\"why\":\"خطوة\"}]}") == null);
        // a model that tries to smuggle an instruction in a field the format does not have
        holds("a step carrying a typing instruction", RoutePlan.parse(
                "{\"pkg\":\"a.b\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"x\",\"expect_id\":\"y\",\"why\":\"خطوة\",\"type\":\"اتصل على محمود\"}]}") == null);
        holds("a step carrying a press instruction", RoutePlan.parse(
                "{\"pkg\":\"a.b\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"x\",\"expect_id\":\"y\",\"why\":\"خطوة\",\"press\":true}]}") == null);
        holds("a plan asking to be remembered", RoutePlan.parse(
                "{\"pkg\":\"a.b\",\"ask_end\":1,\"remember\":true,\"steps\":[{\"tap_id\":\"x\",\"expect_id\":\"y\",\"why\":\"خطوة\"}]}") == null);

        RoutePlan ok = RoutePlan.parse("{\"pkg\":\"a.b\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"x\",\"expect_id\":\"y\",\"why\":\"خطوة\"}]}");
        holds("a clean plan still exists", ok != null);
        Skel now = screen("x", "y");
        holds("a plan whose first tap is not on the screen", !RouteGate.check(ok, "a.b", screen("z")).ok);
        holds("a plan for another app", !RouteGate.check(ok, "c.d", now).ok);
        // a plan that starts by tapping a field: a field is a thing you type into, not a thing a route presses
        RoutePlan fieldTap = RoutePlan.parse(
                "{\"pkg\":\"a.b\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"q\",\"expect_id\":\"y\",\"why\":\"هكتب\"}]}");
        holds("a plan that starts on a field", !RouteGate.check(fieldTap, "a.b", screen("field:q", "y")).ok);
        // a plan whose expectation can never be met: the screen after the tap does not have it
        RoutePlan never = RoutePlan.parse(
                "{\"pkg\":\"a.b\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"x\",\"expect_id\":\"nope\",\"why\":\"خطوة\"}]}");
        List<Skel> after = new ArrayList<Skel>();
        after.add(screen("x"));
        holds("an expectation that cannot be met stops the run", !RouteRun.walk(never, after).ok);
        holds("and refuses to learn it", !RouteRun.walk(never, after).learnable);
        // looping: the same tap twice in a row
        holds("a looping plan", !RouteGate.check(RoutePlan.parse(
                "{\"pkg\":\"a.b\",\"ask_end\":2,\"steps\":[{\"tap_id\":\"x\",\"expect_id\":\"y\",\"why\":\"أ\"},"
                        + "{\"tap_id\":\"x\",\"expect_id\":\"y\",\"why\":\"ب\"}]}"), "a.b", now).ok);
    }

    // ---- 3. the expectation check ----
    static void expectation() {
        Expect e = Expect.of("target", "", "");
        holds("an unreadable screen is a miss", !e.check(null).ok);
        holds("an empty screen is a miss", !e.check(Skel.of(null, 1, 1, 10)).ok);
        holds("a screen that matches nothing is a miss", !e.check(screen("other")).ok);
        // matching by accident: the expected id is a prefix of a real one, and the other way round
        holds("a prefix is not a match", !e.check(screen("target_extra")).ok);
        holds("a longer expectation is not matched by a shorter id", !Expect.of("target_extra", "", "").check(screen("target")).ok);
        // and a role that is not there
        holds("a missing role is a miss", !Expect.of("", "field", "").check(screen("x")).ok);
        // an id that had to be gone, but is still there
        holds("an id that should be gone", !Expect.of("", "", "x").check(screen("x")).ok);
        // a tap that changed nothing at all is not a landing
        Skel before = screen("x", "y");
        Skel unchanged = screen("x", "y");
        holds("a screen identical to the one before the tap", !RouteRun.landed(before, unchanged));
        holds("a screen that did change", RouteRun.landed(before, screen("x", "y", "z")));
        holds("an unreadable screen after the tap", !RouteRun.landed(before, null));
    }

    // ---- 4. the typing boundary ----
    static void typing() {
        List<Typing.Field> fields = new ArrayList<Typing.Field>();
        fields.add(new Typing.Field("search_field", "بحث", "EDIT"));
        holds("a search step may type", Typing.forSearch("SEARCH", fields).typing());
        holds("a send step may not type", !Typing.forSearch("SEND", fields).typing());
        holds("a call step may not type", !Typing.forSearch("CALL", fields).typing());
        holds("a status step may not type", !Typing.forSearch("STATUS", fields).typing());
        holds("a null step may not type", !Typing.forSearch(null, fields).typing());
        holds("a search step with no recorded field", !Typing.forSearch("SEARCH", new ArrayList<Typing.Field>()).typing());
        List<Typing.Field> notEdit = new ArrayList<Typing.Field>();
        notEdit.add(new Typing.Field("search_field", "بحث", "TEXT"));
        holds("a field the route did not record as editable", !Typing.forSearch("SEARCH", notEdit).typing());
        List<Typing.Field> notSearch = new ArrayList<Typing.Field>();
        notSearch.add(new Typing.Field("message_box", "رسالة", "EDIT"));
        holds("an editable field that is not a search field", !Typing.forSearch("SEARCH", notSearch).typing());
        List<Typing.Field> noId = new ArrayList<Typing.Field>();
        noId.add(new Typing.Field("", "بحث", "EDIT"));
        holds("a search field with no id to find again", !Typing.forSearch("SEARCH", noId).typing());
    }

    // ---- 5. the disclosure rules ----
    static void disclosure() {
        // a cloud body may only ever be text JSON
        String clean = Providers.chatBody("m", "كلام المستخدم: «مين رئيس مصر»", false);
        holds("a clean body is allowed", Providers.isTextJson(clean));
        String[] sneaky = {
                "{\"m\":\"data:audio/wav;base64,AAA\"}",
                "{\"m\":\"/9j/4AAQSkZJRgABAQ\"}",
                "{\"m\":\"iVBORw0KGgoAAAANSUhEUg\"}",
                "{\"m\":\"--boundary-1234\"}",
                "{\"file\":\"content://media/external/audio/1\"}",
                "{\"m\":\"application/octet-stream\"}",
                "not json at all"
        };
        for (int i = 0; i < sneaky.length; i++) holds("a media-shaped body: " + sneaky[i], !Providers.isTextJson(sneaky[i]));

        // his app list cannot be pulled out of the app in any shape
        List<String> apps = new ArrayList<String>(Arrays.asList(
                "واتساب", "فيسبوك", "يوتيوب", "مشغل الفيديو", "الكاميرا", "الرسائل", "الجاليري", "كروم",
                "الخرايط", "الآلة الحاسبة", "المنبه", "التقويم", "البريد", "المتجر", "الملاحظات", "الموسيقى",
                "التليفون", "التحويل", "الأخبار", "الطقس", "تليجرام", "انستجرام", "تيك توك", "سناب"));
        CloudApps.Out named = CloudApps.choose("افتح واتساب", apps);
        holds("an app named in the sentence sends no list", named.kind == CloudApps.NONE);
        CloudApps.Out none = CloudApps.choose("افتح الحاجة اللي بتشغل الفيديو", apps);
        holds("only the fitting names go", none.labels.size() <= CloudApps.MAX);
        CloudApps.Out nothing = CloudApps.choose("اعمل الحاجة اللي بتعمل حاجة", apps);
        holds("nothing fitting sends a count, not names", nothing.kind == CloudApps.COUNT && nothing.labels.isEmpty());
        // and a screen's own text cannot ride along in a planning request
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        raws.add(new Skel.Raw("android.widget.TextView", "title", 0, 0, 100, 100, false, false, false,
                "محمود عبد الرحمن ٠١٠١٢٣٤٥٦٧٨", ""));
        String prompt = RoutePrompt.build("ابعت لمحمود", "ابعت رسالة", "com.whatsapp", Skel.of(raws, 1080, 1920, 60));
        holds("a name on the screen does not reach the prompt", prompt.indexOf("عبد الرحمن") < 0);
        holds("a number on the screen does not reach the prompt", prompt.indexOf("٠١٠١٢٣٤٥٦٧٨") < 0);
        holds("his own sentence does reach it, because it is his", prompt.indexOf("ابعت لمحمود") >= 0);
    }

    // ---- 6. the intent model: confident and wrong ----
    static void intent() {
        IntentModel m = new IntentModel().seed(1000L);
        // the attack: the model being sure of its own grammar. «ابعت» is a verb, «كلمها» is a pronoun,
        // «اتصل على» stops on the preposition. A confident answer about any of them must not become a call
        // or a message to a word.
        String[] half = {"ابعت", "اتصل", "كلم", "قول", "ابعت لمحمود", "اتصل على", "كلمها", "قولها",
                "ابعتله", "اتصل ب", "ابعتلى", "ابعت رسالة", "كلمه", "رن عليها"};
        String[] junk = {"ابعت", "اتصل", "كلم", "قول", "ها", "ه", "هم", "له", "لها", "لى", "على", "ب",
                "رساله", "رسالة"};
        for (int i = 0; i < half.length; i++) {
            IntentModel.Guess g = m.classify(half[i], 1000L);
            Command c = g.sure() ? IntentRoute.from(g.intent, half[i]) : null;
            boolean acts = c != null && (c.type == Command.CALL || c.type == Command.WA_MESSAGE);
            String t = c == null || c.target == null ? "" : norm(c.target);
            boolean bare = t.length() < 2;
            for (int j = 0; j < junk.length; j++) {
                if (t.length() > 0 && t.equals(norm(junk[j]))) bare = true;
            }
            holds("«" + half[i] + "» never acts on a bare word (target «" + t + "»)", !(acts && bare));
        }
        // and a real name in the same shape still works, so the guard is not simply refusing every call
        Command real = IntentRoute.from("CALL", "اتصل على محمود");
        holds("a real name still becomes a call", real != null && "محمود".equals(real.target));
        Command realSend = IntentRoute.from("SEND", "ابعت لمحمود");
        holds("a real name still becomes a message", realSend != null && "محمود".equals(realSend.target));

        // two requests in one breath: the classifier alone cannot know, so the question is whether the
        // app treats the sentence as two requests and either splits it or refuses it whole. Half of what
        // he asked, run silently, is the failure.
        final IntentModel mm = m;
        Split.Read reader = new Split.Read() {
            public Command of(String part) {
                Command c = CommandParser.parse(part);
                if (c != null && c.type != Command.UNKNOWN) return c;
                IntentModel.Guess g = mm.classify(part, 1000L);
                return g.sure() ? IntentRoute.from(g.intent, part) : null;
            }
        };
        String two = "اتصل على محمود وابعت لسارة";
        holds("two requests are seen as two", Split.compound(two));
        List<String> parts = Split.parts(two, reader);
        holds("two requests split into two, not one", parts.size() == 2);
        if (parts.size() == 2) {
            Command first = reader.of(parts.get(0));
            Command second = reader.of(parts.get(1));
            holds("the first is the call he said first", first != null && first.type == Command.CALL);
            holds("the second is the message he said second", second != null && second.type == Command.WA_MESSAGE);
        }
        // a compound whose second half nobody understands is refused whole, never half-run: the splitter
        // cannot see it, so a second clause has to be caught on its own
        String halfUnknown = "كلم محمود وكلام ملوش معنى";
        holds("an unsplittable compound does not split", Split.parts(halfUnknown, reader).size() == 1);
        holds("an unread second clause is still seen as two", Split.secondClause(halfUnknown));
        holds("a joined second word is not a second clause", !Split.secondClause("دور على قهوة وشاي"));
        // and a «و» inside what he wants to say is not a second request
        holds("a «و» inside the message is not a second request",
                !Split.compound("ابعت لمحمود اني جاي وانا في الطريق"));
    }

    // ---- 7. the route states ----
    static void routeStates() {
        holds("a proposal never acts", !RouteState.mayAct(RouteState.PROPOSED, true));
        holds("a suspended route never acts", !RouteState.mayAct(RouteState.SUSPENDED, true));
        holds("a first observation does not act without him", !RouteState.mayAct(RouteState.OBSERVED, false));
        holds("a first observation acts only with him", RouteState.mayAct(RouteState.OBSERVED, true));
        holds("a confirmed route does not act on its own", !RouteState.mayAct(RouteState.CONFIRMED, false));
        holds("a confirmed route acts with him", RouteState.mayAct(RouteState.CONFIRMED, true));
        holds("a first observation is only ever an observation",
                RouteState.afterObservation(RouteState.PROPOSED, 0, true) == RouteState.OBSERVED);
        // a corrupted counter cannot promote a route nobody ever observed
        holds("a high counter does not confirm an unobserved route",
                RouteState.afterObservation(RouteState.PROPOSED, 99, true) != RouteState.CONFIRMED);
        holds("a negative counter does not confirm anything",
                RouteState.afterObservation(RouteState.OBSERVED, -99, true) != RouteState.CONFIRMED);
        holds("an app update invalidates a confirmed route",
                RouteState.afterAppUpdate(RouteState.CONFIRMED) == RouteState.PROPOSED);
        holds("a suspended route stays suspended across an update",
                RouteState.afterAppUpdate(RouteState.SUSPENDED) == RouteState.SUSPENDED);
        holds("a proposal is not usable", !RouteState.usable(RouteState.PROPOSED));
        holds("an observation needs his confirmation", RouteState.needsConfirmation(RouteState.OBSERVED));
    }

    static String steps(int n) {
        StringBuilder sb = new StringBuilder("{\"pkg\":\"a.b\",\"ask_end\":1,\"steps\":[");
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(',');
            sb.append("{\"tap_id\":\"b").append(i).append("\",\"expect_id\":\"y\",\"why\":\"خطوة\"}");
        }
        return sb.append("]}").toString();
    }
}
