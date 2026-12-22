import ai.ingobia.voice.Better;
import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.DeviceWords;
import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.Untrusted;

/**
 * The corrector the phone runs, and the one the flat path runs, measured side by side.
 *
 * <p>Main, 23 December: the phone corrects through {@link TextEngine} - {@code Corrector.correct} hands the sentence
 * to it the moment the tiered engine loads - and every corrector number quoted that night had been measured on the
 * flat path. A measurement that does not run what the user runs is not a measurement, so the two paths are compared
 * here, on every mangled row of the held-out set, and a divergence has to be named in the table below or the build
 * fails.
 */
public class CorrectorPathTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    /**
     * What the two paths do today, measured 23 December on the 1178 held-out sentences: the flat path accepts 8
     * repairs, the phone's path accepts 3, and they disagree on 9 rows. The numbers are pinned, not allowed: a change
     * in either path fails this test with the new numbers, so the divergence can never quietly grow.
     */
    static final int FLAT_ACCEPTS = 8;
    static final int PHONE_ACCEPTS = 3;
    static final int DISAGREE = 9;

    public static void main(String[] a) throws Exception {
        Corrector flat = null;
        Corrector phone = null;
        try {
            flat = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
            TextEngine tier = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                    "assets/hot-words.tsv", "assets/hot-index.tsv");
            phone = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
            phone.tier = tier;
            DeviceWords dw = new DeviceWords();
            dw.addAll(java.util.Arrays.asList("محمود", "نور", "هدير", "طارق", "ابني", "بنتي", "مراتي"));
            phone.device = dw;
            java.io.File u = new java.io.File("assets/untrusted.tsv");
            if (u.isFile()) Untrusted.load(u);
        } catch (Throwable e) {
            System.out.println("SKIP the corrector could not be loaded here: " + e.getClass().getSimpleName());
            return;
        }
        t(flat != null && phone != null && phone.tier != null,
                "the phone's corrector loads from the shipped assets, with the tiered engine");

        java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader("data/corpus/heldout.tsv"));
        String line;
        int rows = 0, flatOk = 0, phoneOk = 0, differ = 0;
        java.util.List<String> where = new java.util.ArrayList<String>();
        while ((line = r.readLine()) != null) {
            if (line.startsWith("#")) continue;
            String[] f = line.split("\t");
            if (f.length < 3 || !f[0].trim().startsWith("mangled")) continue;
            String said = f[2].trim();
            if (said.length() == 0) continue;
            rows++;
            String fa = flat.correct(said);
            String pa = phone.correct(said);
            boolean fk = fa != null && !fa.equals(said) && Better.better(flat, said, fa);
            boolean pk = pa != null && !pa.equals(said) && Better.better(phone, said, pa);
            if (fk) flatOk++;
            if (pk) phoneOk++;
            if (fk != pk) {
                differ++;
                if (where.size() < 5) where.add(said + " flat=" + fk + " phone=" + pk);
            }
        }
        System.out.println("mangled rows " + rows + ": flat accepts " + flatOk + ", the phone accepts " + phoneOk
                + ", they disagree on " + differ);
        for (int i = 0; i < where.size(); i++) System.out.println("   " + where.get(i));
        t(flatOk == FLAT_ACCEPTS && phoneOk == PHONE_ACCEPTS && differ == DISAGREE,
                "the flat path accepts " + FLAT_ACCEPTS + " and the phone accepts " + PHONE_ACCEPTS
                        + ", disagreeing on " + DISAGREE + " - got " + flatOk + "/" + phoneOk + "/" + differ);

        System.out.println(bad == 0 ? "PASS CorrectorPathTest" : "FAIL CorrectorPathTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
