import ai.ingobia.voice.FontPlan;
import java.io.File;

/**
 * The font size control (Ahmed's screen review, 19 December, item 12): three sizes, one press, and a choice kept.
 */
public final class FontPlanTest {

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
        // --- three sizes, in order, and the design size is the first
        ok("there are three sizes: " + FontPlan.SCALES.length, FontPlan.SCALES.length == 3);
        ok("the first is the design size", FontPlan.SCALES[0] == 1.0f);
        ok("and they only get bigger", FontPlan.SCALES[1] > FontPlan.SCALES[0] && FontPlan.SCALES[2] > FontPlan.SCALES[1]);
        ok("every size has a name", FontPlan.LABELS.length == FontPlan.SCALES.length);

        // --- a stored value that is not one of the three falls back to the design size, never to a broken screen
        ok("nothing stored is the design size", FontPlan.step(0) == 0);
        ok("a value past the end falls back", FontPlan.step(9) == 0);
        ok("a negative falls back", FontPlan.step(-3) == 0);
        ok("and the scale of that fallback is the design size", FontPlan.scale(9) == 1.0f);

        // --- the press moves to the next size and wraps, so the last press is not a dead end
        ok("one press from the first is the second", FontPlan.next(0) == 1);
        ok("and from the second the third", FontPlan.next(1) == 2);
        ok("and from the last it goes back to the first", FontPlan.next(2) == 0);

        // --- the words: what it is now, and what the press will do
        ok("the head is his words", FontPlan.HEAD.length() > 3);
        ok("the line says what a press does", FontPlan.pressLine(0).indexOf("دوس") >= 0);
        ok("and it says where he is now", FontPlan.pressLine(0).indexOf(FontPlan.label(0)) >= 0);
        ok("no Latin letters in the words", !FontPlan.pressLine(1).matches(".*[A-Za-z].*")
                && !FontPlan.label(2).matches(".*[A-Za-z].*"));

        // --- the control is on «ادخل», it keeps the choice, and the screens take the size from it
        File r = root();
        ok("the control is on «ادخل»", has(r, "src/ai/ingobia/voice/EnterScreen.java", "fontRow()"));
        ok("a press keeps the choice", has(r, "src/ai/ingobia/voice/EnterScreen.java", "FontScale.save(EnterScreen.this, next)"));
        ok("and the screen redraws at it", has(r, "src/ai/ingobia/voice/EnterScreen.java", "recreate()"));
        String[] screens = {"Home", "EnterScreen", "ElderActivity", "ConfirmStatus", "ShapeScreen"};
        for (int i = 0; i < screens.length; i++) {
            ok("the size reaches " + screens[i],
                    has(r, "src/ai/ingobia/voice/" + screens[i] + ".java", "attachBaseContext(FontScale.wrap(base))"));
        }
        ok("the choice is kept in one place", has(r, "src/ai/ingobia/voice/FontScale.java", "putInt(KEY, FontPlan.step(step))"));

        // --- every screen in the app takes his size, not only the five above (main's item 16, 19 December).
        // This is the guard that matters: a screen added tomorrow without the override fails here, not on his phone.
        java.io.File dir = new java.io.File(r, "src/ai/ingobia/voice");
        String[] all = dir.list();
        int everyScreen = 0;
        for (int i = 0; all != null && i < all.length; i++) {
            if (!all[i].endsWith(".java")) continue;
            String src = read(r, "src/ai/ingobia/voice/" + all[i]);
            if (src.indexOf("extends Activity") < 0 && src.indexOf("extends android.app.Activity") < 0) continue;
            everyScreen++;
            ok("his size reaches " + all[i], src.indexOf("attachBaseContext(FontScale.wrap(base))") >= 0);
        }
        ok("and there really are screens to check: " + everyScreen, everyScreen >= 20);

        System.out.println("FontPlanTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
