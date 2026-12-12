import ai.ingobia.voice.TextEngine;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Ahmed's own examples, read from data/his-examples.tsv and run through the real engine. This is the set that
 * matters: his words on one side, what he meant on the other, and no generated damage anywhere in it.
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
        List<String[]> rows = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get("data/his-examples.tsv"), StandardCharsets.UTF_8)) {
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 2) continue;
            rows.add(new String[]{f[0], f[1]});
        }
        ok("his examples are loaded", rows.size() >= 2);

        for (int i = 0; i < rows.size(); i++) {
            String heard = rows.get(i)[0], meant = rows.get(i)[1];
            String got = e.correct(heard);
            System.out.println("  " + heard + "  ->  " + got + "   (meant: " + meant + ")");
            ok("his example comes out as he meant it: " + heard, got.equals(meant));
        }

        // the words behind the case, so the next reader knows why it works rather than that it does
        System.out.println("  count(الخر)=" + e.count("\u0627\u0644\u062e\u0631")
                + "  count(الخير)=" + e.count("\u0627\u0644\u062e\u064a\u0631"));

        System.out.println("HisExamplesTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
