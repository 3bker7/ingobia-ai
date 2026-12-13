import ai.ingobia.voice.AppNames;

/**
 * A name he says, through the real resolver: the right app, or a question when it could be two, or nothing.
 * A table that parses is not the same as a name being resolved, which is why this goes through AppNames.
 */
public class AppNamesTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        AppNames n = AppNames.load("assets/apps.tsv", "assets/app-ambiguous.tsv");
        System.out.println("resolver entries: " + n.size());

        // the names as he would say them, and as a recogniser mangles them
        String[][] cases = {
                {"\u0648\u0627\u062a\u0633\u0627\u0628", "com.whatsapp"},
                {"\u0627\u0644\u0648\u0627\u062a\u0633\u0627\u0628", "com.whatsapp"},
                {"\u0648\u0627\u062a\u0633\u0627\u0628\u0629", "com.whatsapp"},
                {"WhatsApp", "com.whatsapp"},
                {"\u0641\u064a\u0633\u0628\u0648\u0643", "com.facebook.katana"},
                {"\u0645\u0627\u0633\u0646\u062c\u0631", "com.facebook.orca"},
                {"\u062c\u064a\u0645\u064a\u0644", "com.google.android.gm"},
                {"\u064a\u0648\u062a\u064a\u0648\u0628", "com.google.android.youtube"},
        };
        for (int i = 0; i < cases.length; i++) {
            AppNames.Answer ans = n.find(cases[i][0]);
            System.out.println("  " + cases[i][0] + " -> " + (ans.found() ? ans.app.pkg + " (" + ans.app.name() + ")" : ans.asking() ? "asks" : "nothing"));
            if (cases[i][1].length() == 0) {
                ok("resolved with no package, as expected: " + cases[i][0], ans.found() && ans.app.pkg.length() == 0);
            } else {
                ok("resolves to the right app: " + cases[i][0], ans.found() && cases[i][1].equals(ans.app.pkg));
            }
        }

        // an unconfirmed app still resolves by name and says it has no package
        AppNames.Answer tiktok = n.find("\u062a\u064a\u0643 \u062a\u0648\u0643");
        ok("an app with no confirmed package still resolves by name", tiktok.found());
        ok("and it does not pretend to have a package", tiktok.found() && tiktok.app.pkg.length() == 0);

        // something nobody said
        ok("a word that is not an app resolves to nothing", !n.find("\u0632\u0639\u0632\u0639").found());

        // a name that could be two apps is a question, not a pick: take a real ambiguous variant from the file
        java.util.List<String> lines = java.nio.file.Files.readAllLines(
                java.nio.file.Paths.get("assets/app-ambiguous.tsv"), java.nio.charset.StandardCharsets.UTF_8);
        String probe = null;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).startsWith("#") && lines.get(i).indexOf('\t') > 0) {
                probe = lines.get(i).substring(0, lines.get(i).indexOf('\t'));
                break;
            }
        }
        System.out.println("ambiguity probe: " + probe);
        ok("the generator wrote at least one ambiguous variant", probe != null && probe.length() > 0);
        AppNames.Answer amb = probe == null ? null : n.find(probe);
        ok("an ambiguous name asks instead of picking an app", amb != null && amb.asking() && !amb.found());
        ok("and it names the apps it could be", amb != null && amb.ambiguous.length > 1);

        System.out.println("AppNamesTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
