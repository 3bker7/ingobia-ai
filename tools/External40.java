package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * Muse's forty lines, run through the shipped path and graded against the author's own expectation.
 *
 * <p>Owner order, 17 December: the measure must not take its expected answer from the label it is scoring. These
 * forty rows were written from outside, before any code changed, with the action each one should produce. This
 * runs the heard sentence through the same path the phone runs and counts:
 * <ul>
 *   <li><b>acted</b> - the app did the thing the row asks for;</li>
 *   <li><b>asked</b> - the app asked instead of acting (right for the rows the author marked as a question);</li>
 *   <li><b>wrong</b> - the app acted on something else.</li>
 * </ul>
 * The author's prediction is reported beside the result, so a row predicted to fail and passing is visible.
 */
public class External40 {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String path = a.length > 0 ? a[0] : "data/external/held40.tsv";
        List<String> lines = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        String[] out = new String[1];
        int acted = 0, askedRight = 0, askedInstead = 0, wrong = 0, n = 0;
        int shouldAct = 0, shouldAsk = 0, predictedRight = 0;
        StringBuilder misses = new StringBuilder();
        for (String line : lines) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 7) continue;
            String id = f[0], section = f[1], heard = f[2], mark = f[6];
            String got = ShippedPath.act(heard, true, true, out);
            boolean isAsk = "ASK".equals(got) || "NOTHING".equals(got) || "CANNOT".equals(got) || "STATE".equals(got)
                    || got.length() == 0;
            boolean isRight = section.equals(got);
            n++;
            if ("ask".equals(mark)) {
                shouldAsk++;
                if (isAsk) { askedRight++; predictedRight++; }
                else { wrong++; misses.append("  ").append(id).append(" should ask, did ").append(got).append('\n'); }
                continue;
            }
            shouldAct++;
            if (isRight) { acted++; if ("act".equals(mark)) predictedRight++; }
            else if (isAsk) { askedInstead++; misses.append("  ").append(id).append(" asked instead of ").append(section)
                    .append(": «").append(heard).append("»\n"); }
            else { wrong++; misses.append("  ").append(id).append(" did ").append(got).append(" wanted ")
                    .append(section).append(": «").append(heard).append("»\n"); }
        }
        System.out.println("forty outside lines: " + n + " rows");
        System.out.println("  should act: " + shouldAct + "   should ask: " + shouldAsk);
        System.out.println("  acted right " + acted + " of " + shouldAct);
        System.out.println("  asked right " + askedRight + " of " + shouldAsk);
        System.out.println("  asked instead of acting " + askedInstead + ", wrong " + wrong);
        System.out.println("  the author's prediction held on " + predictedRight + " of " + n);
        if (misses.length() > 0) System.out.println("misses:\n" + misses);
        System.out.println("EXTERNAL40: acted " + acted + " of " + shouldAct + ", asked right " + askedRight
                + " of " + shouldAsk + ", asked instead " + askedInstead + ", wrong " + wrong);
    }
}
