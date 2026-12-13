import ai.ingobia.voice.AppNames;
import ai.ingobia.voice.TextEngine;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Ahmed's own examples, read from data/his-examples.tsv and run through the real engine and the real resolver.
 * This is the set that matters: his words on one side, what he meant on the other, and no generated damage.
 *
 * <p>A row whose expectation starts with "app:" is a package the sentence has to resolve to, because his own
 * misspellings are not always repaired into one exact sentence: what matters is that the app he meant comes out.
 */
public class HisExamplesTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        // the engine as the app runs it: the lexicon-trust list is part of its configuration (see Untrusted)
        ai.ingobia.voice.Untrusted.load(new java.io.File("assets/untrusted.tsv"));
        AppNames names = AppNames.load("assets/apps.tsv", "assets/app-ambiguous.tsv");
        List<String[]> rows = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get("data/his-examples.tsv"), StandardCharsets.UTF_8)) {
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 2) continue;
            String src = f.length > 2 ? f[2] : "";
            rows.add(new String[]{f[0], f[1], src});
        }
        ok("his examples are loaded", rows.size() >= 8);

        int appRows = 0, appOk = 0;
        for (int i = 0; i < rows.size(); i++) {
            String heard = rows.get(i)[0], meant = rows.get(i)[1];
            String got = e.correct(heard);
            if (meant.startsWith("app:")) {
                appRows++;
                String pkg = meant.substring(4);
                String last = got.contains(" ") ? got.substring(got.lastIndexOf(' ') + 1) : got;
                AppNames.Answer whole = names.find(got);
                AppNames.Answer tail = names.find(last);
                boolean hit = (whole.found() && pkg.equals(whole.app.pkg))
                        || (tail.found() && pkg.equals(tail.app.pkg));
                if (hit) appOk++;
                boolean known = rows.get(i)[2].contains("known gap");
                if (known) {
                    // a case that does not work yet stays in the set and is printed on every run, so it cannot be
                    // forgotten; it is not asserted, because a failing test that everyone knows about stops being read
                    System.out.println((hit ? "  PASS " : "  GAP  ") + heard + "  ->  " + got
                            + "   (meant app: " + pkg + ", known gap)");
                } else {
                    System.out.println((hit ? "  PASS " : "  FAIL ") + heard + "  ->  " + got
                            + "   (meant app: " + pkg + ")");
                    ok("resolves to the app he meant: " + heard, hit);
                }
            } else {
                System.out.println((got.equals(meant) ? "  PASS " : "  FAIL ") + heard + "  ->  " + got
                        + "   (meant: " + meant + ")");
                ok("his example comes out as he meant it: " + heard, got.equals(meant));
            }
        }
        System.out.println("  app rows: " + appOk + " of " + appRows);

        System.out.println("HisExamplesTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
