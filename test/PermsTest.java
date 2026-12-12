import ai.ingobia.voice.Perms;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Permissions: three states, an authoritative check for each, a sentence and a fix for each, and a test that
 * fails if the app ever reads a cached permission instead of asking.
 */
public class PermsTest {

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
        for (int i = 0; i < Perms.ALL.length; i++) {
            String kind = Perms.ALL[i];
            ok("authoritative check named for " + kind, Perms.what(kind).length() > 0);
            ok("a reason in his words for " + kind, Perms.why(kind).length() > 0);
            ok("a fix label for " + kind, Perms.fixLabel(kind).length() > 0);
        }

        for (int i = 0; i < Perms.ALL.length; i++) {
            String k = Perms.ALL[i];
            ok("granted is granted for " + k, Perms.state(true, Boolean.FALSE) == Perms.GRANTED);
            ok("never given is denied for " + k, Perms.state(false, null) == Perms.DENIED);
            ok("never given is denied for " + k + " when recorded denied",
                    Perms.state(false, Boolean.FALSE) == Perms.DENIED);
            ok("taken away after being given is revoked for " + k,
                    Perms.state(false, Boolean.TRUE) == Perms.REVOKED_SINCE_LAST_CHECK);
            ok("granted says nothing for " + k, Perms.said(k, Perms.GRANTED).length() == 0);
            ok("denied has a sentence for " + k, Perms.said(k, Perms.DENIED).length() > 0);
            ok("revoked has its own sentence for " + k,
                    !Perms.said(k, Perms.REVOKED_SINCE_LAST_CHECK).equals(Perms.said(k, Perms.DENIED)));
            ok("revoked says it was on and was closed for " + k,
                    Perms.said(k, Perms.REVOKED_SINCE_LAST_CHECK).indexOf("اتقفل") >= 0);
        }

        ok("three distinct codes", !Perms.code(Perms.GRANTED).equals(Perms.code(Perms.DENIED))
                && !Perms.code(Perms.DENIED).equals(Perms.code(Perms.REVOKED_SINCE_LAST_CHECK)));

        Map<String, Integer> states = new HashMap<String, Integer>();
        states.put(Perms.CALL, Integer.valueOf(Perms.GRANTED));
        states.put(Perms.CONTACTS, Integer.valueOf(Perms.DENIED));
        List<String> missingCall = Perms.missingFor("call", states);
        ok("a call needs the contact permission that is missing", missingCall.contains(Perms.CONTACTS));
        ok("and not the one that is held", !missingCall.contains(Perms.CALL));
        states.put(Perms.CONTACTS, Integer.valueOf(Perms.GRANTED));
        ok("with both held, nothing is missing", Perms.missingFor("call", states).isEmpty());
        states.put(Perms.ACCESSIBILITY, Integer.valueOf(Perms.REVOKED_SINCE_LAST_CHECK));
        ok("a revoked permission still counts as missing for the action",
                Perms.missingFor("status", states).contains(Perms.ACCESSIBILITY));

        ok("the line shows a granted tick", Perms.line(Perms.MIC, Perms.GRANTED, "12/12 14:00").indexOf("✓") == 0);
        ok("the line shows a revoked mark", Perms.line(Perms.MIC, Perms.REVOKED_SINCE_LAST_CHECK, "").indexOf("!") == 0);
        ok("an unverified permission says so", Perms.line(Perms.MIC, Perms.DENIED, "").indexOf("ماتأكدتش") > 0);

        String check = read("src/ai/ingobia/voice/PermsCheck.java");
        ok("PermsCheck exists and asks the system", check.indexOf("checkSelfPermission") > 0);
        String[] ui = {"MainActivity.java", "Home.java", "ListeningService.java", "WhatsAppStatusService.java",
                "BrainRun.java", "Runner.java", "PlanRun.java", "ConfirmCall.java"};
        boolean cachedRead = false;
        for (int i = 0; i < ui.length; i++) {
            String src = read("src/ai/ingobia/voice/" + ui[i]);
            if (src.indexOf("getBoolean(\"perm") >= 0 || src.indexOf("putBoolean(\"perm") >= 0) cachedRead = true;
            if (src.indexOf("getBoolean(\"has_") >= 0) cachedRead = true;
        }
        ok("no permission is cached in preferences", !cachedRead);
        ok("the self-check screen asks PermsCheck, not a helper of its own",
                read("src/ai/ingobia/voice/MainActivity.java").indexOf("PermsCheck.state(this,") > 0);

        System.out.println("PermsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
