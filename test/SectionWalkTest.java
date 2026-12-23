import ai.ingobia.voice.SectionWalk;

import java.util.ArrayList;
import java.util.List;

/**
 * Walking a recorded route, one verified step at a time (main's rules, 23 December).
 *
 * <p>Every tap is checked against the shape recorded for that step before it moves; a shape that changed stops the
 * walk where it is; a route with no steps offers to record one; the walk has a cap; and the last step is still a stop.
 * The class holds no tap of its own - every tap comes out of the route he recorded.
 */
public final class SectionWalkTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    private static List<String> s(String... l) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < l.length; i++) out.add(l[i]);
        return out;
    }

    public static void main(String[] a) throws Exception {
        List<SectionWalk.Step> steps = new ArrayList<SectionWalk.Step>();
        steps.add(new SectionWalk.Step("القصص", s("الرئيسية", "القصص", "الرسائل")));
        steps.add(new SectionWalk.Step("عمر", s("القصص", "عمر", "سارة")));
        SectionWalk.Route route = new SectionWalk.Route("com.instagram", "status", steps);

        // 1. the route that works: every step checked, then it stops at the place
        List<List<String>> screens = new ArrayList<List<String>>();
        screens.add(s("الرئيسية", "القصص", "الرسائل"));
        screens.add(s("القصص", "عمر", "سارة"));
        SectionWalk.Outcome good = SectionWalk.walk("الانستجرام", route, screens);
        ok(SectionWalk.ARRIVED.equals(good.state), "a route whose screens match walks to the place");
        ok(good.said.length() == 0, "and it says nothing on the way: the stop line is what he hears");

        // 2. a screen that is not the one recorded stops the walk where it is, before any press
        List<List<String>> changed = new ArrayList<List<String>>();
        changed.add(s("الرئيسية", "القصص", "الرسائل"));
        changed.add(s("الرئيسية", "الريلز", "الملف الشخصي"));
        SectionWalk.clearFails();
        SectionWalk.Outcome stop = SectionWalk.walk("الانستجرام", route, changed);
        ok(SectionWalk.SHAPE_CHANGED.equals(stop.state), "a screen that does not match stops the walk");
        ok(stop.step == 1, "at the step that did not match (" + stop.step + ")");
        ok(stop.said.equals("وصلت لشاشة مش زي اللي سجلتها. وقفت."), "and it says so: «" + stop.said + "»");
        ok(SectionWalk.failures("com.instagram", "status", "عمر") == 1, "and the failing step is recorded");

        // 3. no route at all is an offer, not a refusal
        SectionWalk.Outcome none = SectionWalk.walk("الانستجرام", new SectionWalk.Route("com.instagram", "status", null), null);
        ok(SectionWalk.NO_ROUTE.equals(none.state), "no route is its own state");
        ok(none.said.indexOf("تسجّله بإيدك مرة واحدة") >= 0, "and it offers to record one: «" + none.said + "»");

        // 4. a step with no recorded shape is a step nobody checked: it cannot pass
        List<SectionWalk.Step> blind = new ArrayList<SectionWalk.Step>();
        blind.add(new SectionWalk.Step("القصص", new ArrayList<String>()));
        SectionWalk.Outcome unchecked = SectionWalk.walk("الانستجرام",
                new SectionWalk.Route("com.instagram", "status", blind), screens);
        ok(SectionWalk.SHAPE_CHANGED.equals(unchecked.state), "a step with no shape never passes the check");

        // 5. the cap: it gives up and says so instead of circling
        List<SectionWalk.Step> many = new ArrayList<SectionWalk.Step>();
        List<List<String>> manyScreens = new ArrayList<List<String>>();
        for (int i = 0; i < SectionWalk.MAX_STEPS + 3; i++) {
            many.add(new SectionWalk.Step("خطوة" + i, s("شاشة")));
            manyScreens.add(s("شاشة"));
        }
        SectionWalk.Outcome longWalk = SectionWalk.walk("الانستجرام",
                new SectionWalk.Route("com.instagram", "status", many), manyScreens);
        ok(SectionWalk.TOO_LONG.equals(longWalk.state), "a route longer than the cap gives up");
        ok(longWalk.said.indexOf("وقفت") >= 0, "and says it stopped: «" + longWalk.said + "»");

        // 6. no tap is written in the walker: every tap comes out of the route
        String src = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("src/ai/ingobia/voice/SectionWalk.java")), java.nio.charset.StandardCharsets.UTF_8);
        ok(src.indexOf(".tapIn(") < 0 && src.indexOf("tapIn(") < 0 && src.indexOf("dispatchTouchEvent") < 0,
                "the walker presses nothing itself");
        ok(src.indexOf("steps.get(i).tap") >= 0, "and every step's tap comes out of the recorded route");

        // 7. A ROUTE BELONGS TO ONE APP (main, 23 December): a step recorded in another program voids the route, in the
        // recording and in the walking, because replaying it would press somewhere else entirely.
        List<SectionWalk.Step> mixed = new ArrayList<SectionWalk.Step>();
        mixed.add(new SectionWalk.Step("القصص", s("القصص"), "com.instagram"));
        mixed.add(new SectionWalk.Step("المحادثات", s("المحادثات"), "com.whatsapp"));
        SectionWalk.Outcome foreign = SectionWalk.walk("الانستجرام",
                new SectionWalk.Route("com.instagram", "status", mixed), manyScreens);
        ok(SectionWalk.FOREIGN_STEP.equals(foreign.state), "a step from another app voids the route");
        ok(foreign.said.indexOf("برنامج تاني") >= 0, "and it says so: «" + foreign.said + "»");

        System.out.println("SectionWalkTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
