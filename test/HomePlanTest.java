import ai.ingobia.voice.HomePlan;
import java.io.File;
import java.util.List;

/**
 * The first screen, held by a test so it stays the design when nobody is looking at a picture.
 *
 * <p>His two orders, 16 December: the screen is the microphone, «ادخل» and «عالم إنجوبيا» and nothing else, and
 * the line that teaches him to call the app by name stays. «جرّب حركة» was on the screen and it is not a place.
 */
public final class HomePlanTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(File r, String path, String needle) {
        try {
            String t = new String(java.nio.file.Files.readAllBytes(new File(r, path).toPath()),
                    java.nio.charset.Charset.forName("UTF-8"));
            return t.indexOf(needle) >= 0;
        } catch (Exception e) {
            System.out.println("could not read " + path + ": " + e);
            return false;
        }
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    public static void main(String[] a) {
        // --- the pack is down: the design, in order, and no fourth place
        List<String> down = HomePlan.parts(true);
        ok("the pack is down and the screen is five parts, not more: " + down.size(), down.size() == 5);
        ok("the name is first", HomePlan.TITLE.equals(down.get(0)));
        ok("the microphone says what to do", HomePlan.MIC.equals(down.get(1)));
        ok("the line that teaches the name is there", HomePlan.CALL.equals(down.get(2)));
        ok("«ادخل» is the first place", HomePlan.ENTER.equals(down.get(3)));
        ok("«عالم إنجوبيا» is the second place", HomePlan.WORLD.equals(down.get(4)));
        ok("two places, not three", down.indexOf(HomePlan.ENTER) < down.indexOf(HomePlan.WORLD));

        // --- the call line is never empty: an empty line teaches nothing
        ok("the call line has words", HomePlan.callLine() != null && HomePlan.callLine().length() > 3);
        ok("and it names the app the way he calls it", HomePlan.callLine().indexOf("يا إنجوبيا") >= 0);

        // --- «جرّب حركة» is a test button inside «ادخل», never a place on the first screen
        ok("«جرّب حركة» is not on the first screen", !HomePlan.showsTryIt());
        ok("and the first screen does not list it", !down.contains(HomePlan.TRY_IT));

        // --- the voice pack line is not part of the design: it shows only while the voice is missing
        List<String> missing = HomePlan.parts(false);
        ok("while the voice is missing there is one more line: " + missing.size(), missing.size() == 6);
        ok("and it is the last line, under the two places",
                HomePlan.PACK_LINE.equals(missing.get(missing.size() - 1)));
        ok("it says where the voice lives", HomePlan.PACK_LINE.indexOf("ادخل") >= 0);
        ok("it is a line, not a button: no download word in it", HomePlan.PACK_LINE.indexOf("نزّل الصوت") == 0);

        // --- item 5 (19 December): a voice that was never downloaded is not a voice that is broken
        ok("the missing voice says to download it, and where",
                HomePlan.PACK_MISSING.indexOf("تنزّل") >= 0 && HomePlan.PACK_MISSING.indexOf("ادخل") >= 0);
        ok("a broken voice is a different sentence", !HomePlan.PACK_MISSING.equals(HomePlan.PACK_BROKEN));
        ok("the engine's own words for a missing pack become the download line",
                HomePlan.PACK_MISSING.equals(HomePlan.shortLine("الحزمة مش موجودة")));
        ok("and so does the engine picker's line",
                HomePlan.PACK_MISSING.equals(HomePlan.shortLine("فوسك مش جاهز: محتاج ننزّل الحزمة")));
        ok("a pack that is here and will not load is still a problem",
                HomePlan.PACK_BROKEN.equals(HomePlan.shortLine("الحزمة باظت")));
        ok("nothing heard is its own line", HomePlan.shortLine("").indexOf("دوس تاني") >= 0);
        ok("the line never runs long", HomePlan.shortLine("كلام كتير جداً من المحرك مالوش لازمة خالص هنا").length() <= 24);

        // --- the three faces ship inside the app, or the design changes with the phone's own font
        File r = root();
        // --- item 17 (19 December): the status line is the instruction, so it is not the smallest thing
        ok("the status line is at least 20sp: " + HomePlan.STATUS_SP, HomePlan.STATUS_SP >= 20);
        ok("and it is the darkest ink, not the grey", HomePlan.STATUS_INK == 0xFF141414);
        ok("the screen takes both from the plan", has(root(), "src/ai/ingobia/voice/Home.java", "HomePlan.STATUS_SP")
                && has(root(), "src/ai/ingobia/voice/Home.java", "HomePlan.STATUS_INK"));

        // --- item 11 (19 December): the microphone button has a name for TalkBack, and it is true in both states
        ok("the microphone has a name", HomePlan.micDescription(false) != null
                && HomePlan.micDescription(false).length() > 3);
        ok("and the name says what it does now: " + HomePlan.micDescription(true),
                HomePlan.MIC_STOP.equals(HomePlan.micDescription(true)));
        ok("the two names are different", !HomePlan.micDescription(true).equals(HomePlan.micDescription(false)));
        ok("neither has Latin letters", !HomePlan.micDescription(true).matches(".*[A-Za-z].*"));
        ok("the screen gives the button its name", has(r, "src/ai/ingobia/voice/Home.java", "mic.setContentDescription(HomePlan.micDescription(false))"));
        ok("and keeps it true while listening", has(r, "src/ai/ingobia/voice/Home.java", "mic.setContentDescription(HomePlan.micDescription(true))"));

        ok("the regular face is in the app: " + HomePlan.FONT_REGULAR,
                new File(r, "assets/" + HomePlan.FONT_REGULAR).isFile());
        ok("the medium face is in the app", new File(r, "assets/" + HomePlan.FONT_MEDIUM).isFile());
        ok("the bold face is in the app", new File(r, "assets/" + HomePlan.FONT_BOLD).isFile());
        ok("the build puts the assets inside the apk",
                has(r, "build.sh", "-A assets"));

        // --- and the screen reads its words from this one place
        ok("the screen takes its words from here", has(r, "src/ai/ingobia/voice/Home.java", "HomePlan.MIC"));
        ok("and the call line too", has(r, "src/ai/ingobia/voice/Home.java", "HomePlan.callLine(AiSettings.name(this))"));
        ok("and the pack line", has(r, "src/ai/ingobia/voice/Home.java", "HomePlan.PACK_LINE"));

        System.out.println("HomePlanTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
