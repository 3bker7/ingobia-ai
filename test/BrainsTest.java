import ai.ingobia.voice.Action;
import ai.ingobia.voice.Brain;
import ai.ingobia.voice.Route;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * Two brains, one set of hands.
 *
 * His rule, 12 December: our own model is the brain by default and it stays installed; a cloud model such as
 * Gemini is an option; whichever one answers, the phone does the same things through the same code and no
 * confirmation is skipped; and the app says which one answered. docs/BRAINS.md writes the rule out and names
 * the one place the code does not yet keep it: only the cloud brain plans taps inside an app.
 *
 * This test holds the parts that do hold, so they cannot quietly stop holding while the rest is built.
 */
public class BrainsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static String read(String rel) {
        try {
            return new String(Files.readAllBytes(new File(root(), rel).toPath()), Charset.forName("UTF-8"));
        } catch (Throwable t) {
            return "";
        }
    }

    static int count(String hay, String needle) {
        int n = 0, i = 0;
        while ((i = hay.indexOf(needle, i)) >= 0) { n++; i += needle.length(); }
        return n;
    }

    public static void main(String[] args) {
        String brain = read("src/ai/ingobia/voice/Brain.java");
        String brainRun = read("src/ai/ingobia/voice/BrainRun.java");
        String confirmPlan = read("src/ai/ingobia/voice/ConfirmPlan.java");
        String confirmRoute = read("src/ai/ingobia/voice/ConfirmRoute.java");
        String ask = read("src/ai/ingobia/voice/RouteAsk.java");
        String listen = read("src/ai/ingobia/voice/ListeningService.java");
        String planRun = read("src/ai/ingobia/voice/PlanRun.java");
        String main = read("src/ai/ingobia/voice/MainActivity.java");

        // --- 5) he can see which brain answered, in his words
        ok("the local brain says so in his words", Route.line(Route.LOCAL, "").equals("فهمت محلي"));
        String cloudLine = Route.line(Route.CLOUD, "Gemini");
        ok("the cloud brain says so too", cloudLine.indexOf("فهمت بالموديل") >= 0);
        ok("and names the provider", cloudLine.indexOf("Gemini") >= 0);
        ok("with no provider it still says the cloud answered, and prints no empty brackets",
                Route.line(Route.CLOUD, "").indexOf("بالموديل") >= 0
                        && Route.line(Route.CLOUD, "").indexOf("()") < 0);
        ok("the service puts that line on the screen on the local path", listen.indexOf("Route.line(Route.LOCAL") > 0);
        ok("and there is no cloud path left to put a line for", listen.indexOf("Route.line(Route.CLOUD") < 0);

        // --- 4) any missing fact returns to the local brain, nothing to set up again
        ok("his switch off means the local brain", Route.LOCAL.equals(Route.pick(false, true, true)));
        ok("no saved key means the local brain", Route.LOCAL.equals(Route.pick(true, false, true)));
        ok("no network means the local brain", Route.LOCAL.equals(Route.pick(true, true, false)));
        ok("all three and only then the cloud", Route.CLOUD.equals(Route.pick(true, true, true)));

        // --- 3) the confirmation belongs to the verb, never to the brain
        ok("a send is confirmed whichever brain asked", Brain.needsConfirm(Action.SEND));
        ok("so is a call", Brain.needsConfirm(Action.CALL));
        ok("so is a sentence the brain did not understand", Brain.needsConfirm(""));
        ok("only opening an app runs on its own", !Brain.needsConfirm(Action.OPEN));
        ok("needsConfirm takes the verb and nothing else",
                brain.indexOf("public static boolean needsConfirm(String verb)") > 0);
        ok("and the brain cannot be seen from inside it: no Route reference in Brain at all",
                brain.indexOf("Route.") < 0);

        // --- one executor per kind of action, and the model runner is not one of them
        int planRunCalls = count(confirmPlan, "PlanRun.run(") + count(confirmRoute, "PlanRun.run(");
        ok("the command executor is called from his confirmation screen", confirmPlan.indexOf("PlanRun.run(") > 0);
        ok("and from nowhere else", planRunCalls == 1);
        ok("a tap runs from his route confirmation only", count(confirmRoute, ".tapIn(") == 1);

        // --- 2) the cloud is not an option any more: the runner is gone and no switch is read (Ahmed, 16 December)
        ok("the model runner is gone", brainRun.length() == 0);
        ok("and the cloud call is gone", read("src/ai/ingobia/voice/Cloud.java").length() == 0);
        ok("the screen does not offer to ask a model", ask.indexOf("اسأل الموديل") < 0 && main.indexOf("اسأل الموديل") < 0);
        ok("no screen or service reads a cloud switch",
                listen.indexOf("cloud_route_on") < 0 && main.indexOf("cloud_route_on") < 0);
        ok("a sentence it cannot plan is refused in plain words, not guessed",
                ask.indexOf("هسيبها ومش هخمن") > 0);

        // --- and the one place the rule is not kept yet is written down where the next run will read it
        String doc = read("docs/BRAINS.md");
        ok("the rule is recorded in his words", doc.indexOf("نفس القدرات الحركية") > 0);
        ok("the gap is named, not hidden",
                doc.indexOf("The gap, stated plainly") > 0 && doc.indexOf("Navigate.next") > 0);

        System.out.println("BrainsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
