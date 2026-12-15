package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * The twenty composed requests, through the path the app runs.
 *
 * <p>Not a suite test: it prints what the app does with each one and asserts nothing. The three outcomes are the
 * ones Ahmed named - a path it produced, a question, and a wrong action - and the question is not a failure here:
 * a composed request the app cannot do is a request it must not half-do.
 */
public class ComposeMeasure {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        List<String> lines = Files.readAllLines(Paths.get("data/corpus/compose.tsv"), StandardCharsets.UTF_8);
        String[] out = new String[1];
        int right = 0, asked = 0, wrong = 0, n = 0;
        for (String line : lines) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 2) continue;
            n++;
            String did = ShippedPath.act(f[0], true, true, out);
            // three outcomes, and they are not equal. A refusal is safe. Doing half the request and looking
            // successful is the worst one: he asked for two things and one of them silently did not happen.
            String what;
            if ("NOTHING".equals(did) || "ASK".equals(did) || "SPLIT".equals(did) || did.length() == 0) {
                what = "refused"; asked++;
            } else {
                what = "half (" + did + ")"; wrong++;
            }
            System.out.println(String.format("%-52s %-18s needs %s + %s", f[0], what, f[1], f[2]));
        }
        System.out.println("COMPOSED: " + n + " requests -> " + right + " a full path, " + asked
            + " refused or asked, " + wrong + " half done and looking successful");
    }
}
