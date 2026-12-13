import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.Untrusted;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * How many of his own correct sentences the engine damages. This is the number that decides whether the app is
 * usable, and it has to be zero.
 *
 * <p>The set is `data/his-correct.tsv`: sentences he actually produced, in his own words, with no typo of his in
 * them. A row where he made a mistake himself is not in the set, because a repair there is not damage. Rows come
 * from his WhatsApp messages between 3 and 13 December 2026, from the command phrasings in his own instructions
 * for Ingobia AI, and from `data/his-examples.tsv`.
 *
 * <p>Measured 13 December 2026, before the two rules this test holds: 6 of 65 were damaged. After: 0.
 */
public class HisCorrectTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        // the engine as the app runs it: ListeningService loads the lexicon-trust list at startup, and a test that
        // skips it measures a build nobody ships
        Untrusted.load(new File("assets/untrusted.tsv"));

        List<String> rows = new ArrayList<String>();
        for (String l : Files.readAllLines(new File("data/his-correct.tsv").toPath(), StandardCharsets.UTF_8)) {
            if (l.trim().length() == 0 || l.startsWith("#")) continue;
            rows.add(l.split("\t")[0]);
        }
        t(rows.size() >= 40, "his own correct sentences in the set: " + rows.size());

        int damaged = 0;
        for (String s : rows) {
            String out = e.correct(s);
            if (!out.equals(s)) {
                damaged++;
                t(false, "damaged: «" + s + "» -> «" + out + "»");
            }
        }
        // the standard, and it is met: zero of his own correct sentences come back as something he did not say.
        // It was two before the count gate moved to greater-than-zero (see row 115), and the two are named there
        t(damaged == 0, "his own correct sentences damaged: " + damaged + " of " + rows.size());

        // and the set is not trivially easy: a deliberate misspelling in the same register still repairs
        t(e.correct("افتح وتساب").equals("افتح واتساب"), "a misspelling in the same register still repairs");

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
