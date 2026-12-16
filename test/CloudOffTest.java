import ai.ingobia.voice.Route;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * Nothing leaves the phone unless he turned it on.
 *
 * The rules failing and the model being off used to end in a cloud call, because the switch defaulted to open.
 * That is the silent network fallback he ruled out in the plainest terms he has used. This holds the three
 * things that keep it shut: the default in the code, the routing decision itself, and the sentence he reads
 * when he opens it, which has to say that his words leave the device.
 */
public class CloudOffTest {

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

    public static void main(String[] a) {
        // --- the decision: off means local, whatever else is true
        ok("switched off is local even with a key and a connection",
                Route.LOCAL.equals(Route.pick(false, true, true)));
        ok("no key is local even when switched on", Route.LOCAL.equals(Route.pick(true, false, true)));
        ok("no connection is local even when switched on", Route.LOCAL.equals(Route.pick(true, true, false)));
        ok("only all three together reach the cloud", Route.CLOUD.equals(Route.pick(true, true, true)));

        // --- the default in the code is shut, in both places that read it
        String listen = read("src/ai/ingobia/voice/ListeningService.java");
        String main = read("src/ai/ingobia/voice/MainActivity.java");
        // the switch itself is gone with the model (Ahmed, 16 December): there is nothing to default
        ok("no screen or service reads a cloud switch any more",
                listen.indexOf("cloud_route_on") < 0 && main.indexOf("cloud_route_on") < 0);
        ok("and there is no model runner left to switch on",
                !new java.io.File("src/ai/ingobia/voice/BrainRun.java").exists()
                        && !new java.io.File("src/ai/ingobia/voice/Cloud.java").exists());

        // --- and opening it says what it costs
        ok("the on sentence says his sentence leaves the phone",
                Route.ON_SAID.indexOf("هتطلع من التليفون") >= 0);
        ok("the on sentence says it can be closed again", Route.ON_SAID.indexOf("اقفله") >= 0);
        ok("the off sentence says everything is on the phone",
                Route.OFF_SAID.indexOf("على التليفون") >= 0);

        // --- the lookup: allowed when he says so, stopped when he says so, and never silent either way
        ok("the lookup runs when the switch is on", Route.lookupAllowed(true));
        ok("and stops the moment he turns it off", !Route.lookupAllowed(false));
        ok("the sentence before it leaves says it is going to the internet",
                Route.LOOKUP_GOING.indexOf("النت") >= 0);
        ok("the sentence when it is off says so instead of going quiet",
                Route.LOOKUP_OFF_SAID.indexOf("مقفول") >= 0);
        ok("the service reads its own switch, on by default",
                listen.indexOf("getBoolean(\"lookup_on\", true)") >= 0);
        ok("the screen has the same switch next to the route one",
                main.indexOf("getBoolean(\"lookup_on\", true)") >= 0
                        && main.indexOf("البحث على النت: مقفول") >= 0);
        ok("the switch is asked before anything leaves the phone",
                listen.indexOf("Route.lookupAllowed") > 0
                        && listen.indexOf("Route.lookupAllowed") < listen.indexOf("Search.lookup"));

        System.out.println("CloudOffTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
