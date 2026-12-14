import ai.ingobia.voice.Explore;
import ai.ingobia.voice.SafeLog;
import ai.ingobia.voice.SafetyGate;

/**
 * The navigation-link type, with the four conditions the parent set on 14 December.
 *
 * <p>A link in a browser page is how a person moves through the web, and treating it as R2 makes every press his.
 * The type is derived by the gate from the element's own class and the package in front, exists only in a
 * browser, is refused when the link is dangerous by the ordinary rules, and every one it allows is logged.
 */
public class NavLinkTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static SafetyGate.Node link(String label, String id, String cls) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable(cls, label, id);
        return n;
    }

    public static void main(String[] a) {
        String chrome = "com.android.chrome";

        // 1. a plain link in a browser page is navigation, and it is logged
        SafeLog.clear();
        SafetyGate.Node wiki = link("الذكاء الاصطناعي", "", "android.widget.TextView");
        wiki.cls = "android.view.View; class=android.widget.TextView; role=link";
        t(SafetyGate.navLink(wiki, chrome), "a link in a browser page is navigation");
        t(SafetyGate.risk(wiki, chrome) == SafetyGate.R1, "and the gate reads it as R1: " + SafetyGate.risk(wiki, chrome));
        String log = String.join("\n", SafeLog.lines(6));
        t(log.contains("NAVLINK"), "every R1 the type allows is logged: " + log.replace('\n', '|'));

        // 2. browser only: the same element inside an app is not a navigation link
        SafetyGate.Node inApp = link("الذكاء الاصطناعي", "", "");
        inApp.cls = "android.view.View; role=link";
        t(!SafetyGate.navLink(inApp, "com.whatsapp"), "the same link inside an app is not navigation");
        t(SafetyGate.risk(inApp, "com.whatsapp") == SafetyGate.R2, "and it stays R2, so it waits for his press");

        // 3. no package, no navigation: an unknown app never gets the wide reading
        t(!SafetyGate.navLink(inApp, null), "no package in front, no navigation link");
        t(SafetyGate.risk(inApp) == SafetyGate.R2, "the old single-argument risk still reads R2");

        // 4. the flow words: a navigation-looking word at the end of a destructive flow
        String[] flow = {"متابعة", "استمرار", "حسناً", "حسنا", "نعم", "تأكيد", "Continue", "Next", "Submit", "Yes"};
        for (int i = 0; i < flow.length; i++) {
            SafetyGate.Node w = link(flow[i], "", "");
            w.cls = "android.view.View; role=link";
            t(!SafetyGate.navLink(w, chrome), "«" + flow[i] + "» is not a navigation link");
            // confirm-alone is R3, the strictest class: never tapped, only his press can do it
            t(SafetyGate.risk(w, chrome) == SafetyGate.R3, "«" + flow[i] + "» is confirm-alone, R3: "
                    + SafetyGate.risk(w, chrome));
        }

        // 5. a link carrying a dangerous id is dangerous, whatever its label says
        SafetyGate.Node del = link("اقرا أكتر", "delete_account", "");
        del.cls = "android.view.View; role=link";
        t(!SafetyGate.navLink(del, chrome), "a link with a destructive id is not navigation");
        t(SafetyGate.risk(del, chrome) == SafetyGate.R3, "and it is dangerous, not merely unknown: "
                + SafetyGate.risk(del, chrome));
        t(Explore.forbidden("delete_account"), "the English id is caught, not only the Arabic label");
        t(Explore.forbidden("delete profile"), "and so is the English noun beside the verb");
        t(!Explore.forbidden("account settings"), "a noun alone is still navigation: account settings");

        // 6. a button in a browser page is not a link: a page's own submit is still a submit
        SafetyGate.Node btn = new SafetyGate.Node();
        btn.clickable("android.widget.Button", "اشترك", "");
        t(!SafetyGate.navLink(btn, chrome), "a button in a browser page is not navigation");

        // 7. the browser list is the gate's, and it does not drift with a substring
        t(SafetyGate.browserPackage("com.android.chrome"), "chrome is a browser");
        t(SafetyGate.browserPackage("org.mozilla.firefox"), "firefox is a browser");
        t(!SafetyGate.browserPackage("com.android.chrome.beta.fake"), "a package that only starts like one is not");
        t(!SafetyGate.browserPackage(""), "an empty package is not a browser");

        // 8. the old rule is untouched: an ordinary button on an unseen page still waits
        SafetyGate.Node plain = new SafetyGate.Node();
        plain.clickable("android.widget.Button", "خيارات متقدمة", "");
        t(SafetyGate.risk(plain, chrome) == SafetyGate.R2, "an unclassified button still waits for his press");

        System.out.println(bad == 0 ? "PASS NavLinkTest" : "FAIL NavLinkTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
