import ai.ingobia.voice.Reading;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * The last driving rule, held apart: read the id when the path is sure, read the whole screen when it is not.
 *
 * His own description of how he uses the phone is the reason the two readings exist at all: he moves on autopilot
 * and only stops to look properly when something is off. The tests are written so the full read cannot quietly
 * become the default again.
 */
public class ReadingTest {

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
        // --- the cheap reading: the right app in front and the id found exactly once
        ok("the app the plan named, the id found once: read the id and act",
                Reading.decide("com.whatsapp", "com.whatsapp", 1, false) == Reading.CHEAP);
        ok("and it says so with one token", Reading.code(Reading.CHEAP).equals("cheap"));

        // --- everything else is the recovery path
        ok("another app in front: read the whole screen",
                Reading.decide("com.whatsapp", "com.android.settings", 1, false) == Reading.FULL);
        ok("a screen that could not be read: full read",
                Reading.decide("com.whatsapp", "", 1, false) == Reading.FULL);
        ok("no expected app: full read", Reading.decide("", "com.whatsapp", 1, false) == Reading.FULL);
        ok("the id is not there: full read", Reading.decide("com.whatsapp", "com.whatsapp", 0, false) == Reading.FULL);
        ok("the id is there twice: full read, never a guess",
                Reading.decide("com.whatsapp", "com.whatsapp", 2, false) == Reading.FULL);
        ok("the step before this one failed: full read even if the id is there",
                Reading.decide("com.whatsapp", "com.whatsapp", 1, true) == Reading.FULL);

        // --- the reasons are named, so a run says why it read everything
        ok("wrong app says why", Reading.why("com.whatsapp", "com.android.settings", 1, false).equals("wrong_app"));
        ok("no screen says why", Reading.why("com.whatsapp", "", 1, false).equals("no_screen"));
        ok("an absent id says why", Reading.why("com.whatsapp", "com.whatsapp", 0, false).equals("id_absent"));
        ok("a doubled id says why", Reading.why("com.whatsapp", "com.whatsapp", 2, false).equals("id_twice"));
        ok("a failed step says why", Reading.why("com.whatsapp", "com.whatsapp", 1, true).equals("last_step_failed"));
        ok("the cheap read has no reason to give", Reading.why("com.whatsapp", "com.whatsapp", 1, false).length() == 0);

        // --- the wiring: the cheap read is tried first and the walk is what follows it
        String svc = read("src/ai/ingobia/voice/WhatsAppStatusService.java");
        ok("the service source is readable", svc.length() > 0);
        ok("the gate is asked before the walk", svc.indexOf("Reading.decide(expectedPkg, fg, idHits, lastTapFailed)") > 0);
        ok("the indexed lookup is used", svc.indexOf("findAccessibilityNodeInfosByViewId") > 0);
        ok("the walk still exists as the recovery path", svc.indexOf("target = find(root, null, null, new String[]{id.toLowerCase(java.util.Locale.ROOT)}, null)") > 0);
        ok("a failed press makes the next read a full one", svc.indexOf("lastTapFailed = !done;") > 0);
        int decide = svc.indexOf("Reading.decide(expectedPkg, fg, idHits, lastTapFailed)");
        int walk = svc.indexOf("target = find(root, null, null, new String[]{id.toLowerCase(java.util.Locale.ROOT)}, null)");
        ok("and the cheap read comes before the walk in the file", decide > 0 && walk > decide);

        System.out.println("ReadingTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
