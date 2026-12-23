import ai.ingobia.voice.RouteStore;
import ai.ingobia.voice.SectionWalk;

import java.util.ArrayList;
import java.util.List;

/**
 * A recorded route as data (23 December): the recorder writes it, the walker reads it, and the two agree on one rule -
 * a step without a recorded screen shape is not a step.
 */
public final class RouteStoreTest {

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
        List<SectionWalk.Route> routes = new ArrayList<SectionWalk.Route>();
        routes.add(new SectionWalk.Route("com.instagram", "status", steps));

        ok(RouteStore.valid(routes.get(0)), "a route with a shape on every step is usable");

        // it survives being written and read back: the recorder and the walker share one format
        String text = RouteStore.write(routes, "ستوري");
        List<SectionWalk.Route> back = RouteStore.parse(text);
        ok(back.size() == 1, "one route comes back");
        ok("com.instagram".equals(back.get(0).pkg) && "status".equals(back.get(0).section), "with its app and place");
        ok(back.get(0).steps.size() == 2, "and both steps");
        ok("القصص".equals(back.get(0).steps.get(0).tap), "the first tap");
        ok(back.get(0).steps.get(1).shape.contains("عمر"), "and the shape it was recorded on");

        // the lookup does not cross apps or places
        ok(RouteStore.forSection(routes, "com.instagram", "status") != null, "the lookup finds it");
        ok(RouteStore.forSection(routes, "com.facebook", "status") == null, "another app does not get it");
        ok(RouteStore.forSection(routes, "com.instagram", "chat") == null, "and neither does another place");

        // a step with no shape is not a step: the recorder may not write one and the walker may not use one
        List<SectionWalk.Step> bad = new ArrayList<SectionWalk.Step>();
        bad.add(new SectionWalk.Step("القصص", new ArrayList<String>()));
        SectionWalk.Route broken = new SectionWalk.Route("com.instagram", "status", bad);
        ok(!RouteStore.valid(broken), "a step with no shape makes the route unusable");
        List<SectionWalk.Route> withBroken = new ArrayList<SectionWalk.Route>();
        withBroken.add(broken);
        ok(RouteStore.forSection(withBroken, "com.instagram", "status") == null,
                "and the lookup refuses to hand it to the walker");

        // an empty store is null, which is what turns into «معنديش مسار مسجل … تسجّله بإيدك مرة واحدة؟»
        ok(RouteStore.forSection(new ArrayList<SectionWalk.Route>(), "com.instagram", "status") == null,
                "an empty store means no route, not a broken one");

        // a step recorded in another app makes the whole route unusable, at the store as at the walk
        List<SectionWalk.Step> mixedSteps = new ArrayList<SectionWalk.Step>();
        mixedSteps.add(new SectionWalk.Step("القصص", s("القصص"), "com.instagram"));
        mixedSteps.add(new SectionWalk.Step("المحادثات", s("المحادثات"), "com.whatsapp"));
        SectionWalk.Route mixedRoute = new SectionWalk.Route("com.instagram", "status", mixedSteps);
        ok(!RouteStore.valid(mixedRoute), "a route with a step from another app is not usable");
        ok(RouteStore.forSection(java.util.Collections.singletonList(mixedRoute), "com.instagram", "status") == null,
                "and the lookup will not hand it to the walker");
        // and the app travels with the step through the file
        List<SectionWalk.Route> one = new ArrayList<SectionWalk.Route>();
        List<SectionWalk.Step> ok2 = new ArrayList<SectionWalk.Step>();
        ok2.add(new SectionWalk.Step("القصص", s("القصص"), "com.instagram"));
        one.add(new SectionWalk.Route("com.instagram", "status", ok2));
        List<SectionWalk.Route> back2 = RouteStore.parse(RouteStore.write(one, "ستوري"));
        ok(back2.size() == 1 && "com.instagram".equals(back2.get(0).steps.get(0).pkg),
                "the step's app survives being written and read");

        System.out.println("RouteStoreTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
