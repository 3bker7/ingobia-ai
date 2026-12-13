import ai.ingobia.voice.Inflection;
import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.Untrusted;

import java.io.File;

/**
 * A change that needs grammar is refused rather than made.
 *
 * <p>Measured 13 December 2026 on the shipped sets: «صيدلية قريبة» came out as «صيدليه قريب» in two sentences, and
 * «ممكن تبحثلي» came out as «ممكن ابحثلي». Both changed a word he said into a different word he did not say, and
 * neither is a spelling mistake. We have no grammar, so the rule is that a change which needs it is refused, even
 * when the sentence scores better afterwards.
 *
 * <p>Two things are asserted together, because either alone is a bad trade: the feminine form survives, and an
 * ordinary letter slip in the same sentence is still repaired.
 */
public class InflectionTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        // the two shapes, as rules
        t(Inflection.refuses("قريبه", "قريب"), "a trailing feminine ه dropped is refused: «قريبه» -> «قريب»");
        t(Inflection.refuses("قريب", "قريبه"), "and one added is refused: «قريب» -> «قريبه»");
        t(Inflection.refuses("تبحثلي", "ابحثلي"), "the person of the verb moving is refused: «تبحثلي» -> «ابحثلي»");
        t(Inflection.why("قريبه", "قريب").length() > 0, "the refusal says why: " + Inflection.why("قريبه", "قريب"));
        // and the line it must not cross: a letter substituted at the feminine position is a spelling error
        t(!Inflection.refuses("الكاميره", "الكاميرا"), "a substitution at the last letter is still a spelling: "
                + "«الكاميره» -> «الكاميرا»");
        t(!Inflection.refuses("يوتوب", "يوتيوب"), "and a dropped letter inside a word is still a spelling");
        t(!Inflection.refuses("انستقرام", "انستجرام"), "and a substitution inside a word is still a spelling");
        t(!Inflection.refuses("كلم", "كلم"), "an identical pair is not a change");

        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        Untrusted.load(new File("assets/untrusted.tsv"));

        // the two sentences that were being damaged
        String s1 = e.correct("دورلي على صيدلية قريبة");
        t(s1.equals("دورلي على صيدلية قريبة"), "the feminine form survives: «" + s1 + "»");
        String s2 = e.correct("ممكن تبحثلي عن صيدلية قريبة");
        t(s2.equals("ممكن تبحثلي عن صيدلية قريبة"), "and so does the person of the verb: «" + s2 + "»");

        // a slip in the same sentence is still repaired, and the feminine is still there afterwards
        String s3 = e.correct("صيدلية قريبة وافتح وتساب");
        // his own spelling now survives a repair elsewhere in the sentence (see HisSpellingTest), so the feminine
        // may come back either way; the assertion is on the word, not the letter: no masculine form replaced it
        boolean feminine = false, masculine = false;
        for (String w : s3.split(" ")) {
            if (w.equals("قريبه") || w.equals("قريبة")) feminine = true;
            if (w.equals("قريب")) masculine = true;
        }
        t(feminine && !masculine, "the feminine form is intact next to a repair: «" + s3 + "»");
        t(s3.indexOf("واتساب") >= 0, "and the slip next to it is repaired: «" + s3 + "»");

        // the repairs this gate must not touch
        t(e.correct("افتح الكاميره").equals("افتح الكاميرا"), "the camera repair still happens");
        t(e.correct("افتح انستقرام").equals("افتح انستجرام"), "the Instagram repair still happens");
        t(e.correct("افتح وتساب").equals("افتح واتساب"), "a listed misspelling still repairs");

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
