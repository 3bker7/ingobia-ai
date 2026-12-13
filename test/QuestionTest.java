import ai.ingobia.voice.Normalize;
import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.Untrusted;

import java.io.File;

/**
 * A question stays a question.
 *
 * <p>Measured 13 December 2026: «ممكن تقولها اني جاي؟» came back as «ممكن تقولها اني جاي», and «افتح وتساب؟»
 * came back as «افتح واتساب» with no mark at all. Two causes, and both are covered here: the trainer's
 * normalisation drops the mark (it must, the model's hashes were built on that form), and a mark left glued to the
 * last word made that word unknown, so it was "repaired" from «جاي؟» to «جاي».
 *
 * <p>The fix is at the engine's boundary: the mark is lifted before matching and put back on the way out. What he
 * said keeps its shape, and what the matching layer sees is unchanged.
 */
public class QuestionTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        Untrusted.load(new File("assets/untrusted.tsv"));

        // a question keeps its Arabic mark, unchanged sentence
        String q1 = e.correct("مين جاي؟");
        t(q1.equals("مين جاي؟"), "an Arabic question mark survives an untouched sentence: «" + q1 + "»");
        String q2 = e.correct("فين محمود؟");
        t(q2.equals("فين محمود؟"), "and a second one: «" + q2 + "»");

        // a question keeps its mark when the sentence is repaired as well
        String q3 = e.correct("افتح وتساب؟");
        t(q3.equals("افتح واتساب؟"), "the mark survives a repair in the same sentence: «" + q3 + "»");
        t(q3.endsWith("؟"), "and the repaired sentence is still a question");

        // the sentence that started this
        String q4 = e.correct("ممكن تقولها اني جاي؟");
        t(q4.equals("ممكن تقولها اني جاي؟"), "the sentence from the shipped set keeps its mark: «" + q4 + "»");

        // the Latin mark, which the normalisation drops as punctuation
        String q5 = e.correct("مين جاي?");
        t(q5.equals("مين جاي?"), "a Latin question mark survives too: «" + q5 + "»");
        String q6 = e.correct("افتح وتساب?");
        t(q6.equals("افتح واتساب?"), "and survives a repair: «" + q6 + "»");

        // a statement stays a statement: nothing is added
        String s1 = e.correct("كلم محمود");
        t(s1.equals("كلم محمود"), "no mark is added to a statement: «" + s1 + "»");
        String s2 = e.correct("افتح وتساب");
        t(s2.equals("افتح واتساب"), "and none to a repaired statement: «" + s2 + "»");

        // the other marks he could say
        t(e.correct("افتح وتساب!").equals("افتح واتساب!"), "an exclamation mark survives: «"
                + e.correct("افتح وتساب!") + "»");
        t(e.correct("مين جاي.").equals("مين جاي."), "a full stop survives: «" + e.correct("مين جاي.") + "»");

        // the matching layer is untouched: Normalize.of still strips punctuation, by its own design
        t(Normalize.of("مين جاي؟").equals("مين جاي"),
                "the matching form still has no punctuation, so nothing else in the pipeline moves");
        t(Normalize.of("مين جاي؟").indexOf('؟') < 0, "and no question mark reaches the matcher");

        // a question made only of a mark keeps it and does not crash
        t(e.correct("؟").equals("؟"), "a sentence that is only a mark comes back as it went in");

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
