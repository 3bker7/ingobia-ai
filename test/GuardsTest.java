import ai.ingobia.voice.Guards;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/** A screen on its way out does not act, and the token is still the guard against a second time. */
public class GuardsTest {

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
        ok("a live screen that has not acted may act", Guards.mayAct(false, false, false));
        ok("a screen already acted does not act again", !Guards.mayAct(false, false, true));
        ok("a closing screen does not act", !Guards.mayAct(true, false, false));
        ok("a destroyed screen does not act", !Guards.mayAct(false, true, false));
        ok("and none of the three together may act", !Guards.mayAct(true, true, true));
        ok("the reason for a second press is its own", Guards.whyNot(false, false, true).equals("done"));
        ok("a closing screen says so", Guards.whyNot(true, false, false).equals("closing"));
        ok("a gone screen says so", Guards.whyNot(false, true, false).equals("gone"));
        ok("a live screen has no reason", Guards.whyNot(false, false, false).length() == 0);

        // --- the three screens ask before they act, rather than trusting their own field alone
        String[] screens = {"ConfirmCall.java", "ConfirmStatus.java", "ConfirmRoute.java"};
        for (int i = 0; i < screens.length; i++) {
            String src = read("src/ai/ingobia/voice/" + screens[i]);
            ok(screens[i] + " is readable", src.length() > 0);
            ok(screens[i] + " asks Guards before acting", src.indexOf("Guards.mayAct(") > 0);
            ok(screens[i] + " still takes its payload from the token", src.indexOf("Token.take(") > 0);
        }
        // the permission answer is the one that used to arrive late
        String call = read("src/ai/ingobia/voice/ConfirmCall.java");
        int at = call.indexOf("onRequestPermissionsResult");
        ok("the permission answer is guarded too",
                at > 0 && call.substring(at).indexOf("mayAct()") > 0);

        System.out.println("GuardsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
