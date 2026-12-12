import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The app says it runs on Android 7, and twice already a call that arrived in Android 8 got in and stopped
 * the app on an older phone: String.join and java.nio.file.Files. The build accepts both, the compiler
 * accepts both, and only a phone says no.
 *
 * This test reads the sources and refuses the symbols that only exist above Android 7. A hit is not always
 * a bug — a call inside a Build.VERSION.SDK_INT guard is fine — so a hit fails the suite and asks for a
 * decision instead of guessing: wrap it the way Io.java does, or add it here with the reason.
 */
public class ApiLevelTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** Symbols that arrived after Android 7 (API 24), with the version that brought them. */
    static final String[][] FORBIDDEN = {
            {"java.time.", "26"},
            {"java.nio.file.", "26"},
            {"java.util.Base64", "26"},
            {"String.join(", "26"},
            {"List.of(", "30"},
            {"Map.of(", "30"},
            {"Set.of(", "30"},
            {"requireNonNullElse", "30"},
            {"Objects.checkIndex", "30"},
            {".isBlank()", "33"},
            {".strip()", "33"},
            {".repeat(", "33"},
            {".toList()", "34"},
            {"Optional.isEmpty(", "33"},
    };

    /** Removes comments and string literals, so a symbol named in prose is not a hit. */
    static String code(String src) {
        StringBuilder out = new StringBuilder();
        int i = 0;
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (c == '/' && i + 1 < n && src.charAt(i + 1) == '/') {
                while (i < n && src.charAt(i) != '\n') i++;
            } else if (c == '/' && i + 1 < n && src.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < n && !(src.charAt(i) == '*' && src.charAt(i + 1) == '/')) i++;
                i += 2;
            } else if (c == '"') {
                i++;
                while (i < n && src.charAt(i) != '"') { if (src.charAt(i) == '\\') i++; i++; }
                i++;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    /** The first forbidden symbol in this source, or "" when it is clean. */
    static String hit(String src) {
        String c = code(src);
        for (int i = 0; i < FORBIDDEN.length; i++) {
            if (c.indexOf(FORBIDDEN[i][0]) >= 0) return FORBIDDEN[i][0] + " (Android " + FORBIDDEN[i][1] + ")";
        }
        return "";
    }

    public static void main(String[] a) throws Exception {
        // the matcher itself, so a broken scanner cannot pass silently
        ok("the scanner sees a forbidden call", hit("class X { void f() { String.join(\",\", a); } }").length() > 0);
        ok("and it does not see one named in a comment",
                hit("// String.join arrived in Android 8\nclass X { }").length() == 0);
        ok("nor one named inside a string", hit("class X { String s = \"String.join(x)\"; }").length() == 0);

        File dir = new File("src/ai/ingobia/voice");
        File[] files = dir.listFiles();
        ok("the sources are where the test expects them", files != null && files.length > 50);
        int scanned = 0;
        List<String> bad = new ArrayList<String>();
        for (int i = 0; files != null && i < files.length; i++) {
            String name = files[i].getName();
            if (!name.endsWith(".java")) continue;
            scanned++;
            String src = new String(Files.readAllBytes(files[i].toPath()), StandardCharsets.UTF_8);
            String h = hit(src);
            if (h.length() > 0) bad.add(name + ": " + h);
        }
        for (int i = 0; i < bad.size(); i++) System.out.println("   ABOVE ANDROID 7 — " + bad.get(i));
        ok("no source uses an API the app says it does not need", bad.isEmpty());
        System.out.println("     scanned " + scanned + " files against " + FORBIDDEN.length + " symbols");

        System.out.println("ApiLevelTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
