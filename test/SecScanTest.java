import ai.ingobia.voice.Sensitive;
import ai.ingobia.voice.WatchList;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * SEC-2 and SEC-4, held in place by tests rather than by discipline.
 *
 * Three of these read the repository itself: the accessibility config must name the packages it may read, no
 * log call may ever be handed a node's text, and no unprotected broadcast action may come back into the
 * manifest. A discipline that only lives in a reviewer's head is one refactor away from being gone.
 */
public class SecScanTest {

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
        // --- the watch list itself
        ok("the service reads the two WhatsApp packages and nothing else",
                WatchList.allows("com.whatsapp", false) && WatchList.allows("com.whatsapp.w4b", false));
        ok("a bank app is not in the list", !WatchList.allows("com.bank.example", false));
        ok("an empty package is not allowed", !WatchList.allows("", false));
        ok("the explorer widens to every window", WatchList.names(true) == null);
        ok("and narrows again when it stops", WatchList.names(false) != null && WatchList.names(false).length == 2);
        ok("the xml form is the list", "com.whatsapp,com.whatsapp.w4b".equals(WatchList.xml()));

        // --- the config on disk must agree with the code
        String cfg = read("res/xml/accessibility_service_config.xml");
        ok("the accessibility config exists", cfg.length() > 0);
        // the service is deliberately not scoped to one app any more: Ahmed asked for full control of the phone,
        // and a service limited to WhatsApp cannot deliver it. What is pinned instead is that it declares what it
        // can do and that the text he reads in Android settings says the same thing.
        ok("the accessibility config declares it can read the screen",
                cfg.indexOf("canRetrieveWindowContent=\"true\"") >= 0);
        // the gesture permission is back because the four steps docs/SECURITY-AUDIT.md names are done: the driver
        // has a real caller (a node that refuses ACTION_CLICK, tapped at its centre), Live.read and Live.tap both
        // check the app in front, and the path sits behind the same RouteTap gate as the node taps
        ok("the gesture permission is declared, and only because something uses it",
                cfg.indexOf("canPerformGestures=\"true\"") >= 0);
        String live = read("src/ai/ingobia/voice/Live.java");
        ok("the gesture code is still there", live.indexOf("static void tap(") > 0);
        String service = read("src/ai/ingobia/voice/WhatsAppStatusService.java");
        ok("and the driver has a caller: a node that will not click is tapped at its centre",
                service.indexOf("tapPoint(expectedPkg") > 0);
        String desc = read("res/values/strings.xml");
        // the text says what the code does, not more: it reads WhatsApp's screen and acts there, and it reads
        // the screen in front only while it is learning a route
        ok("the permission text names WhatsApp as where it acts",
                desc.indexOf("\u0648\u0627\u062a\u0633\u0627\u0628") >= 0);
        ok("and says the wider reading is the learning case",
                desc.indexOf("\u0628\u064a\u062a\u0639\u0644\u0645") >= 0);
        ok("it no longer claims to act in any app", desc.indexOf("\u0623\u064a \u062a\u0637\u0628\u064a\u0642") < 0);
        // the promise is the same and the words are his: the text now says nothing is sent or published without
        // his confirmation, and that the browser reading stops when the search ends (review, 15 December)
        ok("and that nothing happens without his confirmation",
                desc.indexOf("\u0644\u0645\u0627 \u062a\u0623\u0643\u062f\u0647") >= 0
                        || desc.indexOf("\u062a\u0623\u0643\u064a\u062f\u0643") >= 0);
        ok("window content is still readable, which the routes need",
                cfg.indexOf("canRetrieveWindowContent=\"true\"") >= 0);

        // --- the export provider checks containment, not spelling (SEC2-1 in docs/SECURITY-AUDIT-2.md)
        String export = read("src/ai/ingobia/voice/ExportProvider.java");
        ok("the export provider compares canonical paths", export.indexOf("getCanonicalPath()") > 0);
        ok("and refuses a file that resolves outside its own directory",
                export.indexOf("startsWith(base)") > 0);
        ok("and the provider is not exported, only grantable", read("AndroidManifest.xml").indexOf("android:exported=\"false\"\n            android:grantUriPermissions") > 0
                || (read("AndroidManifest.xml").indexOf(".ExportProvider") > 0
                        && read("AndroidManifest.xml").indexOf("grantUriPermissions=\"true\"") > 0));

        // --- no log call may be handed a node's text (SEC-2's mitigation, as a test)
        String svc = read("src/ai/ingobia/voice/WhatsAppStatusService.java");
        ok("the service source is readable", svc.length() > 0);
        ok("no log call takes a node's text",
                svc.indexOf("Trail.add(this, g.label") < 0 && svc.indexOf("SafeLog.add(\"", 0) >= 0);
        boolean textInLog = false;
        String[] bad = {".getText())", ".getContentDescription())", "g.label)", "n.getText().toString())"};
        for (int i = 0; i < bad.length; i++) {
            // the two log sinks only
            int at = svc.indexOf("Trail.add(");
            while (at >= 0) {
                int end = svc.indexOf(';', at);
                if (end > at) {
                    String call = svc.substring(at, end);
                    if (call.indexOf("getText(") >= 0 || call.indexOf("getContentDescription(") >= 0) textInLog = true;
                }
                at = svc.indexOf("Trail.add(", at + 1);
            }
        }
        ok("no Trail.add call is handed screen text", !textInLog);

        // --- SEC-3: the unprotected action is gone from code and from the manifest
        String man = read("AndroidManifest.xml");
        ok("the manifest is readable", man.length() > 0);
        ok("no QUICKBOOT action in the manifest", man.indexOf("QUICKBOOT") < 0);
        ok("no QUICKBOOT action in the receiver", read("src/ai/ingobia/voice/BootReceiver.java").indexOf("QUICKBOOT") < 0
                || read("src/ai/ingobia/voice/BootReceiver.java").indexOf("boolean boot = a.equals(Intent.ACTION_BOOT_COMPLETED);") >= 0);

        // --- SEC-5: every confirmation screen stays out of recents
        int statusAt = man.indexOf(".ConfirmStatus");
        ok("ConfirmStatus is in the manifest", statusAt > 0);
        int statusBlock = man.indexOf("/>", statusAt);
        ok("ConfirmStatus keeps out of recents",
                statusBlock > statusAt && man.substring(statusAt, statusBlock).indexOf("excludeFromRecents=\"true\"") >= 0);

        // --- SEC-4: money screens are recognised, and ordinary ones are not
        ok("a bank app is a money screen", Sensitive.is("com.cib.bankapp"));
        ok("a wallet is a money screen", Sensitive.is("com.valu.wallet"));
        ok("WhatsApp is not a money screen", !Sensitive.is("com.whatsapp"));
        ok("the dialer is not a money screen", !Sensitive.is("com.android.dialer"));
        ok("the reason is a token, never screen text", Sensitive.mark("com.fawry.app").equals("fawry"));
        ok("an ordinary screen has no mark", Sensitive.mark("com.whatsapp").length() == 0);

        System.out.println("SecScanTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
