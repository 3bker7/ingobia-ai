import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Shape;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Split;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The plan question, with his answer: «أيوه» and «لأ».
 *
 * <p>main, 24 December: any state where he answers must be modelled by the harness, or the number is not a number -
 * the same shape as the CAMERA label and «طارق قوله», where the tool was not doing what the app does. A compound
 * sentence in the app is not a dead end: the app says the plan in his words and in order, and «أيوه» runs both halves
 * while «لأ» runs nothing. Counting only the question made 33 rows look like nothing happened.
 *
 * <p>The two numbers are always printed together. The yes number alone flatters the shape without the app improving.
 */
public class YesNoPass {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        String path = a.length > 0 ? a[0] : "data/corpus/heldout.tsv";
        int asked = 0, bothRan = 0, oneHalfFailed = 0, askedAgain = 0;
        List<String> partial = new ArrayList<String>();
        for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String said = f[2].trim();
            List<String> halves = Split.parts(said);
            // the app asks the plan question when the sentence is not a single request and the splitter found exactly
            // two known halves; anything else is the generic «مقدرتش أفصلها» and has no yes to give
            if (Shape.single(said) || halves.size() != 2) continue;
            asked++;
            String[] out = new String[1];
            String first = ShippedPath.act(halves.get(0), true, true, out);
            String second = ShippedPath.act(halves.get(1), true, true, new String[1]);
            boolean firstRuns = !"NOTHING".equals(first) && !"ASK".equals(first) && first.length() > 0;
            boolean secondRuns = !"NOTHING".equals(second) && !"ASK".equals(second) && second.length() > 0;
            if (firstRuns && secondRuns) bothRan++;
            else if (firstRuns || secondRuns) { oneHalfFailed++; partial.add("«" + said + "» -> «" + halves.get(0) + "»=" + first + " | «" + halves.get(1) + "»=" + second); }
            else askedAgain++;
        }
        System.out.println("the plan question, with and without his answer:");
        System.out.println("  without «أيوه»: " + asked + " sentences ask and nothing runs");
        System.out.println("  with «أيوه»:    " + bothRan + " run both halves in order, " + oneHalfFailed
                + " run one half only, " + askedAgain + " ask again");
        System.out.println("  with «لأ»:      " + asked + " run nothing (the plan is cancelled, not kept)");
        if (!partial.isEmpty()) {
            System.out.println("ONE HALF ONLY (" + partial.size() + "):");
            for (int i = 0; i < partial.size(); i++) System.out.println("  " + partial.get(i));
        }
    }
}
