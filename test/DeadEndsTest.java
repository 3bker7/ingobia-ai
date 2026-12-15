import ai.ingobia.voice.DeadEnds;

import java.io.File;
import java.nio.file.Files;

/**
 * The presses that led nowhere, remembered.
 *
 * <p>Measured on 15 December: three runs on the same news site stopped at the same press every time and learned
 * nothing between them. This holds the memory to what makes it useful: it knows the exact pair (page, label), it
 * does not leak to another page, it survives being written and read back, and a damaged line is counted rather than
 * turned into a memory.
 */
public class DeadEndsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        File dir = Files.createTempDirectory("dead").toFile();
        File f = new File(dir, "dead.tsv");
        DeadEnds d = new DeadEnds(f);
        t(d.size() == 0, "a fresh memory knows nothing");

        t(d.add("أخبار الرياضة", "رياضة"), "the press is remembered");
        t(d.known("أخبار الرياضة", "رياضة"), "and it is known on that page");
        t(!d.known("أخبار الرياضة", "كرة عالمية"), "another label on the same page is not");
        t(!d.known("الرئيسية", "رياضة"), "and the same label on another page is not");
        t(d.size() == 1, "and only one thing was remembered: " + d.size());

        DeadEnds again = new DeadEnds(f);
        t(again.known("أخبار الرياضة", "رياضة"), "it is still known after being read back from disk");
        t(again.add("أخبار الرياضة", "رياضة"), "adding the same one again is not an error");
        t(again.size() == 1, "and does not duplicate it: " + again.size());

        File damaged = new File(dir, "bad.tsv");
        Files.write(damaged.toPath(), "أخبار الرياضة\tرياضة\nسطر تالف من غير فصل\n".getBytes("UTF-8"));
        DeadEnds dmg = new DeadEnds(damaged);
        t(dmg.damaged() == 1, "a damaged line is counted: " + dmg.damaged());
        t(dmg.size() == 1, "and the readable one is kept: " + dmg.size());

        System.out.println(bad == 0 ? "PASS DeadEndsTest" : "FAIL DeadEndsTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
