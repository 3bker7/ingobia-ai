import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.Untrusted;

import java.io.File;

/**
 * The affix rule, on the shapes that were broken: his own verb forms with the Egyptian future ه and the person
 * suffix ت.
 *
 * <p>The rule was there and never ran. A suffix was only ever looked at when a prefix had matched, so شوفت and
 * هكلم were never examined and every one of them was repaired to its bare stem. The fix is that the suffix reading
 * stands on its own, and that a repair is one edit whatever the token's length, because two edits on a four- or
 * five-letter word is how اديهم became ناديه and فاضل became فضلك.
 *
 * <p>The second half is why this is not simply "protect more": his real typos must still repair, and وتساب must
 * still repair into واتساب, which is what the stem bar of 50 is holding.
 *
 * <p>Measured on his 65 correct sentences: 7 were damaged before this, 3 after, and none newly damaged. The three
 * that remain (هدخل, وحسن زر التحديث داخلي, and بيعمل read as بي عمل) are open, and they are not asserted here as
 * correct: a test that accepts a defect is worse than no test.
 */
public final class AffixTest {

    private static int passed = 0, failed = 0;

    private static void t(boolean ok, String what) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("BAD  " + what); }
    }

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        // the curated list of words our own corpus damaged is what lets «وتساب» reach «واتساب»
        Untrusted.load(new File("assets/untrusted.tsv"));

        // his own forms survive, with no prefix in front of them
        t(e.correct("شوفت المنبه").equals("شوفت المنبه"), "a suffix with no prefix is recognised: «شوفت»");
        t(e.correct("هكلم محمود بكرة").equals("هكلم محمود بكرة"), "and the future ه is a prefix: «هكلم»");
        t(e.correct("اديله تاسكات").equals("اديله تاسكات"), "and a short verb is not rewritten by two edits: «اديله»");
        t(e.correct("فاضل كام بند").equals("فاضل كام بند"), "nor is «فاضل»");
        t(e.correct("اديهم تاسكات").startsWith("اديهم"), "nor «اديهم»");

        // his real typos still repair
        t(e.correct("اعنل دي").equals("اعمل دي"), "a real typo still repairs: «اعنل» -> «اعمل»");
        t(e.correct("حجاة").equals("حاجه"), "and «حجاة» -> «حاجه»");
        t(e.correct("افتح وتساب").equals("افتح واتساب"), "and his misspelling of the app still repairs: «وتساب»");
        t(e.correct("وتساب").equals("واتساب"), "even alone, which is what the stem bar of 50 is protecting");

        // and the words the engine already got right are untouched
        t(e.correct("دورلي على صيدلية قريبة").equals("دورلي على صيدلية قريبة"), "the feminine form still survives");

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
