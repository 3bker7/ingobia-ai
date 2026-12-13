// not a suite test: it measures the shipped model against the corpus, and prints numbers instead of a verdict
import ai.ingobia.voice.IngobiaModel;

import java.io.BufferedReader;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Does the shipped model read the tail of a sentence instead of the sentence?
 *
 * The corpus agent found the long family's tail vocabulary predicts the intent by construction, so a model
 * trained on it can score well without understanding anything. That finding was on a retrained model. This asks
 * the question of the weights that are in his phone right now: take a real held command, remove its last two
 * words, and see whether the answer changes.
 *
 * A model that reads the sentence keeps its answer. A model that reads the tail loses it. The numbers to look at
 * are how often the answer changes, and whether the answer gets better or worse when the tail goes.
 */
public final class TailLeak {

    public static void main(String[] args) throws Exception {
        String modelPath = args.length > 0 ? args[0] : "assets/model.bin";
        String corpus = args.length > 1 ? args[1] : "data/corpus/heldout.tsv";
        IngobiaModel model = IngobiaModel.load(modelPath);
        List<String> labels = Arrays.asList(IngobiaModel.LABELS);
        List<String[]> rows = new ArrayList<String[]>();
        BufferedReader in = new BufferedReader(new FileReader(corpus));
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("#") || line.trim().isEmpty()) {
                    continue;
                }
                String[] p = line.split("\t");
                if (p.length < 3) {
                    continue;
                }
                if (p[0].startsWith("mangled")) {
                    continue;
                }
                if (!labels.contains(p[1]) || "OTHER".equals(p[1]) || "ASK".equals(p[1])
                        || "CANNOT".equals(p[1])) {
                    continue;
                }
                rows.add(p);
            }
        } finally {
            in.close();
        }
        if (rows.isEmpty()) {
            System.out.println("FAIL: no rows read from " + corpus);
            System.exit(1);
        }
        int fullRight = 0;
        int cutRight = 0;
        int changed = 0;
        int better = 0;
        int worse = 0;
        Map<String, int[]> perIntent = new TreeMap<String, int[]>();
        Map<String, int[]> perKind = new TreeMap<String, int[]>();
        List<String> flipped = new ArrayList<String>();
        for (String[] row : rows) {
            String kind = row[0];
            String gold = row[1];
            String sentence = row[2];
            String cut = dropTail(sentence, 2);
            String got = model.classify(sentence).intent;
            String gotCut = model.classify(cut).intent;
            if (gold.equals(got)) {
                fullRight++;
            }
            if (gold.equals(gotCut)) {
                cutRight++;
            }
            if (!got.equals(gotCut)) {
                changed++;
                if (gold.equals(gotCut)) {
                    better++;
                } else if (gold.equals(got)) {
                    worse++;
                }
                if (flipped.size() < 12) {
                    flipped.add("  [" + kind + " " + gold + "] \"" + sentence + "\" -> " + got
                            + "   |   \"" + cut + "\" -> " + gotCut);
                }
            }
            int[] a = perIntent.get(gold);
            if (a == null) {
                a = new int[3];
                perIntent.put(gold, a);
            }
            a[1]++;
            if (gold.equals(got)) {
                a[0]++;
            }
            if (gold.equals(gotCut)) {
                a[2]++;
            }
            int[] b = perKind.get(kind);
            if (b == null) {
                b = new int[3];
                perKind.put(kind, b);
            }
            b[1]++;
            if (gold.equals(got)) {
                b[0]++;
            }
            if (gold.equals(gotCut)) {
                b[2]++;
            }
        }
        System.out.println("TailLeak: shipped model " + modelPath + " on " + rows.size()
                + " held clear commands");
        System.out.println("  as written:        " + fullRight + " of " + rows.size() + " = "
                + pct(fullRight, rows.size()));
        System.out.println("  last two words cut: " + cutRight + " of " + rows.size() + " = "
                + pct(cutRight, rows.size()));
        System.out.println("  the answer changed on " + changed + " rows (" + pct(changed, rows.size())
                + "): better without the tail " + better + ", worse without it " + worse);
        System.out.println("  per intent (as written / tail cut):");
        for (Map.Entry<String, int[]> e : perIntent.entrySet()) {
            int[] a = e.getValue();
            System.out.println("    " + pad(e.getKey(), 10) + a[0] + "/" + a[1] + " = " + pct(a[0], a[1])
                    + "   cut " + a[2] + "/" + a[1] + " = " + pct(a[2], a[1]));
        }
        System.out.println("  per kind (as written / tail cut):");
        for (Map.Entry<String, int[]> e : perKind.entrySet()) {
            int[] a = e.getValue();
            System.out.println("    " + pad(e.getKey(), 10) + a[0] + "/" + a[1] + " = " + pct(a[0], a[1])
                    + "   cut " + a[2] + "/" + a[1] + " = " + pct(a[2], a[1]));
        }
        System.out.println("  first answers that changed:");
        for (String f : flipped) {
            System.out.println(f);
        }
    }

    private static String dropTail(String sentence, int words) {
        String[] parts = sentence.trim().split("\\s+");
        if (parts.length <= words) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < parts.length - words; i++) {
            if (i > 0) {
                out.append(' ');
            }
            out.append(parts[i]);
        }
        return out.toString();
    }

    private static String pct(int a, int b) {
        return b == 0 ? "-" : Math.round(1000.0 * a / b) / 10.0 + "%";
    }

    private static String pad(String s, int n) {
        StringBuilder b = new StringBuilder(s);
        while (b.length() < n) {
            b.append(' ');
        }
        return b.toString();
    }
}
