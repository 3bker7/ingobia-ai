package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * What a request costs him, in turns - not what a sentence scores.
 *
 * <p>Every other number here counts sentences. A sentence is not a session: when the app answers with a question, the
 * person has to say something more, and if he does not the request simply did not happen. This walks each row as a
 * session of up to three turns and reports where it ended:
 *
 * <p>turn 1 - the app acted on what he said.<br>
 * turn 2 - it asked, and he said the same thing again: the app acts, or asks again.<br>
 * turn 3 - and again. After that he is gone.
 *
 * <p>THE MODEL, stated so the number is not read as more than it is: the second and third turns repeat the same
 * sentence, because this corpus has no record of what a person would say next. So a row that asks is a row that ends
 * in silence unless the person knows what to add - which is exactly the thing nobody measures. A real session measure
 * needs the counter in the app and a person in front of it; this is the floor.
 */
public class SessionMeasure {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String path = a.length > 0 ? a[0] : "data/corpus/heldout_seed2.tsv";
        List<String> lines = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        int[] atTurn = new int[4];      // 1, 2, 3 turns, and abandoned
        int n = 0, wrong = 0, cannotCount = 0, askedAsDesigned = 0;
        String[] out = new String[1];
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String intent = f[1].trim(), said = f[2].trim();
            if ("COMPOUND".equals(intent)) continue;
            n++;
            boolean acted = false;
            boolean cannot = false;
            for (int turn = 1; turn <= 3; turn++) {
                String got = ShippedPath.act(said, true, true, out);
                if (got == null) got = "";
                // «مش قادر» is an answer, not silence: the app said what it cannot do, and he knows where he stands.
                // Counting it as a request that went nowhere was making the session number look worse than it is
                if ("CANNOT".equals(got)) { cannot = true; break; }
                boolean nothing = "NOTHING".equals(got) || "ASK".equals(got) || got.length() == 0;
                if (!nothing) { atTurn[turn]++; acted = true; break; }
            }
            // a row whose whole request is incomplete is supposed to end in a question: that is the app working, not
            // the person leaving (the corpus marks these rows ASK)
            if (cannot) cannotCount++;
            else if (!acted && "ASK".equals(intent)) askedAsDesigned++;
            else if (!acted) atTurn[0]++;   // still asking after three: he gave up
        }
        System.out.println("SESSIONS, " + n + " rows from " + path + " (written sentences, no voice):");
        System.out.println("  acted on the first thing he said : " + pct(atTurn[1], n) + " (" + atTurn[1] + " of " + n + ")");
        System.out.println("  acted after he repeated it once  : " + pct(atTurn[2], n) + " (" + atTurn[2] + " of " + n + ")");
        System.out.println("  acted after repeating it twice  : " + pct(atTurn[3], n) + " (" + atTurn[3] + " of " + n + ")");
        System.out.println("  told him it cannot, in words   : " + pct(cannotCount, n) + " (" + cannotCount + " of " + n + ")");
        System.out.println("  asked, and the row is a question: " + pct(askedAsDesigned, n) + " (" + askedAsDesigned + " of " + n + ")");
        System.out.println("  still asking after three (gone) : " + pct(atTurn[0], n) + " (" + atTurn[0] + " of " + n + ")");
    }

    static String pct(int part, int whole) {
        if (whole == 0) return "0%";
        return String.format("%.1f%%", 100.0 * part / whole);
    }
}
