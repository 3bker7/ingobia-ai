import ai.ingobia.voice.LastPlan;
import java.io.File;

/**
 * «وريني» shows the last thing it heard, not the developer log (Ahmed's screen review, 19 December, item 6).
 */
public final class LastPlanTest {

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

    static String read(File r, String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(new File(r, path).toPath()),
                    java.nio.charset.Charset.forName("UTF-8"));
        } catch (Exception e) {
            System.out.println("could not read " + path + ": " + e);
            return "";
        }
    }

    static boolean has(File r, String path, String needle) { return read(r, path).indexOf(needle) >= 0; }

    public static void main(String[] a) {
        // --- the sentence is quoted, and nothing heard says so instead of showing an empty page
        ok("his words come back in quotes: " + LastPlan.heard("افتح يوتيوب"), "«افتح يوتيوب»".equals(LastPlan.heard("افتح يوتيوب")));
        ok("a space is not a sentence", LastPlan.EMPTY.equals(LastPlan.heard("  ")));
        ok("and nothing heard says so", LastPlan.heard(null).indexOf("لسه ما سمعتش") >= 0);
        ok("has() agrees", !LastPlan.has("") && LastPlan.has("كلم ماما"));

        // --- the page is in his Arabic and says what to do next
        ok("the title has no Latin letters", !LastPlan.TITLE.matches(".*[A-Za-z].*"));
        ok("the line under it says what to do", LastPlan.AGAIN.indexOf("المايك") >= 0);
        ok("and there is a way back", LastPlan.BACK.length() > 0);

        // --- the card opens this page, not the log
        File r = root();
        ok("«وريني» opens the simple page", has(r, "src/ai/ingobia/voice/EnterScreen.java", "LastScreen.class"));
        ok("and no longer opens the log", !has(r, "src/ai/ingobia/voice/EnterScreen.java", "LogPage.class"));
        ok("the page is in the manifest", has(r, "AndroidManifest.xml", ".LastScreen"));
        ok("and it is closed to other apps",
                read(r, "AndroidManifest.xml").substring(read(r, "AndroidManifest.xml").indexOf(".LastScreen"),
                        read(r, "AndroidManifest.xml").indexOf(".LastScreen") + 200).indexOf("exported=\"false\"") > 0);

        System.out.println("LastPlanTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
