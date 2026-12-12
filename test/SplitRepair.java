import ai.ingobia.voice.TextEngine;

/** The joined and split words a recogniser produces, which no 1-to-1 replacement can ever repair. */
public class SplitRepair {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");

        // the urgent one: a joined word, which no 1-to-1 replacement can ever repair
        String got = e.correct("افتحالواتساب");
        System.out.println("  joined word -> " + got);
        ok("a joined word is split into two real words", got.equals("افتح الواتساب"));

        // known gaps, printed rather than pretended: a join only happens when one side is not a word on its own
        // (so a spaced article stays two tokens), and a split needs both halves to be words in the corpus (so a
        // misspelt second half is not repaired by splitting)
        String[] gaps = {"ال صوت", "شغلقران", "افتحالوتساب"};
        for (int i = 0; i < gaps.length; i++) {
            System.out.println("  known gap -> " + e.correct(gaps[i]));
        }

        // an affixed form of a word the engine knows is a word he said, not a mishearing: recognised, not rewritten
        String affixed = e.correct("بالواتساب");
        System.out.println("  affixed -> " + affixed);
        ok("an affixed form is left alone", affixed.equals("بالواتساب"));

        // and the bar still holds: a clean sentence is untouched
        ok("a clean sentence is still untouched", e.correct("افتح واتساب").equals("افتح واتساب"));
        ok("and the trap word is still untouched", e.correct("زود الصوت").equals("زود الصوت"));

        System.out.println("SplitRepair: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
