import ai.ingobia.voice.IngobiaModel;

import java.io.BufferedReader;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The bar every model change is scored on: the sentences the app itself teaches.
 *
 * data/taught.tsv is every phrase in IntentModel.java with the intent it is taught as, one per line, 172 unique
 * sentences after removing the repeats inside the app. They came from the app rather than from a generator, so
 * they are the closest thing in the repository to the sentences he actually says, and they are kept out of every
 * training set on purpose: a number measured on the sentences the model was taught is not a measurement.
 *
 * The shipped weights score 164 of 172, 95.3%. That is the floor here, and it is higher than any held file the
 * repository produces. A change that drops below it fails the suite, whatever it does to the other numbers.
 */
public final class TaughtPhrasesTest {

    /** What the shipped weights score on this set. A model change has to hold this, not approach it. */
    static final int FLOOR = 164;
    static final int EXPECTED_SENTENCES = 172;

    public static void main(String[] args) throws Exception {
        String set = args.length > 0 ? args[0] : "data/taught.tsv";
        String model = args.length > 1 ? args[1] : "assets/model.bin";
        IngobiaModel m = IngobiaModel.load(model);
        List<String[]> rows = new ArrayList<String[]>();
        Map<String, String> seen = new LinkedHashMap<String, String>();
        BufferedReader in = new BufferedReader(new FileReader(set));
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\t");
                if (p.length < 2) {
                    continue;
                }
                String intent = p[0].trim();
                String sentence = p[1].trim();
                if (seen.containsKey(sentence)) {
                    System.out.println("  note: the set repeats a sentence: " + sentence);
                    continue;
                }
                seen.put(sentence, intent);
                rows.add(new String[] {intent, sentence});
            }
        } finally {
            in.close();
        }
        int right = 0;
        Map<String, int[]> perIntent = new TreeMap<String, int[]>();
        StringBuilder misses = new StringBuilder();
        for (String[] row : rows) {
            String got = m.classify(row[1]).intent;
            int[] a = perIntent.get(row[0]);
            if (a == null) {
                a = new int[2];
                perIntent.put(row[0], a);
            }
            a[1]++;
            if (got.equals(row[0])) {
                right++;
                a[0]++;
            } else if (misses.length() < 600) {
                misses.append("    ").append(row[0]).append(" -> ").append(got).append(": ").append(row[1])
                      .append('\n');
            }
        }
        System.out.println("TaughtPhrasesTest: " + right + " of " + rows.size() + " = "
                + (rows.isEmpty() ? 0 : Math.round(1000.0 * right / rows.size()) / 10.0) + "% (bar "
                + FLOOR + ")");
        StringBuilder table = new StringBuilder("  ");
        for (Map.Entry<String, int[]> e : perIntent.entrySet()) {
            table.append(e.getKey()).append(' ').append(e.getValue()[0]).append('/').append(e.getValue()[1])
                 .append("  ");
        }
        System.out.println(table.toString());
        if (misses.length() > 0) {
            System.out.print("  what it does not get:\n" + misses);
        }
        int fails = 0;
        if (rows.size() != EXPECTED_SENTENCES) {
            System.out.println("FAIL: the set has " + rows.size() + " unique sentences, expected "
                    + EXPECTED_SENTENCES);
            fails++;
        }
        if (right < FLOOR) {
            System.out.println("FAIL: " + right + " of " + rows.size() + " is below the bar of " + FLOOR);
            fails++;
        }
        if (fails > 0) {
            System.out.println("FAILED " + fails);
            System.exit(1);
        }
        System.out.println("TaughtPhrasesTest: PASS");
    }
}
