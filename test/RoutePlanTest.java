import ai.ingobia.voice.Expect;
import ai.ingobia.voice.RoutePlan;
import ai.ingobia.voice.RouteRun;
import ai.ingobia.voice.Skel;

import java.util.ArrayList;
import java.util.List;

/**
 * A plan is a proposal the phone checks. These are the two rules that must never bend: a step without an
 * expectation does not exist, and a step whose expectation was not met stops the run and refuses to be
 * learned.
 */
public class RoutePlanTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    static final String GOOD =
            "{\"pkg\":\"com.example.chat\",\"ask_end\":2,\"steps\":["
          + "{\"tap_id\":\"search_button\",\"expect_id\":\"search_field\",\"why\":\"هفتح البحث\"},"
          + "{\"tap_role\":\"field\",\"tap_cell\":\"2,3\",\"expect_id\":\"name_field\",\"expect_role\":\"list\",\"why\":\"هكتب الاسم في خانة البحث\"}"
          + "]}";

    static Skel screen(String... ids) {
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        for (int i = 0; i < ids.length; i++) {
            raws.add(new Skel.Raw("android.widget.FrameLayout", ids[i], 10, 10, 100, 50, false, false, false, "", ""));
        }
        return Skel.of(raws, 1080, 1920, 60);
    }

    static Skel roleScreen(String roleId, String cls) {
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        raws.add(new Skel.Raw(cls, roleId, 10, 10, 100, 50, true, false, false, "", ""));
        return Skel.of(raws, 1080, 1920, 60);
    }

    public static void main(String[] a) {
        // ---- a good plan exists, and says what it will do ----
        RoutePlan p = RoutePlan.parse(GOOD);
        ok("a well-formed plan parses", p != null && p.usable());
        ok("with both steps", p != null && p.steps.size() == 2);
        ok("the first step taps by id", p != null && p.steps.get(0).target().equals("search_button"));
        ok("the second taps by role and cell", p != null && p.steps.get(1).target().equals("field@2,3"));
        ok("it describes itself in his words", p != null && has(p.describe(), "هفتح البحث"));
        // the sentence is the model's; the screen also prints the id he is actually approving
        // the target is named in words he can read; the id is under it and small, for anyone who wants it
        ok("the screen names the target, not its id", p != null && !has(p.describeForScreen(), "search_button"));
        ok("the id is there small", p != null && has(p.describeForScreenHtml(null), "<small>(search_button)</small>"));
        ok("and the role and cell when there is no id",
                p != null && has(p.describeForScreenHtml(null), "<small>(field@2,3)</small>"));
        // a role alone is on almost every screen, so it cannot be what a step promises
        ok("a role-only expectation is refused", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"a\",\"expect_role\":\"list\",\"why\":\"خطوة\"}]}") == null);
        ok("the encoding keeps the expectation", p != null && has(p.encode(), "id=search_field"));

        // ---- the ask ends where his sentence ends: a step past it is a question, never a tap ----
        RoutePlan three = RoutePlan.parse("{\"pkg\":\"com.example.chat\",\"ask_end\":2,\"steps\":["
                + "{\"tap_id\":\"open\",\"expect_id\":\"chat\",\"why\":\"هفتح الشات\"},"
                + "{\"tap_id\":\"samer\",\"expect_id\":\"thread\",\"why\":\"هفتح شات سمر\"},"
                + "{\"tap_id\":\"send\",\"expect_id\":\"sent\",\"why\":\"هبعت رسالة\"}]}");
        ok("a plan with a boundary parses", three != null);
        ok("only the ask is shown", three != null && three.shown() == 2);
        ok("and only the ask is inside it", three != null && three.withinAsk(1) && !three.withinAsk(2));
        ok("the step past the end is offered as a question", three != null
                && three.nextOffer().indexOf("هبعت رسالة") >= 0 && three.nextOffer().indexOf("؟") >= 0);
        ok("a plan that does not say where the ask ends is refused", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"steps\":[{\"tap_id\":\"a\",\"expect_id\":\"x\",\"why\":\"خطوة\"}]}") == null);
        ok("a boundary of zero is refused", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"ask_end\":0,\"steps\":[{\"tap_id\":\"a\",\"expect_id\":\"x\",\"why\":\"خطوة\"}]}") == null);
        ok("a boundary past the last step is refused", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"ask_end\":2,\"steps\":[{\"tap_id\":\"a\",\"expect_id\":\"x\",\"why\":\"خطوة\"}]}") == null);
        ok("the boundary survives the encoding", three != null
                && RoutePlan.decode(three.encode()) != null && RoutePlan.decode(three.encode()).askEnd == 2);

        // ---- the encoded form comes back whole, so a confirmation screen can carry it ----
        RoutePlan back = RoutePlan.decode(p == null ? "" : p.encode());
        ok("a plan survives its own encoding", back != null && back.steps.size() == 2);
        ok("with its package", back != null && back.pkg.equals("com.example.chat"));
        ok("and its expectations", back != null && back.steps.get(0).expect.encode().equals("id=search_field"));
        ok("and his sentence", back != null && back.steps.get(1).why.equals("هكتب الاسم في خانة البحث"));
        ok("a broken encoding is not a plan", RoutePlan.decode("pkg=com.example.chat") == null);
        ok("an encoding with a hole is not a plan", RoutePlan.decode("pkg=com.example.chat\n1\ta\t\t\t\tخطوة") == null);
        ok("and an empty encoding is not a plan", RoutePlan.decode("") == null);

        // ---- a malformed plan does not exist ----
        ok("no expectation is not a plan", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"a\",\"why\":\"خطوة\"}]}") == null);
        ok("no tap target is not a plan", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"ask_end\":1,\"steps\":[{\"expect_id\":\"x\",\"why\":\"خطوة\"}]}") == null);
        ok("a tap by role without a cell is not a plan", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"ask_end\":1,\"steps\":[{\"tap_role\":\"field\",\"expect_id\":\"x\",\"why\":\"خطوة\"}]}") == null);
        ok("a cell outside the grid is not a plan", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"ask_end\":1,\"steps\":[{\"tap_role\":\"field\",\"tap_cell\":\"9,9\",\"expect_id\":\"x\",\"why\":\"خطوة\"}]}") == null);
        ok("a step with no why is not a plan", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"steps\":[{\"tap_id\":\"a\",\"expect_id\":\"x\"}]}") == null);
        ok("a package that is not one is not a plan", RoutePlan.parse(
                "{\"pkg\":\"chat\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"a\",\"expect_id\":\"x\",\"why\":\"خطوة\"}]}") == null);
        ok("an empty step list is not a plan", RoutePlan.parse("{\"pkg\":\"com.example.chat\",\"steps\":[]}") == null);
        ok("broken JSON is not a plan", RoutePlan.parse("{oops") == null);
        ok("null is not a plan", RoutePlan.parse(null) == null);
        ok("too many steps is not a plan", RoutePlan.parse(manySteps(9)) == null);
        ok("eight steps is still a plan", RoutePlan.parse(manySteps(8)) != null);

        // ---- and a model's answer can never ask the app to remember anything ----
        ok("a plan that asks to be learned is refused", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"ask_end\":1,\"learn\":true,\"steps\":[{\"tap_id\":\"a\",\"expect_id\":\"x\",\"why\":\"خطوة\"}]}") == null);
        ok("a plan that carries a route state is refused", RoutePlan.parse(
                "{\"pkg\":\"com.example.chat\",\"ask_end\":1,\"state\":\"trusted\",\"steps\":[{\"tap_id\":\"a\",\"expect_id\":\"x\",\"why\":\"خطوة\"}]}") == null);

        // ---- the expectation is checked against the screen that actually arrived ----
        Expect e = Expect.of("search_field", "", "");
        ok("it lands when the id is there", e.check(screen("search_field", "other")).ok);
        ok("it misses when the id is not", !e.check(screen("other")).ok);
        ok("a screen that could not be read is a miss, not a pass", !e.check(null).ok && !e.check(Skel.of(null, 1, 1, 10)).ok);
        ok("the miss names what was not there", has(e.check(screen("other")).said(2), "search_field"));
        ok("and says it will not continue or learn", has(e.check(screen("other")).said(2), "مش هتعلم"));
        ok("a role can be the expectation", Expect.of("", "list", "").check(roleScreen("l", "android.widget.ListView")).ok);
        ok("an id that had to be gone is a miss when it is still there",
                !Expect.of("", "", "search_field").check(screen("search_field")).ok);

        // ---- the walk stops at the first miss, and nothing after it counts ----
        List<Skel> after = new ArrayList<Skel>();
        after.add(screen("search_field"));
        after.add(roleScreen("name_field", "android.widget.ListView"));
        RouteRun.Out out = RouteRun.walk(p, after);
        ok("a plan whose steps all land is a success", out.ok);
        ok("and is the only thing that may be learned", out.learnable);

        List<Skel> bad = new ArrayList<Skel>();
        bad.add(screen("search_field"));
        bad.add(screen("nothing_here"));
        RouteRun.Out stopped = RouteRun.walk(p, bad);
        ok("a step that did not land stops the run", !stopped.ok);
        ok("and names the step", stopped.stoppedAt == 2);
        ok("and refuses to learn the route", !stopped.learnable);
        ok("and says so in his words", has(stopped.said, "مش هكمل"));

        List<Skel> short_ = new ArrayList<Skel>();
        short_.add(screen("search_field"));
        RouteRun.Out missing = RouteRun.walk(p, short_);
        ok("a step with no screen after it is a miss, not a pass", !missing.ok && missing.stoppedAt == 2);

        ok("a null plan cannot run", !RouteRun.walk(null, after).ok);

        System.out.println("RoutePlanTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static String manySteps(int n) {
        StringBuilder sb = new StringBuilder("{\"pkg\":\"com.example.chat\",\"ask_end\":1,\"steps\":[");
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(',');
            sb.append("{\"tap_id\":\"b").append(i).append("\",\"expect_id\":\"x\",\"why\":\"خطوة\"}");
        }
        return sb.append("]}").toString();
    }
}
