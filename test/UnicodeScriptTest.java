import ai.ingobia.voice.ArabicText;
import ai.ingobia.voice.Clock;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A Unicode class the desktop accepts and the phone rejects, and the check that stops the next one.
 *
 * <p>Found on the emulator, 22 December, by driving the corpus through the real service: the first timer sentence
 * («شغل المؤقت …») reached {@link Clock#duration}, {@code String.replaceAll} compiled a pattern holding
 * {@code \p{IsArabic}}, and libcore answered {@code PatternSyntaxException: U_ILLEGAL_ARGUMENT_ERROR}. The exception
 * was on the turn's own thread, so it took the whole process down - and every later sentence in that run was measured
 * as silence, which is the shape of a defect that reads as a bad app rather than a dead one.
 *
 * <p>This is the third time the same kind of difference has cost a release (Pattern.UNICODE_CHARACTER_CLASS in
 * EthicsRules and in Hybrid, 21 December). So the rule is not "remember"; it is a scan: no file under src may carry
 * an Is-prefixed Unicode class, and the Arabic range that replaced it must behave the way the old one did.
 */
public class UnicodeScriptTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("ok   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    /**
     * The forms of {@code \p{...}} that both the desktop JVM and Android's libcore accept: the general categories and
     * {@code Punct}, which is what this app uses. Everything else - a script name, an Is- or In- prefixed name, a
     * binary property - is refused, because the phone is the only place the difference shows up and it shows up as a
     * crash on a sentence he says.
     *
     * <p>Main's rule, 22 December: «أي إصدار بيتنشر لازم يعدي فحص الصيغ \p{...} … الغلط في الفحص نفسه كان أخطر من
     * العيب.» So the check is a whitelist of forms, not a hunt for one bad name: a name nobody has thought of yet is
     * refused by default.
     */
    static final java.util.Set<String> ALLOWED = new java.util.HashSet<String>(java.util.Arrays.asList(
            "L", "Lu", "Ll", "Lt", "Lm", "Lo",
            "M", "Mn", "Mc", "Me",
            "N", "Nd", "Nl", "No",
            "P", "Pc", "Pd", "Ps", "Pe", "Pi", "Pf", "Po", "Punct",
            "S", "Sm", "Sc", "Sk", "So",
            "Z", "Zs", "Zl", "Zp",
            "C", "Cc", "Cf", "Co", "Cn"));

    /** Every {@code \p{...}} in a line of code, by the name inside it. */
    static java.util.List<String> classes(String line) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        int at = line.indexOf("\\p{");
        while (at >= 0) {
            int end = line.indexOf('}', at);
            if (end < 0) break;
            out.add(line.substring(at + 3, end));
            at = line.indexOf("\\p{", end);
        }
        return out;
    }

    /** A line of source with its comment part removed: a comment may name the bad class, code may not use it. */
    static String code(String line) {
        String l = line;
        int at = l.indexOf("//");
        if (at >= 0) l = l.substring(0, at);
        int star = l.indexOf("*");
        if (star >= 0 && l.trim().startsWith("*")) l = l.substring(0, star);
        return l;
    }

    public static void main(String[] a) throws Exception {
        // ---- the scan: no Is-prefixed Unicode class in any file the app ships ----
        List<String> bad = new ArrayList<String>();
        int files = 0;
        try (Stream<Path> walk = Files.walk(Paths.get("src"))) {
            for (Path p : (Iterable<Path>) walk.filter(x -> x.toString().endsWith(".java"))::iterator) {
                files++;
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    for (String name : classes(code(lines.get(i)))) {
                        if (!ALLOWED.contains(name)) bad.add(p + ":" + (i + 1) + " \\p{" + name + "}");
                    }
                }
            }
        }
        t(files > 400, "the scan reads the files the app ships (" + files + ")");
        t(bad.isEmpty(), "every \\p{...} under src is a form the phone accepts"
                + (bad.isEmpty() ? "" : ": " + bad));

        // the check has to bite on the line that shipped, and on the shapes nobody has used yet, or it is decoration
        String killed = "dur.replaceAll(\"الساعه\\\\s+(\\\\p{IsArabic}|[0-9])\", \"$1\");";
        t(classes(code(killed)).contains("IsArabic"), "the check would catch the line that killed the app");
        t(classes(code("x.split(\"[^\\\\p{InArabic}]+\")")).contains("InArabic"), "an In- block name is refused too");
        t(classes(code("x.replaceAll(\"\\\\p{Arabic}\", \"\")")).contains("Arabic"), "a bare script name is refused");
        t(classes(code("x.matches(\"\\\\p{IsAlphabetic}\")")).contains("IsAlphabetic"), "a binary property is refused");
        t(classes(code("x.split(\"[^\\\\p{L}\\\\p{N}]+\")")).size() == 2, "the categories the app uses are read");
        t(!code("     * a comment may name \\p{IsArabic} without using it").contains("\\p{"),
                "a comment may name the class; only code is checked");

        // ---- the replacement: the Arabic script, in ranges both the phone and the computer accept ----
        String arabic = ArabicText.ARABIC;
        t(Pattern.compile(arabic).matcher("٩").find(), "the range matches an Arabic-Indic digit");
        t(Pattern.compile(arabic).matcher("١٢٣").find(), "the range matches Arabic-Indic digits");
        t(Pattern.compile(arabic).matcher("س").find(), "the range matches an Arabic letter");
        t(Pattern.compile(arabic).matcher("۰").find(), "the range matches an extended Arabic-Indic digit");
        t(!Pattern.compile(arabic).matcher("9").find(), "the range does not match a Latin digit");
        t(!Pattern.compile(arabic).matcher("a").find(), "the range does not match a Latin letter");
        t(!Pattern.compile(arabic).matcher(" ").find(), "the range does not match a space");

        // ---- and the behaviour it was written for is unchanged ----
        // «الساعة ٩» is a clock reading, not a stretch of an hour: the definite article and the hour come out, and
        // what is left is not one hour from now (owner's seventh set, U18)
        long clockNine = Clock.duration("فكرني الساعة ٩ بالدوا");
        t(clockNine != 3600000L, "«الساعة ٩» is a clock reading, not one hour (" + clockNine + ")");
        long twoHours = Clock.duration("شغل المؤقت ساعتين");
        t(twoHours == 7200000L, "«ساعتين» is still two hours (" + twoHours + ")");
        long twenty = Clock.duration("بعد ٢٠ دقيقة");
        t(twenty == 1200000L, "«بعد ٢٠ دقيقة» is still twenty minutes (" + twenty + ")");
        long afterHour = Clock.duration("بعد ساعة");
        t(afterHour == 3600000L, "«بعد ساعة» is still an hour (" + afterHour + ")");

        System.out.println(pass + " ok, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
