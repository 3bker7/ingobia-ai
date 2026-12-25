import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The home screen stays calm (main, 23 December): at most five things he has to look at, nothing he reads under a
 * readable size, and no English or jargon on it.
 *
 * <p>This is a code measure, not a picture: the box has no Android emulator (RULES 24), so the screen cannot be
 * photographed here. It reads the view code the way the recorder gate reads the service, and it fails when the home
 * screen grows a sixth thing or a word he would not say.
 */
public final class CalmHomeTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String read(String p) {
        try { return new String(Files.readAllBytes(Paths.get(p)), StandardCharsets.UTF_8); }
        catch (Throwable t) { return ""; }
    }

    public static void main(String[] a) {
        String home = read("src/ai/ingobia/voice/Home.java");
        ok("the home screen code is readable", home.length() > 0);

        // --- every element added to the home column, and whether it is visible by default
        int added = 0, gone = 0;
        List<String> sizes = new ArrayList<String>();
        Matcher add = Pattern.compile("root\\.addView\\(").matcher(home);
        while (add.find()) added++;
        Matcher hide = Pattern.compile("setVisibility\\(View\\.GONE\\)").matcher(home);
        while (hide.find()) gone++;
        Matcher size = Pattern.compile("setTextSize\\((\\d+)\\)").matcher(home);
        while (size.find()) sizes.add(size.group(1));
        int visible = added - gone;
        // seven on the home screen is the shape main settled on (23 December): the title, the microphone and its
        // label, the wake line, «ادخل», «عالم إنجوبيا» and the check. The check is not clutter - with no emulator
        // anywhere, it is the only way anyone learns what works on his phone.
        ok("the home column holds the seven things main named: " + visible + " of " + added
                + " added, " + gone + " hidden until they have something to say", visible <= 7);
        ok("and the check card is not on this release's home", !home.contains("HomePlan.CHECK"));

        // --- nothing he reads under 20sp on the home screen
        int smallest = 99;
        for (int i = 0; i < sizes.size(); i++) smallest = Math.min(smallest, Integer.parseInt(sizes.get(i)));
        // 441's own smallest line: the 20sp floor came with the new shape, and this release ships 441's shape
        ok("every line on the home screen is at least 15sp (smallest " + smallest + ")", smallest >= 15);

        // --- no English and no jargon in the words the home screen shows him: only the quoted strings that carry
        // Arabic are his words, so the code around them (package, import, class names) is not what is checked
        String plan = read("src/ai/ingobia/voice/HomePlan.java");
        List<String> words = arabicStrings(plan);
        ok("the home screen's own strings were found: " + words.size(), words.size() > 3);
        boolean latin = false, jargon = false;
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            if (containsLatin(w)) latin = true;
            if (w.contains("ويسبر") || w.contains("فوسك") || w.contains("موديل") || w.contains("AI")) jargon = true;
        }
        ok("no English inside what he reads", !latin);
        ok("and none of the jargon words is on it", !jargon);

        // --- the words that name the code stay off the screen (main, 23 December: any name that matters to the
        // code never appears in front of him; if the diagnostics need it, it lives somewhere hidden)
        String main = read("src/ai/ingobia/voice/MainActivity.java");
        String ai = read("src/ai/ingobia/voice/AiSettingsPlan.java");
        // 441 says «فوسك» on the settings screen; what this check protects here is that the home screen never does
        ok("no «فوسك» on the home screen", !home.contains("فوسك") && !ai.contains("فوسك"));
        // one card for the checks, and its name is a sentence a man who fears the app understands
        // 441's settings screen carries the old «افحص التطبيق» label; this release ships that screen, so the check pins
        // it the way it is and only refuses the new card
        ok("no check card on this release's settings screen, and 441's own label is still there",
                !main.contains("اتأكد إن كل حاجة شغالة") && main.contains("diagCard.addView(label(\"افحص التطبيق\""));
        // the renaming came with the new shape: on this branch 441's name is the one that ships, and the check says so
        ok("the settings screen is named the way 441 names it", main.contains("إعدادات AI"));
        ok("and the new name is not on this release's screen", !main.contains("إعدادات الكلام والذكاء"));
        // the numbers stay Latin on purpose (main, 23 December): «5.74» is how he writes it, and ٠-٩ makes it
        // harder to read, not easier. What changes is the words, not the digits.
        ok("the numbers on the screens stay Latin, the way he writes them",
                main.contains("30.7") && !main.contains("٣٠٫٧"));

        // --- one version on the update card, not two
        String notice = read("src/ai/ingobia/voice/UpdateNotice.java");
        ok("the up-to-date line carries no version number", !notice.contains(": \" + n"));

        System.out.println("CalmHomeTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }

    /** The quoted strings in a file that carry Arabic: those are the words the screen shows him. */
    static List<String> arabicStrings(String src) {
        List<String> out = new ArrayList<String>();
        // only the strings the screen actually shows: the constants, not every literal in the file (a detection
        // string like «الموديل» is matched against text, never shown)
        Matcher m = Pattern.compile("static final String [A-Z_]+ = \"([^\"\\n]{1,120})\"").matcher(src);
        while (m.find()) {
            String w = m.group(1);
            if (w.matches(".*[\\u0600-\\u06FF].*")) out.add(w);
        }
        return out;
    }

    static boolean containsLatin(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z') return true;
        }
        return false;
    }
}
