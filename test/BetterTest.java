import ai.ingobia.voice.Better;
import ai.ingobia.voice.Corrector;

/**
 * What counts as a better sentence, and why the old count threw the repair away.
 *
 * <p>Measured on the second held-out set, 15 December: the corrector repaired 131 of 148 one-letter sentences when
 * the flat path ran, and the app asked every one of them, because the correction was kept only when it raised the
 * count of corpus words. A repaired app name («المنبه») or day («السبت») is not a corpus word, so the repair was
 * discarded and the damaged sentence went on to the model.
 */
public class BetterTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        Corrector cor = null;
        try { cor = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv"); }
        catch (Throwable ignored) { }
        t(Better.knows(cor, "المنبه"), "an app's name is a word the app knows");
        t(Better.knows(cor, "السبت"), "a day is a word the app knows");
        t(Better.knows(cor, "الصبح"), "a time of day is a word the app knows");
        t(Better.knows(cor, "شغل"), "a verb it answers to is a word it knows");
        t(!Better.knows(cor, "اللمنبه"), "a doubled letter is not a word");
        t(Better.known(cor, "المنبه بعد يومين") > Better.known(cor, "اللمنبه بعد يومين"),
                "the repaired sentence knows more than the damaged one");
        t(!Better.better(cor, "شغل الواتساب", "شغل الواتساب"), "the same sentence is not better");
        System.out.println(bad == 0 ? "BETTER: PASS" : "BETTER: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
