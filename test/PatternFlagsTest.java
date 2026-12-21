import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * No regex flags anywhere in the app.
 *
 * Pattern.UNICODE_CHARACTER_CLASS is 256. A desktop JVM accepts it; Android's libcore throws
 * "IllegalArgumentException: Unsupported flags: 256". In a static initializer that becomes ExceptionInInitializerError
 * and takes the whole class with it, and two classes did exactly that on the sentence path (EthicsRules, then Hybrid):
 * every sentence killed the listening service on a phone while the mirror stayed green. It cost 41 releases
 * (8.23 to 8.63) before the emulator saw it, so it is checked here, on the source, instead of waiting for a phone.
 */
public class PatternFlagsTest {
    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("ok   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        List<String> files = new ArrayList<String>();
        Files.walk(Paths.get("src")).filter(p -> p.toString().endsWith(".java")).forEach(p -> files.add(p.toString()));
        Collections.sort(files);

        int flagConstants = 0, flagArgs = 0;
        for (String f : files) {
            List<String> lines = Files.readAllLines(Paths.get(f), StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String l = lines.get(i);
                int comment = l.indexOf("//");
                String code = comment >= 0 ? l.substring(0, comment) : l;
                if (code.contains("*")) continue;   // javadoc lines
                // a flag constant used as a value: Pattern.CASE_INSENSITIVE, Pattern.UNICODE_CHARACTER_CLASS, ...
                for (String flag : new String[] {"UNICODE_CHARACTER_CLASS", "UNICODE_CASE", "CANON_EQ", "COMMENTS",
                        "LITERAL", "MULTILINE", "DOTALL", "UNIX_LINES", "CASE_INSENSITIVE"}) {
                    if (code.contains("Pattern." + flag)) {
                        flagConstants++;
                        System.out.println("     " + f + ":" + (i + 1) + "  Pattern." + flag);
                    }
                }
                // Pattern.compile("...", flags)
                int at = code.indexOf("Pattern.compile(");
                if (at >= 0) {
                    int close = code.lastIndexOf(')');
                    int comma = code.indexOf(',', at);
                    if (comma > 0 && comma < close) {
                        flagArgs++;
                        System.out.println("     " + f + ":" + (i + 1) + "  Pattern.compile(..., flags)");
                    }
                }
            }
        }
        t(files.size() > 50, "the scan reads the app's sources (" + files.size() + " files)");
        t(flagConstants == 0, "no Pattern flag constant is used anywhere in src (" + flagConstants + ")");
        t(flagArgs == 0, "no Pattern.compile takes a flags argument (" + flagArgs + ")");

        // and the two classes that did crash must keep their own guard: no flag, and the Unicode whitespace spelled out
        for (String f : new String[] {"src/ai/ingobia/voice/EthicsRules.java", "src/ai/ingobia/voice/Hybrid.java"}) {
            String s = new String(Files.readAllBytes(Paths.get(f)), StandardCharsets.UTF_8);
            t(s.contains("FLAGS = 0"), f + " compiles its patterns with no flags");
            t(s.contains("\\u00A0"), f + " spells out the Unicode whitespace instead of asking for a flag");
        }

        System.out.println(fail == 0 ? "PASS PatternFlagsTest" : "FAIL PatternFlagsTest: " + fail);
        if (fail != 0) System.exit(1);
    }
}
