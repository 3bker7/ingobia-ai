import ai.ingobia.voice.Better;
import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.KnownApps;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The corrector may not change or drop a word that carries meaning, on every sentence of the held-out set.
 *
 * <p>Started from one row: the corrector turned «الأربع» into «الا ربع» and the day vanished from «صحيني يوم الأربع
 * الصبح». Swept over the 1178 held-out sentences on 20 December and the class was wide: 467 sentences were corrected
 * and 590 words of these classes came out different — «٤ دقيقة» became «٤٠ دقيقة», «واتساب بزنس» became «واتساب بنفس»,
 * «فيسبوك لايت» became «فيسبوك تلات», «جهات الاتصال» became «جابت الاتصال», «احجز تذكرة قطار» became «احجز تذكره فطار».
 *
 * <p>The classes come from the app's own tables: a day of the week and a part of the day (When), an app's name or a
 * word of it (KnownApps), a command verb (IntentRoute), a person he names by role (Roles), and a number (Numbers).
 */
public class CorrectorMeaningTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        KnownApps.load("assets/apps.tsv");
        Corrector cor = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
        java.util.List<String> lines = Files.readAllLines(Paths.get("data/corpus/heldout.tsv"), StandardCharsets.UTF_8);

        int rows = 0, corrected = 0, lost = 0;
        for (String line : lines) {
            if (line.trim().length() == 0 || line.startsWith("#") || line.startsWith("NOTE")) continue;
            String[] c = line.split("\t");
            if (c.length < 3) continue;
            String said = c[2].trim();
            if (said.length() == 0) continue;
            rows++;
            String fixed = cor.correct(said);
            if (fixed == null || fixed.length() == 0) continue;
            if (!Better.better(cor, said, fixed)) continue;      // the app keeps the correction only when this passes
            corrected++;
            if (!Better.keepsMeaning(said, fixed)) {
                lost++;
                if (lost <= 10) System.out.println("BAD  meaning changed: «" + said + "» -> «" + fixed + "»");
            }
        }
        t(rows >= 1100, "the whole held-out set is read (" + rows + " rows)");
        t(lost == 0, "no accepted correction changes a guarded word (" + lost + " of " + corrected + " corrections did)");
        t(corrected > 0, "the corrector still corrects sentences (" + corrected + " were corrected)");

        // the row that started it: the day survives
        String said0 = "صحيني يوم الأربع الصبح";
        String fixed0 = cor.correct(said0);
        boolean kept0 = fixed0 == null || fixed0.length() == 0 || !Better.better(cor, said0, fixed0);
        t(kept0 || Better.keepsMeaning(said0, fixed0),
                "«صحيني يوم الأربع الصبح» keeps its day (the correction «" + fixed0 + "» is "
                        + (kept0 ? "refused" : "accepted") + ")");

        System.out.println("CorrectorMeaningTest: " + rows + " rows, " + corrected + " corrected, " + lost + " meaning changes");
        System.out.println(bad == 0 ? "CorrectorMeaningTest: PASS" : "CorrectorMeaningTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
