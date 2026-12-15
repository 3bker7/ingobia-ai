import ai.ingobia.voice.WatchList;
import ai.ingobia.voice.Wide;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * The reviewer's first blocking finding: the service stayed widened to every window after almost every way a
 * learning walk ends, and a restart brought it back wide.
 *
 * The pure state is driven here, and so is the wiring: the exits are counted in the source, because the pure
 * function was already correct when the bug was live. Testing the function alone is what let this through.
 */
public class WideTest {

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
        int n = 0, at = 0;
        while ((at = hay.indexOf(needle, at)) >= 0) { n++; at += needle.length(); }
        return n;
    }

    public static void main(String[] a) {
        Wide.clear();

        ok("a fresh service is narrow", !Wide.isWide());
        Wide.begin();
        ok("a walk widens it", Wide.isWide());
        Wide.narrow(Wide.FINISHED);
        ok("the successful end narrows it", !Wide.isWide());

        String[] exits = {Wide.STOPPED, Wide.STOP_DECISION, Wide.BUTTON_GONE, Wide.FINISHED, Wide.GONE};
        for (int i = 0; i < exits.length; i++) {
            Wide.begin();
            Wide.narrow(exits[i]);
            ok("the exit «" + exits[i] + "» narrows it", !Wide.isWide());
            ok("and the reason is kept for the log", Wide.reason().equals(exits[i]));
        }

        Wide.begin();
        ok("a restart undoes a wide state", Wide.onConnected());
        ok("and the service is narrow after it", !Wide.isWide());
        ok("a second restart has nothing to undo", !Wide.onConnected());
        ok("and it is still narrow", !Wide.isWide());

        String svc = read("src/ai/ingobia/voice/WhatsAppStatusService.java");
        ok("the service source is readable", svc.length() > 0);
        ok("the old static flag is gone", svc.indexOf("watchWide") < 0);
        ok("the service connects narrow", svc.indexOf("Wide.onConnected()") > 0);
        ok("the watch list is applied from the one state", svc.indexOf("WatchList.names(Wide.isWide())") > 0);
        ok("there is one exit that narrows", svc.indexOf("private void endExplore(") > 0);
        ok("every exit goes through it", count(svc, "endExplore(") >= 5);
        ok("the stopping exit narrows too", svc.indexOf("Wide.STOPPED,") > 0);
        ok("the stop decision narrows", svc.indexOf("Wide.STOP_DECISION") > 0);
        ok("the missing button narrows", svc.indexOf("Wide.BUTTON_GONE") > 0);
        ok("a destroyed service narrows", svc.indexOf("Wide.narrow(Wide.GONE)") > 0);
        int tick = svc.indexOf("private void exploreTick(");
        ok("the walk is wrapped so the narrowing cannot be skipped",
                tick > 0 && svc.substring(tick, tick + 900).indexOf("finally") > 0);

        // the second reason the service sees more than WhatsApp: a read in the browser. It was missing, so the
        // service had no root inside the browser and every search stopped with "I cannot read the screen"
        // (Ahmed's release review, 15 December)
        Wide.clear();
        Wide.beginBrowse();
        ok("a read in the browser widens it", Wide.isWide());
        ok("and the list the system enforces is every window", WatchList.names(Wide.isWide()) == null);
        Wide.endBrowse(Wide.FINISHED);
        ok("the read ends and it narrows", !Wide.isWide());
        ok("and the list is the two WhatsApp packages again",
                WatchList.names(Wide.isWide()) != null && WatchList.names(false).length == 2);
        Wide.beginBrowse();
        Wide.onConnected();
        ok("a restarted service does not come back wide for a read", !Wide.isWide() && !Wide.isBrowsing());
        String runner = read("src/ai/ingobia/voice/Runner.java");
        int at = runner.indexOf("setBrowsing(true)");
        ok("the browse path widens before it reads", at > 0 && runner.indexOf("Browser.fast") > at);
        ok("and narrows in a finally, so no exit skips it",
                at > 0 && runner.substring(at, at + 900).indexOf("finally") > 0
                        && runner.indexOf("setBrowsing(false)") > at);
        String browser = read("src/ai/ingobia/voice/Browser.java");
        int rd = browser.indexOf("Live.read(svc, null)");
        ok("the browse loop stops when the app in front is not a browser",
                rd > 0 && browser.indexOf("!SafetyGate.browserPackage(before.pkg)") > rd);
        String strings = read("res/values/strings.xml");
        ok("the permission text he reads is not WhatsApp only",
                strings.indexOf("المتصفح") > 0 && strings.indexOf("نشر حالة واتساب") < 0);

        System.out.println("WideTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
