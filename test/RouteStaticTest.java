import ai.ingobia.voice.Expect;
import ai.ingobia.voice.RoutePlan;
import ai.ingobia.voice.Skel;
import ai.ingobia.voice.StaticChecks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * S1 to S9 of DEVICE-CHECKS, on captured screens, with no tap and no phone.
 *
 * The two that carry the weight are here as their own cases: S3, which stops a role-only expectation from being
 * "verified" by a run that could not tell the difference, and S7, which stops the confirmation screen from
 * describing one thing while the executor presses another.
 */
public class RouteStaticTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Skel screen() {
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        raws.add(new Skel.Raw("Button", "com.example:id/new_chat", 900, 1700, 120, 120, true, false, false, "", "محادثة جديدة"));
        raws.add(new Skel.Raw("Text", "com.example:id/title", 40, 100, 600, 90, false, false, false, "واتساب", ""));
        return Skel.of(raws, 1080, 1920, 40);
    }

    static RoutePlan plan(String json) {
        return RoutePlan.parse(json);
    }

    static final String GOOD = "{\"pkg\":\"com.example\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"new_chat\","
            + "\"expect_id\":\"search_box\",\"why\":\"افتح محادثة جديدة\"}]}";

    public static void main(String[] a) {
        Skel sc = screen();

        // S8: a package that looks like a package
        ok("a real package passes S8", StaticChecks.s8("com.whatsapp").length() == 0);
        ok("a package with no dot fails S8", StaticChecks.s8("whatsapp").equals(StaticChecks.BAD_PACKAGE));
        ok("a package with a space fails S8", StaticChecks.s8("com.whats app").equals(StaticChecks.BAD_PACKAGE));

        // S1: the plan and the capture are the same app
        ok("the same package passes S1", StaticChecks.s1("com.example", "com.example").length() == 0);
        ok("a different package fails S1", StaticChecks.s1("com.example", "com.other").equals(StaticChecks.WRONG_APP));

        RoutePlan good = plan(GOOD);
        ok("the plan parses", good != null);
        if (good != null) {
            // S2: step one's target is on the captured screen
            ok("a target that is on the screen passes S2", StaticChecks.s2(good, sc).length() == 0);
            Skel other = Skel.of(new ArrayList<Skel.Raw>(), 1080, 1920, 40);
            ok("a target that is not there fails S2",
                    StaticChecks.s2(good, other).equals(StaticChecks.TARGET_ABSENT));

            // S3: an expectation that can tell before from after
            ok("an id expectation passes S3", StaticChecks.s3(good).length() == 0);

            // S6: no immediate repeat of the same target
            ok("one step cannot loop", StaticChecks.s6(good).length() == 0);

            // S7: the sentence names the target
            ok("a why that names the label passes S7",
                    StaticChecks.s7(good.steps.get(0), "محادثة جديدة").length() == 0);
            ok("a why about something else fails S7",
                    StaticChecks.s7(good.steps.get(0), "خانة البحث").equals(StaticChecks.WHY_MISMATCH));
        }

        // S3 through the parser: a role-only expectation is refused by the plan itself
        String roleOnly = "{\"pkg\":\"com.example\",\"ask_end\":1,\"steps\":[{\"tap_role\":\"button\","
                + "\"tap_cell\":\"3,4\",\"expect_role\":\"text\",\"why\":\"افتح\"}]}";
        ok("a role-only expectation never becomes a plan", plan(roleOnly) == null);

        // S4: the seven keys, and no forbidden root key
        String forbidden = "{\"pkg\":\"com.example\",\"ask_end\":1,\"learn\":true,\"steps\":[{\"tap_id\":\"a\","
                + "\"expect_id\":\"b\",\"why\":\"x\"}]}";
        ok("a plan that asks to be remembered is refused", plan(forbidden) == null);

        // S5: one to eight steps
        ok("a plan with no steps is refused",
                plan("{\"pkg\":\"com.example\",\"ask_end\":1,\"steps\":[]}") == null);

        // S6 through two identical consecutive steps
        String loop = "{\"pkg\":\"com.example\",\"ask_end\":2,\"steps\":[{\"tap_id\":\"new_chat\","
                + "\"expect_id\":\"search_box\",\"why\":\"افتح محادثة جديدة\"},{\"tap_id\":\"new_chat\","
                + "\"expect_id\":\"search_box\",\"why\":\"افتح محادثة جديدة\"}]}";
        RoutePlan loopy = plan(loop);
        ok("two identical steps are a loop", loopy != null && StaticChecks.s6(loopy).equals(StaticChecks.LOOP));

        // S9: an unsourced candidate never runs
        ok("an unverified row with a source passes S9", StaticChecks.s9(true, "model agent, 12 Dec").length() == 0);
        ok("a row with no source fails S9", StaticChecks.s9(true, "").equals(StaticChecks.UNSOURCED));
        ok("a row not marked unverified fails S9", StaticChecks.s9(false, "x").equals(StaticChecks.UNSOURCED));

        System.out.println("RouteStaticTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
