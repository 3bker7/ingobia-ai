import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.Untrusted;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A clitic is bound: it is not a word he said on its own, so nothing may cut it off.
 *
 * <p>«بعتلها» is «بعت» + «لها». The splitter cut it into «بعت» and «لها» because «لها» is a common word in its
 * own right, and no count can tell a clitic from a word: that is why this is a rule about what a clitic is, not a
 * higher floor. The same reading is what refuses «قريبه» as «قري به».
 *
 * <p>The second half of the test is the honest part. Three of the four cases we have are not splitter defects at
 * all: their stems are not in the corpus, so there is nothing to recognise. «محتوانا» needs «محتوى», «كذاكره»
 * needs «ذاكره», «افتكره» needs «افتكر», and all three are at count zero. The test proves it by adding the three
 * stems to a copy of the word list and showing that two of the three then come through untouched.
 */
public class PronounTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        Untrusted.load(new File("assets/untrusted.tsv"));
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");

        // the rule: a pronoun behind its preposition is not a word he said separately
        t(e.correct("بعتلها").equals("بعتلها"), "بعتلها is not بعت لها");
        t(e.correct("بعتلها رسالة").equals("بعتلها رسالة"), "and it survives in a sentence");
        t(e.correct("قولها لي").equals("قولها لي"), "قولها comes through");
        t(e.correct("شوفتها").equals("شوفتها"), "شوفتها is not شوفت ها");

        // a word he said that carries a pronoun is not a split either
        t(e.correct("قريبه").equals("قريبه"), "قريبه is not قري به");
        t(e.correct("تقولها ازاي").equals("تقولها ازاي"), "تقولها is not تقول ها");

        // and the splits that are right still happen: the recogniser glues two words, and that is the repair
        t(e.correct("افتحالواتساب").equals("افتح الواتساب"), "افتحالواتساب still splits");
        t(e.correct("اليومالصبح").equals("اليوم الصبح"), "اليومالصبح still splits");

        // «شغلالقران» is unchanged, and not because of this rule: «القران» is in the corpus ten times, under the
        // split floor. Recorded here so nobody reads its silence as a pass.
        t(e.correct("شغلالقران").equals("شغلالقران"), "شغلالقران is unchanged (floor, not this rule)");

        // the three that are coverage, printed with their counts so the claim is checkable
        String[] gaps = {"محتوانا", "كذاكره", "افتكره"};
        String[] stems = {"محتوا", "ذاكره", "افتكر"};
        for (int i = 0; i < gaps.length; i++) {
            System.out.println("GAP  «" + gaps[i] + "» -> «" + e.correct(gaps[i]) + "»  stem «" + stems[i]
                    + "» is in the corpus " + e.count(stems[i]) + " times");
        }

        // and the proof: with the three stems supplied, all three are recognised by the affix reading as it
        // already stands. Nothing in the engine changes; the words were simply never in the corpus.
        List<String> lines = new ArrayList<String>();
        for (String l : Files.readAllLines(new File("assets/words-sorted.tsv").toPath(), StandardCharsets.UTF_8))
            if (l.trim().length() > 0) lines.add(l);
        for (int i = 0; i < stems.length; i++) lines.add(stems[i] + "\t60");
        Collections.sort(lines);
        StringBuilder b = new StringBuilder();
        for (String l : lines) b.append(l).append('\n');
        File plus = new File(System.getProperty("java.io.tmpdir"), "words-with-stems.tsv");
        Files.write(plus.toPath(), b.toString().getBytes(StandardCharsets.UTF_8));
        TextEngine e2 = TextEngine.load(plus.getAbsolutePath(), "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        t(e2.correct("كذاكره").equals("كذاكره"), "with «ذاكره» in the corpus, كذاكره comes through");
        t(e2.correct("افتكره").equals("افتكره"), "with «افتكر» in the corpus, افتكره comes through");
        t(e2.correct("محتوانا").equals("محتوانا"), "with «محتوا» in the corpus, محتوانا comes through");
        plus.delete();

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
