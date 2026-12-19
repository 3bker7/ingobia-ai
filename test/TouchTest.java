import java.io.File;

/**
 * A button is measured in dp and is at least 48dp tall (Ahmed's screen review, items 7, 8 and 9, 19 December).
 *
 * <p>Item 9: `ChooseNext` and `ChooseTap` set their padding in raw pixels - 24 and 28 px are 8-9dp on a 3x screen, so
 * the same code drew a hairline gap on his phone and a thumb-sized one on a cheap one. Item 8, as added by main: the
 * header chips on «إعدادات إنجوبيا» were 13sp in about 28dp. A number without a unit is a guess about the phone.
 */
public final class TouchTest {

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

    /** True when a layout call is given a number with no dp() around it: that number is a pixel on some phone. */
    static boolean rawPixels(String src, String call) {
        int at = 0;
        while (true) {
            at = src.indexOf(call, at);
            if (at < 0) return false;
            int open = at + call.length();
            int close = src.indexOf(")", open);
            if (close < 0) return false;
            String args = src.substring(open, close);
            // a size argument must be wrapped in dp(...); 0 is the one number that means the same everywhere
            String[] parts = args.split(",");
            for (int i = 0; i < parts.length; i++) {
                String v = parts[i].trim();
                if (v.length() == 0) continue;
                if (v.equals("0") || v.equals("-1") || v.equals("-2")) continue;
                if (v.indexOf("dp(") >= 0) continue;
                if (v.indexOf("ViewGroup.") >= 0 || v.indexOf("LayoutParams") >= 0) continue;
                return true;
            }
            at = close;
        }
    }

    /** The smallest text size written in a file, or 99 when it writes none. */
    static int smallestText(String src) {
        int smallest = 99;
        int at = 0;
        while (true) {
            at = src.indexOf("setTextSize(", at);
            if (at < 0) return smallest;
            int open = at + "setTextSize(".length();
            int close = src.indexOf(")", open);
            if (close < 0) return smallest;
            String v = src.substring(open, close).trim();
            try { smallest = Math.min(smallest, Integer.parseInt(v)); } catch (NumberFormatException ignored) { }
            at = close;
        }
    }

    public static void main(String[] a) {
        File r = root();
        String[] screens = {"src/ai/ingobia/voice/ChooseNext.java", "src/ai/ingobia/voice/ChooseTap.java"};

        // --- no raw pixels: every size goes through dp(), so the same code is the same size on every phone
        for (int i = 0; i < screens.length; i++) {
            String src = read(r, screens[i]);
            ok("dp() is in " + screens[i], src.indexOf("private int dp(int v)") >= 0);
            ok("no padding in raw pixels in " + screens[i], src.indexOf("setPadding(40") < 0
                    && src.indexOf("setPadding(24") < 0);
            ok("no raw top margin in " + screens[i], src.indexOf("topMargin = 20;") < 0);
            ok("and the buttons take the 48dp floor in " + screens[i], src.indexOf("setMinHeight(dp(48))") >= 0);
            ok("no margins in raw pixels in " + screens[i], !rawPixels(src, "setMargins("));
            ok("and no padding in raw pixels either", !rawPixels(src, "setPadding("));
        }

        // --- the header chips on the settings screen are buttons too
        String main = read(r, "src/ai/ingobia/voice/MainActivity.java");
        ok("the lookup chip is 18sp", main.indexOf("lookupSwitch") >= 0 && main.indexOf("18, SOFT, true") >= 0);
        ok("the log chip is 18sp", main.indexOf("label(LogCopy.CHIP, 18, SOFT, true)") >= 0);
        ok("the try chip is 18sp", main.indexOf("label(\"جرّب حركة\", 18, SOFT, true)") >= 0);
        ok("the log chip takes the 48dp floor", main.indexOf("logBtn.setMinHeight(dp(48))") >= 0);
        ok("the try chip takes it too", main.indexOf("tryBtn.setMinHeight(dp(48))") >= 0);
        ok("and the lookup chip as well", main.indexOf("lookupSwitch.setMinHeight(dp(48))") >= 0);

        // --- items 19 and 20 (19 December): no text under 18sp on the pages he reads, and the delete controls are
        // buttons with a 48dp body, not small words that happen to be pressable
        String[] pages = {"src/ai/ingobia/voice/LearnedPage.java", "src/ai/ingobia/voice/ConfirmRecords.java",
                "src/ai/ingobia/voice/ConfirmRoute.java"};
        for (int i = 0; i < pages.length; i++) {
            String src = read(r, pages[i]);
            ok("nothing under 18sp in " + pages[i], smallestText(src) >= 18);
        }
        String learned = read(r, "src/ai/ingobia/voice/LearnedPage.java");
        ok("the delete control is a button", learned.indexOf("del.setMinHeight(dp(48))") >= 0);
        ok("and so is the wipe control", learned.indexOf("wipe.setMinHeight(dp(48))") >= 0);

        System.out.println("TouchTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
