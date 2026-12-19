import ai.ingobia.voice.Ink;
import java.io.File;

/**
 * «إلغاء» may be read, and it must look like something that can be pressed.
 *
 * <p>Ahmed's screen review, 19 December, item 4. The measure first: the grey it used to be drawn in was never below
 * the 4.5:1 rule on the dark confirm screens - #B8BEC6 on #101418 is 9.88:1 - so the defect was not the ratio. What
 * was wrong is that a thin grey word with no shape around it reads as a disabled label, and a cancel that looks
 * disabled is a cancel he will not press. It is drawn as a button now, in the same ink as the words around it.
 *
 * <p>This test computes the ratios from the colours that ship, and checks the screens use them.
 */
public final class InkTest {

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
        // --- the measure itself, against the two ends everyone knows
        ok("the same colour has no contrast: " + Ink.ratio(0xFFFFFFFF, 0xFFFFFFFF),
                Math.abs(Ink.ratio(0xFFFFFFFF, 0xFFFFFFFF) - 1.0) < 0.01);
        ok("black on white is the top of the scale: " + Ink.ratio(0xFF000000, 0xFFFFFFFF),
                Math.abs(Ink.ratio(0xFF000000, 0xFFFFFFFF) - 21.0) < 0.2);

        // --- what ships now is readable on both grounds
        ok("«إلغاء» on the dark ground: " + Ink.ratio(Ink.CANCEL_DARK, Ink.DARK),
                Ink.readable(Ink.CANCEL_DARK, Ink.DARK));
        ok("«إلغاء» on the cream ground: " + Ink.ratio(Ink.CANCEL_CREAM, Ink.CREAM),
                Ink.readable(Ink.CANCEL_CREAM, Ink.CREAM));

        // --- and the old grey, said plainly: it was never a ratio failure, and the test records the number
        double old = Ink.ratio(Ink.OLD_GREY, Ink.DARK);
        ok("the old grey was already past the rule on the dark ground: " + old, old >= Ink.MIN);
        ok("and it fails on the cream ground: " + Ink.ratio(Ink.OLD_GREY, Ink.CREAM),
                !Ink.readable(Ink.OLD_GREY, Ink.CREAM));

        // --- the screens use the colours, and the button has a shape, so it does not read as a disabled label
        File r = root();
        String[] dark = {"src/ai/ingobia/voice/ConfirmPlan.java",
                "src/ai/ingobia/voice/ConfirmRoute.java",
                "src/ai/ingobia/voice/ConfirmRecords.java"};
        for (int i = 0; i < dark.length; i++) {
            ok("the cancel in " + dark[i] + " no longer takes the old grey",
                    !has(r, dark[i], "no.setTextColor(Color.parseColor(\"#B8BEC6\"))"));
            ok("it takes its colour from the one place in " + dark[i], has(r, dark[i], "Ink.CANCEL_DARK"));
            ok("and it has a shape he can see in " + dark[i], has(r, dark[i], "cancelBg.setStroke"));
            ok("and it is big enough to press in " + dark[i], has(r, dark[i], "no.setMinHeight(dp(88))"));
        }
        ok("the status question uses the cream ink", has(r, "src/ai/ingobia/voice/ConfirmStatus.java", "Ink.CANCEL_CREAM"));
        ok("and it is a button too", has(r, "src/ai/ingobia/voice/ConfirmStatus.java", "cancelBg.setStroke"));

        System.out.println("InkTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
