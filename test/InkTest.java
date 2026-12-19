import ai.ingobia.voice.Ink;
import java.io.File;

/**
 * «إلغاء» may be read, it must look like something that can be pressed, and every colour is measured against the
 * ground of its own screen.
 *
 * <p>Ahmed's screen review, 19 December, item 4. The first measure said the grey was never a ratio failure on the
 * dark confirm screens (#B8BEC6 on #101418 is 9.88:1); what was wrong is that a thin grey word with no shape reads
 * as a disabled label, so it is a button now. The second measure is main's rule from the same day, after the first
 * fix shipped the dark screens' ink onto a cream screen and the button disappeared at 1.15:1: a colour chosen
 * without its own screen's ground is a guess. `groundOf` reads the ground out of each screen's own source, so this
 * test measures what is drawn, not what was intended.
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

    /** The colour a screen is drawn on: written either as parseColor("#RRGGBB") or as a 0xAARRGGBB literal. */
    static int groundOf(String src) {
        String a = "setBackgroundColor(Color.parseColor(\"#";
        int at = src.indexOf(a);
        if (at >= 0) {
            String hex = src.substring(at + a.length(), at + a.length() + 6);
            return (int) (Long.parseLong(hex, 16) | 0xFF000000L);
        }
        String b = "setBackgroundColor(0xFF";
        at = src.indexOf(b);
        if (at >= 0) return (int) Long.parseLong("FF" + src.substring(at + b.length(), at + b.length() + 6), 16);
        return 0;
    }

    /** Which ink the cancel is drawn in, by the constant's own name, so the test cannot pick the wrong one. */
    static String inkOf(String src) {
        String a = "no.setTextColor(Ink.";
        int at = src.indexOf(a);
        if (at < 0) return "";
        int end = src.indexOf(")", at);
        return end > at ? src.substring(at + a.length(), end).trim() : "";
    }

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
        ok("«إلغاء» on the route screen's cream: " + Ink.ratio(Ink.CANCEL_CREAM, Ink.CREAM_ROUTE),
                Ink.readable(Ink.CANCEL_CREAM, Ink.CREAM_ROUTE));

        // --- the quiet grey on the cream screens (item 8, 19 December): #7A7364 was 4.15:1 and the hint 2.63:1
        ok("the quiet grey on #F6F0E4: " + Ink.ratio(Ink.QUIET_ON_CREAM, 0xFFF6F0E4),
                Ink.readable(Ink.QUIET_ON_CREAM, 0xFFF6F0E4));
        ok("the quiet grey on #F7F5F0: " + Ink.ratio(Ink.QUIET_ON_CREAM, 0xFFF7F5F0),
                Ink.readable(Ink.QUIET_ON_CREAM, 0xFFF7F5F0));
        ok("the grey the settings screen used was under the rule: " + Ink.ratio(0xFF7A7364, 0xFFF6F0E4),
                !Ink.readable(0xFF7A7364, 0xFFF6F0E4));
        ok("and so was its hint: " + Ink.ratio(0xFF9C9584, 0xFFF6F0E4),
                !Ink.readable(0xFF9C9584, 0xFFF6F0E4));

        // --- and the old grey, said plainly: it was never a ratio failure on dark, and the test records the number
        double old = Ink.ratio(Ink.OLD_GREY, Ink.DARK);
        ok("the old grey was already past the rule on the dark ground: " + old, old >= Ink.MIN);
        ok("and it fails on the cream ground: " + Ink.ratio(Ink.OLD_GREY, Ink.CREAM),
                !Ink.readable(Ink.OLD_GREY, Ink.CREAM));

        // --- every cancel is measured against the ground of the screen it is drawn on (main's rule, 19 December)
        File r = root();
        String[] screens = {"src/ai/ingobia/voice/ConfirmPlan.java",
                "src/ai/ingobia/voice/ConfirmRecords.java",
                "src/ai/ingobia/voice/ConfirmRoute.java",
                "src/ai/ingobia/voice/ConfirmStatus.java"};
        for (int i = 0; i < screens.length; i++) {
            String src = read(r, screens[i]);
            int bg = groundOf(src);
            ok("the ground of " + screens[i] + " is written in the file", bg != 0);
            String inkName = inkOf(src);
            ok("and the cancel ink is named in the file: " + inkName, inkName.length() > 0);
            if (bg == 0 || inkName.length() == 0) continue;
            int ink = "CANCEL_DARK".equals(inkName) ? Ink.CANCEL_DARK : Ink.CANCEL_CREAM;
            double got = Ink.ratio(ink, bg);
            ok("the cancel drawn in " + inkName + " on #" + Integer.toHexString(bg & 0xFFFFFF)
                    + " is readable: " + got, Ink.readable(ink, bg));
            ok("and the cancel no longer takes the old grey in " + screens[i],
                    !has(r, screens[i], "no.setTextColor(Color.parseColor(\"#B8BEC6\"))"));
            ok("and it has a shape he can see in " + screens[i], has(r, screens[i], "cancelBg.setStroke"));
            ok("and it is big enough to press in " + screens[i], has(r, screens[i], "no.setMinHeight(dp(88))"));
        }

        // --- the settings screen draws its small print in the quiet grey, not in the two greys that failed
        ok("the settings screen takes the quiet grey from here",
                has(r, "src/ai/ingobia/voice/MainActivity.java", "MUTED = Ink.QUIET_ON_CREAM"));
        ok("and its hint too", has(r, "src/ai/ingobia/voice/MainActivity.java", "setHintTextColor(Ink.QUIET_ON_CREAM)"));
        ok("and the old greys are gone from it",
                !has(r, "src/ai/ingobia/voice/MainActivity.java", "0xFF7A7364")
                        && !has(r, "src/ai/ingobia/voice/MainActivity.java", "0xFF9C9584"));

        System.out.println("InkTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
