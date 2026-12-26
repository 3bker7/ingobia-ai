package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every question the app says, taken from the sentences the app is measured on.
 *
 * <p>Main, 26 December: «مسح الأسئلة». The count of question strings in the source says nothing about what he hears:
 * the source has fragments, concatenations and parameters, and a question no sentence reaches is not a question.
 * This walks the measured sets and his own sentences, keeps every line that ends in «؟», and collapses the ones that
 * differ only in a value («أفكرك السبت الساعة ٨» against «أفكرك الحد الساعة ٨») so the list is the shapes the app
 * speaks, each with one sentence that reaches it.
 *
 * <p>Writes data/questions-sweep.tsv. Run it and read the file; the grading (names what it understood / asks only
 * the missing / asks again) is a hand pass on that list.
 */
public class QuestionSweep {

    static final String[][] SETS = {
        {"data/corpus/compose.tsv", "0"}, {"data/corpus/compose_held.tsv", "2"},
        {"data/corpus/compose_held2.tsv", "2"}, {"data/corpus/compose_held3.tsv", "2"},
        {"data/corpus/compose_held4.tsv", "2"}, {"data/corpus/compose_train.tsv", "2"},
        {"data/corpus/detail.tsv", "1"}, {"data/corpus/expenses.tsv", "2"},
        {"data/corpus/foreign-blind.tsv", "2"}, {"data/corpus/foreign-eg.tsv", "2"},
        {"data/corpus/heldout.tsv", "2"}, {"data/corpus/heldout2.tsv", "2"},
        {"data/corpus/heldout_seed2.tsv", "2"}, {"data/corpus/misheard.tsv", "1"},
        {"data/corpus/real-eg.tsv", "2"}, {"data/corpus/records-pass.tsv", "2"},
        {"data/corpus/talk.tsv", "1"}, {"data/corpus/time.tsv", "1"},
        {"data/corpus/train.tsv", "2"}, {"data/corpus/understanding.tsv", "2"},
        {"data/his-correct.tsv", "0"}, {"data/his-touched.tsv", "0"},
        {"data/his-examples.tsv", "0"}, {"data/taught.tsv", "1"},
    };

    /** The value in a question replaced by a placeholder, so «السبت» and «الحد» are one shape. */
    static String shape(String q) {
        String t = q;
        t = t.replaceAll("«[^»]*»", "«X»");
        t = t.replaceAll("[٠-٩0-9]+", "N");
        t = t.replaceAll("السبت|الاحد|الأحد|الاتنين|الاثنين|الثلاثاء|الاربع|الأربع|الخميس|الجمعه|الجمعة", "D");
        return t;
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        Map<String, Integer> shapes = new LinkedHashMap<String, Integer>();
        Map<String, String> example = new LinkedHashMap<String, String>();
        int rows = 0, questions = 0;
        for (int f = 0; f < SETS.length; f++) {
            List<String> lines;
            try {
                lines = Files.readAllLines(Paths.get(SETS[f][0]), StandardCharsets.UTF_8);
            } catch (Exception e) { continue; }
            int col = Integer.parseInt(SETS[f][1]);
            for (String line : lines) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] c = line.split("\t");
                if (c.length <= col) continue;
                rows++;
                String[] out = new String[1];
                ShippedPath.act(c[col].trim(), true, true, out);
                String said = out[0] == null ? "" : out[0].trim();
                if (!said.endsWith("؟")) continue;
                questions++;
                String k = shape(said);
                Integer had = shapes.get(k);
                shapes.put(k, had == null ? 1 : had + 1);
                if (!example.containsKey(k)) example.put(k, c[col].trim() + " -> " + said);
            }
        }
        List<String> keys = new ArrayList<String>(shapes.keySet());
        StringBuilder out = new StringBuilder();
        out.append("# Every question shape the app says over the measured sets, with one sentence that reaches it.\n");
        out.append("# rows=").append(rows).append(" questions=").append(questions)
           .append(" shapes=").append(keys.size()).append("\n");
        out.append("# times\tshape\tsentence -> what he hears\n");
        for (String k : keys) out.append(shapes.get(k)).append('\t').append(k).append('\t').append(example.get(k)).append('\n');
        Files.write(Paths.get("data/questions-sweep.tsv"), out.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println("rows=" + rows + " questions=" + questions + " shapes=" + keys.size()
                + " -> data/questions-sweep.tsv");
    }
}
