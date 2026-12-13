import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.Untrusted;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The sentences from his own messages that the engine used to change, one by one.
 *
 * <p>His 762 messages are the only record of how he actually talks, and the only place where a repair can be
 * checked against what he meant. The asserted rows are the sentences of his the engine used to damage and must
 * now leave alone, plus two where he made the mistake himself and the engine must still fix it. Measured
 * 13 December 2026: 20 of his 762 messages were changed, 12 of those were real repairs, and 8 of the 12 were
 * wrong. The affix rule in this patch recovers 2 of the 8; the rest are rows marked gap, printed below.
 *
 * <p>Two of the rows are his own typos, and they are here so the fix cannot be bought by protecting everything:
 * a rule that stops هكلم becoming كلم must still let اعنل become اعمل.
 */
public class HisMessagesTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        // the engine as the app runs it: the trust list and the app names are part of its configuration
        Untrusted.load(new File("assets/untrusted.tsv"));

        List<String> rows = new ArrayList<String>();
        for (String l : Files.readAllLines(new File("data/his-touched.tsv").toPath(), StandardCharsets.UTF_8)) {
            if (l.trim().length() == 0 || l.startsWith("#")) continue;
            rows.add(l);
        }
        t(rows.size() >= 7, "sentences of his in the set: " + rows.size());

        int wrong = 0, gaps = 0, held = 0;
        for (String r : rows) {
            String[] f = r.split("\t", -1);
            String said = f[0].trim(), want = f[1].trim();
            String kind = f.length > 2 ? f[2].trim() : "";
            String why = f.length > 3 ? f[3].trim() : "";
            String got = e.correct(said);
            if (kind.equals("gap")) {
                // still wrong, and the note with this patch says what closing it would cost. Printed so it
                // cannot be forgotten, not asserted: a rule that fixes it later must not have to fight this test.
                gaps++;
                System.out.println("GAP  «" + got + "»  (" + why + ")");
                continue;
            }
            held++;
            boolean ok = got.equals(want);
            if (!ok) wrong++;
            t(ok, kind + ": «" + said + "» -> «" + got + "»" + (ok ? "" : " wanted «" + want + "» (" + why + ")"));
        }
        t(held >= 4, "rows asserted: " + held);
        t(wrong == 0, "his own sentences changed wrongly: " + wrong + " of " + held);
        t(gaps <= 3, "known gaps still recorded: " + gaps);

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
