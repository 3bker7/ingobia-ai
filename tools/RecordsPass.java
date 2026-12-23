import ai.ingobia.voice.ShippedPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The records path on the shipped mirror, in three columns (main, 23 December).
 *
 * <p>The full-path number was 1050 right / 25 asked / 0 wrong while «فاضل عليّ كام؟» was a question here and an
 * answer on the phone, and a correction was not walked at all - a number covering half the app. This measures the
 * shapes main named: a correction, a bill paid, what he owes, and the list.
 */
public class RecordsPass {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ai.ingobia.voice.KnownApps.load("assets/apps.tsv");
        String path = a.length > 0 ? a[0] : "data/corpus/records-pass.tsv";
        int right = 0, asked = 0, wrong = 0;
        List<String> wrongOnes = new ArrayList<String>();
        for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String want = f[1].trim(), said = f[2].trim();
            String[] out = new String[1];
            String got = ShippedPath.act(said, true, true, out);
            if (got.equals(want)) right++;
            else if (got.equals("ASK") || got.equals("CANNOT")) asked++;
            else { wrong++; wrongOnes.add("  «" + said + "» -> " + got + " (wanted " + want + ")"); }
        }
        int n = right + asked + wrong;
        System.out.println("records path: " + n + " rows");
        System.out.println("  right " + right + " / asked " + asked + " / wrong " + wrong);
        if (!wrongOnes.isEmpty()) {
            System.out.println("wrong:");
            for (String w : wrongOnes) System.out.println(w);
        }
        if (wrong > 0) System.exit(1);
    }
}
