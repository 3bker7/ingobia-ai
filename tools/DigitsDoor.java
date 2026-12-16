package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * What happens if the door turns number words into digits, the way VerbFix turns a misheard verb back.
 * The same corpus is read twice: as written, and with Numbers.digits applied before anything else.
 * Nothing is changed in the app by running this.
 */
public class DigitsDoor {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        List<String> lines = Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8);
        int n = 0, same = 0, better = 0, worse = 0;
        int actedBefore = 0, actedAfter = 0;
        String[] out = new String[1];
        for (String line : lines) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String want = f[1].trim(), said = f[2].trim();
            String before = ShippedPath.act(said, true, true, out);
            String after = ShippedPath.act(Numbers.digits(said), true, true, out);
            n++;
            if (!"NOTHING".equals(before) && !"ASK".equals(before) && before.length() > 0) actedBefore++;
            if (!"NOTHING".equals(after) && !"ASK".equals(after) && after.length() > 0) actedAfter++;
            if (before.equals(after)) { same++; continue; }
            boolean okB = before.equals(want), okA = after.equals(want);
            if (!okB && okA) { better++; System.out.println("  BETTER " + said + " : " + before + " -> " + after + " (wanted " + want + ")"); }
            else if (okB && !okA) { worse++; System.out.println("  WORSE  " + said + " : " + before + " -> " + after + " (wanted " + want + ")"); }
            else System.out.println("  SIDE   " + said + " : " + before + " -> " + after + " (wanted " + want + ")");
        }
        System.out.println("rows " + n + " | same " + same + " | better " + better + " | worse " + worse
                + " | acts before " + actedBefore + " after " + actedAfter);
    }
}
