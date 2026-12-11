import ai.ingobia.voice.Route;

/** The route decision, and the words the screen shows for it. */
public class RouteTest {
    static int bad = 0;
    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }
    public static void main(String[] a) {
        t(Route.CLOUD.equals(Route.pick(true, true, true)), "route: switch on, key saved, internet -> cloud");
        t(Route.LOCAL.equals(Route.pick(false, true, true)), "route: switch off -> local even with a key and internet");
        t(Route.LOCAL.equals(Route.pick(true, false, true)), "route: no key -> local");
        t(Route.LOCAL.equals(Route.pick(true, true, false)), "route: no internet -> local");
        t("فهمت محلي".equals(Route.line(Route.LOCAL, "Groq")), "line: local is said plainly, no failure wording");
        t("فهمت بالموديل (Groq)".equals(Route.line(Route.CLOUD, "Groq")), "line: cloud names the company");
        t(Route.fellBack(6000).contains("6000") && Route.fellBack(6000).contains("فهمت محلي"),
                "line: a slow model says it fell back to local, with the number");
        t(Route.CLOUD_TIMEOUT_MS <= 8000, "timeout: tight enough that the local answer still helps");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
