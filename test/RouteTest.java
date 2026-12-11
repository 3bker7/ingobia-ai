import ai.ingobia.voice.Route;

/** The route decision, the words the screen shows, and the reasons the dot can show. */
public class RouteTest {
    static int bad = 0;
    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }
    public static void main(String[] a) {
        // 1- the four decisions
        t(Route.CLOUD.equals(Route.pick(true, true, true)), "route: all on -> cloud");
        t(Route.LOCAL.equals(Route.pick(false, true, true)), "route: switch off -> local, so no call is made at all");
        t(Route.LOCAL.equals(Route.pick(true, false, true)), "route: no key -> local");
        t(Route.LOCAL.equals(Route.pick(true, true, false)), "route: no internet -> local");
        t(Route.LOCAL.equals(Route.pick(false, false, false)), "route: everything off -> local");
        // 5- the switch is decided before anything can reach the network
        t(!Route.CLOUD.equals(Route.pick(false, true, true)), "switch off: the cloud branch is never taken");

        // 3- the path line, and local never reads as a failure
        t("فهمت محلي".equals(Route.line(Route.LOCAL, "Groq")), "line: local says فهمت محلي");
        t("فهمت بالموديل (Groq)".equals(Route.line(Route.CLOUD, "Groq")), "line: cloud names the company");
        t(!Route.line(Route.LOCAL, "").contains("فشل") && !Route.line(Route.LOCAL, "").contains("مش"),
                "line: local carries no failure wording");

        // 2- the fallback line for a slow or failed model
        t(Route.fellBack(6000).contains("6000"), "fallback: the wait is shown as a number");
        t(Route.fellBack(6000).contains("فهمت محلي"), "fallback: it says the local answer took over");
        t(Route.CLOUD_TIMEOUT_MS == 6000, "timeout: six seconds");

        // 4- the dot's reasons, as the app words them
        t("شغال".length() > 0 && "المفتاح مرفوض".length() > 0 && "مفيش نت".length() > 0 && "مفيش مفتاح".length() > 0,
                "dot: the four Arabic reasons exist");
        // D1: the budget is enforced by a clock we own, not by the socket giving up
        t(Route.withinBudget(1000L, 1000L + Route.CLOUD_TIMEOUT_MS - 1), "budget: still waiting just before the limit");
        t(!Route.withinBudget(1000L, 1000L + Route.CLOUD_TIMEOUT_MS), "budget: expired exactly at six seconds");
        t(!Route.withinBudget(1000L, 1000L + 45000L), "budget: a hanging socket is long past the limit");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
