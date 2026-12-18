import ai.ingobia.voice.Better;
import ai.ingobia.voice.CommandWords;
import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.Normalize;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;

/**
 * What the corrector does to the sentence before anything reads it.
 *
 * <p>Owner's rule, 18 December: «أي حاجة بتحصل قبل الفهم — تصحيح، تطبيع، تقطيع — لازم تتقاس لوحدها كمان، مش بس من خلال
 * النتيجة النهائية». The full path runs the same corrector, so a verb it rewrites disappears inside the number: 134 of 1171
 * rows had their first word changed and no measurement showed it.
 *
 * <p>This scans the held-out corpus and fails when a correction the app would keep replaces a word the app answers to. It is
 * the permanent check for that class, not a one-off probe.
 */
public class CorrectorVerbTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    public static void main(String[] a) throws Exception {
        Corrector cor = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
        int rows = 0, danger = 0;
        String[] corpora = {"data/corpus/heldout.tsv", "data/corpus/heldout_seed2.tsv"};
        for (int c = 0; c < corpora.length; c++) {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(corpora[c]), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] p = line.split("\t");
                if (p.length < 3) continue;
                String said = p[2].trim();
                rows++;
                String fixed = cor.correct(said);
                if (fixed == null || fixed.equals(said)) continue;
                if (!Better.better(cor, said, fixed)) continue;      // the app throws it away
                String[] b = Normalize.of(said).trim().split("\\s+");
                String[] f = Normalize.of(fixed).trim().split("\\s+");
                if (b.length == 0 || f.length == 0) continue;
                if (CommandWords.is(b[0]) && !b[0].equals(f[0])) {
                    danger++;
                    if (danger <= 10) System.out.println("BAD  a known verb was rewritten: «" + said + "» -> «" + fixed + "»");
                }
            }
            r.close();
        }
        t(rows > 1000, "the corpus was read (" + rows + " rows)");
        t(danger == 0, "no correction the app keeps replaces a verb it answers to (" + danger + " of " + rows + ")");
        System.out.println("CorrectorVerbTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
