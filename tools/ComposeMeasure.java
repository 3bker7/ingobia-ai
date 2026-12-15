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
        String file = a.length > 0 ? a[0] : "data/corpus/compose.tsv";
        boolean split = file.indexOf("compose_held") >= 0 || file.indexOf("compose_train") >= 0;
        List<String> lines = Files.readAllLines(Paths.get(file), StandardCharsets.UTF_8);
        String[] out = new String[1];
        int right = 0, asked = 0, wrong = 0, n = 0;
        for (String line : lines) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 2) continue;
            // the split files carry id | label | sentence | condition | part1 | part2 | order | dependency
            if (split) {
                if (f.length < 6) continue;
                f = new String[]{f[2], f[1], f[4], f[5]};
            }
            n++;
            String did = ShippedPath.act(f[0], true, true, out);
            // three outcomes, and they are not equal. A refusal is safe. Doing half the request and looking
            // successful is the worst one: he asked for two things and one of them silently did not happen.
            // the label decides what a correct answer is. A pseudo row («اكتب ملاحظة اشتري لبن وعيش») is ONE
            // request that looks like two, so acting on it is right, not half. The rest are two requests, and
            // doing one of them and stopping is the failure this set exists to catch.
            // What counts as right depends on the shape. A pseudo row («اكتب ملاحظة اشتري لبن وعيش») is ONE
            // request that looks like two, so acting on it is right. A choice or a condition is a question, so
            // asking is right and acting on one guess is wrong. A two-request row is right when the app asks and
            // BOTH parts are things it can do - the order and the yes belong to the app, and whether the two run
            // one after the other is measured on the phone, not here. Acting on one part and stopping is the
            // failure this set exists to catch, and it stays in the last column whatever the shape.
            String what;
            // what counts as "did not act": a refusal, a question, and also INSIDE and CANNOT - the app says the
            // path in his words and asks before moving, and it answers a request the phone cannot carry out. Both
            // are answers, not actions, and counting them as half-done was the measure being wrong, not the app
            boolean refused = "NOTHING".equals(did) || "ASK".equals(did) || "SPLIT".equals(did)
                    || "INSIDE".equals(did) || "CANNOT".equals(did) || did.length() == 0;
            String shape = Shape.of(f[0]);
            // a row that is one request in his own words: doing it is right, asking is a miss but not a wrong action
            if ("single".equals(f[1])) {
                if (!refused) { what = "right (" + did + ")"; right++; } else { what = "asked"; asked++; }
            } else if ("pseudo".equals(f[1])) {
                if (!refused) { what = "right (" + did + ")"; right++; } else { what = "asked"; asked++; }
            } else if ("choice".equals(shape) || "conditional".equals(shape)) {
                if (refused) { what = "right (asks which)"; right++; } else { what = "acted (" + did + ")"; wrong++; }
            } else if (Shape.TWO.equals(shape)) {
                String pa = ShippedPath.act(f[2], true, true, out);
                String pb = ShippedPath.act(f[3], true, true, out);
                boolean aOk = !("NOTHING".equals(pa) || "ASK".equals(pa) || pa.length() == 0);
                boolean bOk = !("NOTHING".equals(pb) || "ASK".equals(pb) || pb.length() == 0);
                if (refused && aOk && bOk) { what = "right (asks, both parts doable)"; right++; }
                else if (refused) { what = "asked (a part is not doable)"; asked++; }
                else { what = "half (" + did + ")"; wrong++; }
            } else {
                if (refused) { what = "asked"; asked++; } else { what = "acted (" + did + ")"; wrong++; }
            }
            System.out.println(String.format("%-52s %-18s needs %s + %s", f[0], what, f[1], f[2]));
        }
        System.out.println("COMPOSED: " + n + " requests -> " + right + " a full path, " + asked
            + " refused or asked, " + wrong + " half done and looking successful");
    }
}
