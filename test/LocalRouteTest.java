import ai.ingobia.voice.Compose;
import ai.ingobia.voice.LocalRoute;
import ai.ingobia.voice.RoutePlan;

/**
 * The producer: a flow the phone has walked becomes steps it can repeat with no model.
 *
 * His rule is that the hands are the same whichever brain answers, and this is the piece that gives the local
 * brain something to do with them: a route it already ran cleanly, repeated through the same confirmation screen.
 * What it must never do is build a plan it cannot actually carry out, so a flow that types, a flow for another
 * app, a stale flow and a flow he did not name are all refused with a sentence instead of a half-plan.
 */
public class LocalRouteTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static final long NOW = 1765584000000L;   // 13 December 2026
    static final String PKG = "com.whatsapp";
    static final String NAME = "نشر حالة";

    /**
     * A flow the phone has walked twice. Two clean runs is the rule now (RouteKey.NEEDED_RUNS): one clean run is
     * a lead, and a route built from a lead runs on a screen nobody has seen twice.
     */
    static Compose withFlow(String[] steps, long at) {
        Compose c = new Compose();
        ok("the flow is recorded", c.record(steps, true, false, false, at, NAME) != null);
        ok("and again", c.record(steps, true, false, false, at, NAME) != null);
        return c;
    }

    public static void main(String[] args) {
        String[] good = {"OPEN com.whatsapp", "TAP الحالة", "TAP نشر"};

        // --- the screen the flow was learned on travels with the plan, so the caller can check it before running
        Compose withScreen = new Compose();
        java.util.List<String> learnedScreen = ai.ingobia.voice.RouteKey.fingerprint(java.util.Arrays.asList(
                new ai.ingobia.voice.AppMap.Node("الحالة", "", "CLICK", ""),
                new ai.ingobia.voice.AppMap.Node("نشر", "", "CLICK", "")));
        withScreen.record(good, true, false, false, NOW, NAME, 100, learnedScreen);
        withScreen.record(good, true, false, false, NOW, NAME, 100, learnedScreen);
        LocalRoute.Built screened = LocalRoute.build(withScreen, PKG, 100, "انشر حالة", NOW);
        ok("the plan carries the screen it was learned on", screened.ok() && !screened.screen.isEmpty());
        ok("and the screen it was learned on still matches itself",
                ai.ingobia.voice.RouteKey.sameScreen(screened.screen, learnedScreen));
        ok("while a different screen does not match",
                !ai.ingobia.voice.RouteKey.sameScreen(screened.screen,
                        ai.ingobia.voice.RouteKey.fingerprint(java.util.Arrays.asList(
                                new ai.ingobia.voice.AppMap.Node("الأرشيف", "", "CLICK", ""),
                                new ai.ingobia.voice.AppMap.Node("المزيد", "", "CLICK", "")))));

        // --- one clean run is a lead, not a route
        Compose once = new Compose();
        once.record(good, true, false, false, NOW, NAME);
        ok("a flow walked once does not build a plan", !LocalRoute.build(once, PKG, "انشر حالة", NOW).ok());

        // --- a walked flow becomes steps the phone can press by name
        Compose skills = withFlow(good, NOW);
        LocalRoute.Built built = LocalRoute.build(skills, PKG, "انشر حالة", NOW);
        ok("a confirmed flow builds a plan", built.ok());
        ok("with every press in it", built.ok() && built.plan.steps.size() == 2);
        ok("named the way the screen names them",
                built.ok() && built.plan.steps.get(0).target().equals("الحالة")
                        && built.plan.steps.get(1).target().equals("نشر"));
        ok("and no view id anywhere",
                built.ok() && built.plan.steps.get(0).tapId.length() == 0);
        ok("each step promises the screen changed",
                built.ok() && built.plan.steps.get(0).expect.changed && built.plan.steps.get(1).expect.changed);
        ok("the ask ends at the last step, because nothing past it is predicted",
                built.ok() && built.plan.shown() == 2);
        ok("it belongs to the app he is in", built.ok() && built.plan.pkg.equals(PKG));

        // --- and it survives the trip to the confirmation screen
        RoutePlan back = built.ok() ? RoutePlan.decode(built.plan.encode()) : null;
        ok("the plan survives encode and decode", back != null);
        ok("with its labels", back != null && back.steps.get(0).target().equals("الحالة"));
        ok("and its promise", back != null && back.steps.get(0).expect.changed);

        // --- a flow that types is refused whole, never half-run
        Compose typing = withFlow(new String[]{"OPEN com.whatsapp", "TAP الحالة", "TYPE نص"}, NOW);
        LocalRoute.Built typed = LocalRoute.build(typing, PKG, "انشر حالة", NOW);
        ok("a flow with a typing step builds nothing", !typed.ok());
        ok("and says which step it will not do without a model",
                typed.why.indexOf("مش دوسة") >= 0);

        // --- a flow that has gone stale is a lead, not a route
        LocalRoute.Built old = LocalRoute.build(skills, PKG, "انشر حالة", NOW + Compose.DECAY_MS + 1000L);
        ok("a stale flow builds nothing", !old.ok());
        ok("and says there is no saved route for this", old.why.indexOf("مفيش مسار محفوظ") >= 0);

        // --- a flow for another app is not carried into this one
        LocalRoute.Built elsewhere = LocalRoute.build(skills, "com.facebook.katana", "انشر حالة", NOW);
        ok("a flow for another app builds nothing", !elsewhere.ok());
        ok("and says so", elsewhere.why.indexOf("لبرنامج تاني") >= 0);

        // --- and he has to have named it: the phone does not guess which flow he meant
        LocalRoute.Built unnamed = LocalRoute.build(skills, PKG, "افتح الفيسبوك", NOW);
        ok("an unnamed flow builds nothing", !unnamed.ok());
        ok("and says there is no saved route for this", unnamed.why.indexOf("مفيش مسار محفوظ") >= 0);

        // --- nothing recorded at all is a sentence, not a crash
        LocalRoute.Built none = LocalRoute.build(new Compose(), PKG, "انشر حالة", NOW);
        ok("no flows builds nothing", !none.ok());
        ok("with a sentence", none.why.length() > 0);
        ok("no skills at all is the same", !LocalRoute.build(null, PKG, "انشر حالة", NOW).ok());
        ok("no package is a refusal", !LocalRoute.build(skills, "", "انشر حالة", NOW).ok());

        System.out.println("LocalRouteTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
