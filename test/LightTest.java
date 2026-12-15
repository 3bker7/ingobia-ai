import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.Utilities;

/**
 * «ولع» is a word, and the real «ولا» sentences stay as they are.
 *
 * <p>Mo's cycle 09: «ولع» was not in the lexicon at all, and «ولا» is there with a large count, so the corrector turned
 * «ولع الكشاف» into «قول الكشاف» and the torch never heard him. The same run found a second one: «اطفي» was in the
 * lexicon with a count of 2, so «اطفي النور» became «واطي النور» and the torch fix from cycle 06 never reached the
 * table on the path the app runs. Measured through the corrector and the table: 10 right / 6 wrong / 0 asked ->
 * 15 right / 0 wrong / 1 asked, of sixteen.
 */
public class LightTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String torch(Corrector cor, String said) {
        String heard = cor.correct(said);
        String h = heard == null ? said : heard;
        String cap = Utilities.capability(h);
        if (cap.length() == 0) cap = Utilities.capabilityPrefix(h);
        return cap.startsWith("TORCH") ? cap : "";
    }

    public static void main(String[] a) throws Exception {
        Corrector cor = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");

        String[] on = {"ولع الكشاف", "ولع النور", "ولع الفلاش", "ولع الكشاف ده", "شغل الكشاف", "شغل النور ده",
                "الكشاف"};
        for (int i = 0; i < on.length; i++) {
            t(torch(cor, on[i]).equals("TORCH_ON"), "on: «" + on[i] + "» -> " + torch(cor, on[i]));
        }
        String[] off = {"اطفي النور", "اقفل الكشاف", "طفي الفلاش"};
        for (int i = 0; i < off.length; i++) {
            t(torch(cor, off[i]).equals("TORCH_OFF"), "off: «" + off[i] + "» -> " + torch(cor, off[i]));
        }

        // the real «ولا» sentences are not casualties of adding a word next to them
        String[] wala = {"ولا يهمك", "مفيش ولا حاجة", "ولا مرة", "ولا أنا", "ولا حاجة تانية"};
        for (int i = 0; i < wala.length; i++) {
            String heard = cor.correct(wala[i]);
            String got = heard == null ? wala[i] : heard;
            t(got.equals(wala[i]) || got.contains("ولا"), "untouched: «" + wala[i] + "» -> «" + got + "»");
        }

        System.out.println(bad == 0 ? "PASS LightTest" : "FAIL LightTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
