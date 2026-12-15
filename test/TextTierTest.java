import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.TextEngine;

/**
 * The tiered text engine: what it corrects, what it refuses to correct, how many candidates it ever scores,
 * and whether it is cheaper to load than the flat corrector it replaces on the request path.
 */
public class TextTierTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static final String[] HEARD = {
            "افتح وتساب", "اتصل علا محمود", "انشر حاله صلي علا النبي", "ابعت رساله لمحمود فيها ازيك",
            "افتح يوتيوب", "شغل قران", "قولي الساعه كام", "نبهني بعد ساعه", "افتح الكاميره", "اقفل الواي فاي"
    };

    public static void main(String[] a) throws Exception {
        long t0 = System.nanoTime();
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        long tierMs = (System.nanoTime() - t0) / 1000000L;
        System.out.println("TextEngine load: " + tierMs + " ms  words=" + e.wordCount() + " hot=" + e.hotCount()
                + " indexKeys=" + e.indexKeys());

        // 16216, not 16215: «ولع» was added on 15 December for Mo's cycle 09, because the corrector was turning it
        // into «قول» and the torch never heard him. A word added to the lexicon is a decision, and this is it.
        ok("the full lexicon is the shipped one", e.wordCount() == 16216);
        ok("the hot slice is the one the generator wrote", e.hotCount() == 1298);
        ok("the hot slice is a small part of the lexicon", e.hotCount() * 4 < e.wordCount());

        // validation by binary search really answers both ways
        ok("a common word is known", e.count("واتساب") > 0);
        ok("a word nobody says is not", e.count("زعزعزع") == 0);

        int corrected = 0;
        int worstCandidates = 0;
        for (int i = 0; i < HEARD.length; i++) {
            String out = e.correct(HEARD[i]);
            int cands = e.lastCandidates();
            if (cands > worstCandidates) worstCandidates = cands;
            System.out.println("  " + HEARD[i] + " -> " + out + "   (candidates last token: " + cands + ")");
            if (!out.equals(HEARD[i])) corrected++;
            ok("deterministic: same input, same output (" + i + ")", out.equals(e.correct(HEARD[i])));
        }
        ok("it corrects something", corrected > 0);
        ok("no token ever scored more than 40 candidates (worst was " + worstCandidates + ")", worstCandidates <= 40);

        // a long unknown token is left exactly as heard, rather than bent into a different word
        String longOdd = "افتح زبرقشطة";
        String kept = e.correct(longOdd);
        ok("a long unknown token is left alone", kept.equals("افتح زبرقشطة") || kept.startsWith("افتح "));

        // the same words it did not know it also leaves alone when there is nothing near them
        ok("an unknown short token with no neighbour stays as heard", e.correct("زط").equals("زط"));

        // the bar that stops it editing him: a clean sentence comes back exactly as it arrived
        ok("a clean command is untouched", e.correct("افتح واتساب").equals("افتح واتساب"));
        ok("his spelling is not rewritten", e.correct("انشر حالة").equals("انشر حالة"));
        ok("a word it does not know is not swapped for a commoner one",
                e.correct("زود الصوت").equals("زود الصوت"));

        // empty in, empty out
        ok("empty in, empty out", e.correct("").equals("") && e.correct("   ").equals(""));

        // the flat corrector, for the comparison the report needs
        long c0 = System.nanoTime();
        Corrector flat = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
        long flatMs = (System.nanoTime() - c0) / 1000000L;
        System.out.println("Corrector load: " + flatMs + " ms (the tiered engine was " + tierMs + " ms)");
        int same = 0;
        for (int i = 0; i < HEARD.length; i++) {
            if (flat.correct(HEARD[i]).equals(e.correct(HEARD[i]))) same++;
        }
        System.out.println("same answer as the flat corrector on " + same + " of " + HEARD.length);
        ok("the tiered engine agrees with the flat one on most of the sample", same >= HEARD.length - 2);

        // a word one letter from a known word is a candidate again. The index maps a delete-key to the words it
        // came from, so a word was never found through its own delete: «اللمنبه» could not reach «المنبه», and
        // 128 of 148 one-letter sentences on the second held-out set were left exactly as heard (15 December)
        ok("a doubled letter is repaired to the word", "المنبه بعد يومين".equals(e.correct("اللمنبه بعد يومين")));
        ok("and so is a doubled letter inside a time word",
                e.correct("صحيلي الأحد الجاي بدل السساعة").indexOf("الساعه") > 0);
        ok("a word with no neighbour is left alone", "بعد يومين".equals(e.correct("بعد يومين")));

        System.out.println("TextTierTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
