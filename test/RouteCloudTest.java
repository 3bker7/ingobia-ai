import ai.ingobia.voice.RouteGate;
import ai.ingobia.voice.RoutePlan;
import ai.ingobia.voice.RoutePrompt;
import ai.ingobia.voice.RouteSession;
import ai.ingobia.voice.Skel;

import java.util.ArrayList;
import java.util.List;

/**
 * The cloud producer: what it is allowed to send, what may come back, and when the app stops asking.
 * The parts that can be decided without a phone are all here.
 */
public class RouteCloudTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    static Skel screen(String id) {
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        raws.add(new Skel.Raw("android.widget.Button", id, 100, 200, 300, 100, true, false, false, "", ""));
        raws.add(new Skel.Raw("android.widget.TextView", "title", 100, 100, 300, 80, false, false, false,
                "محمود عبد الرحمن", ""));
        return Skel.of(raws, 1080, 1920, 60);
    }

    static final String PLAN =
            "{\"pkg\":\"com.example.chat\",\"ask_end\":1,\"steps\":["
          + "{\"tap_id\":\"search_button\",\"expect_id\":\"title\",\"why\":\"هفتح البحث\"}]}";

    public static void main(String[] a) {
        Skel now = screen("search_button");

        // ---- what goes in the request ----
        String prompt = RoutePrompt.build("افتح البحث وابعت لمحمود", "ابعت رسالة", "com.example.chat", now);
        ok("the request carries his sentence", has(prompt, "افتح البحث وابعت لمحمود"));
        ok("the request carries what he asked for", has(prompt, "ابعت رسالة"));
        ok("the request carries the package", has(prompt, "com.example.chat"));
        ok("the request carries the skeleton", has(prompt, now.encode()));
        ok("the request asks for the plan shape", has(prompt, "expect_id"));
        ok("and forbids remembering a route", has(prompt, "ممنوع تطلب من التطبيق"));
        // the skeleton itself carries no content, so the prompt cannot either: the name on the screen is
        // in the skeleton only as a marker, never as a word
        ok("the screen's own text is not in the request", !has(prompt, "عبد الرحمن"));
        ok("the prompt is bounded", prompt.length() < 4000);

        // ---- what may come back ----
        RoutePlan plan = RoutePlan.parse(PLAN);
        ok("a valid answer becomes a plan", plan != null);
        RouteGate.Verdict ok1 = RouteGate.check(plan, "com.example.chat", now);
        ok("a plan for this app on this screen passes the gate", ok1.ok);
        ok("a plan for another app is refused", !RouteGate.check(plan, "com.whatsapp", now).ok);
        ok("and says so in his words", has(RouteGate.check(plan, "com.whatsapp", now).said, "برنامج تاني"));
        ok("a plan whose first tap is not on the screen is refused",
                !RouteGate.check(plan, "com.example.chat", screen("other_button")).ok);
        ok("and names what it wanted to tap",
                has(RouteGate.check(plan, "com.example.chat", screen("other_button")).said, "search_button"));
        ok("a plan for an unreadable screen is refused", !RouteGate.check(plan, "com.example.chat", null).ok);
        ok("a null plan is refused", !RouteGate.check(null, "com.example.chat", now).ok);
        ok("a plan that taps the same thing twice is refused", !RouteGate.check(
                RoutePlan.parse("{\"pkg\":\"com.example.chat\",\"ask_end\":2,\"steps\":["
                        + "{\"tap_id\":\"search_button\",\"expect_id\":\"title\",\"why\":\"أ\"},"
                        + "{\"tap_id\":\"search_button\",\"expect_id\":\"title\",\"why\":\"ب\"}]}"),
                "com.example.chat", now).ok);

        // ---- the session guard: two failures on a screen and the app stops asking ----
        RouteSession.forget();
        ok("nothing is refused before anything failed", !RouteSession.refused("com.example.chat", now));
        RouteSession.noteFailure("com.example.chat", now);
        ok("one failure is not a refusal yet", !RouteSession.refused("com.example.chat", now));
        ok("and it is counted", RouteSession.count("com.example.chat", now) == 1);
        RouteSession.noteFailure("com.example.chat", now);
        ok("two failures stop the asking", RouteSession.refused("com.example.chat", now));
        ok("and the sentence says why", has(RouteSession.STOPPED, "مرتين") && has(RouteSession.STOPPED, "مش هسأله"));
        ok("another screen is not affected", !RouteSession.refused("com.example.chat", screen("other_button")));
        ok("another app is not affected", !RouteSession.refused("com.whatsapp", now));
        RouteSession.noteSuccess("com.example.chat", now);
        ok("a success clears the count", !RouteSession.refused("com.example.chat", now));
        RouteSession.forget();
        ok("forget clears everything", !RouteSession.refused("com.example.chat", now));

        System.out.println("RouteCloudTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
