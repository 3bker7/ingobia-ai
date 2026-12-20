import ai.ingobia.voice.Sections;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The section table the phone actually reads.
 *
 * <p>`Sections.shipped()` opened the path «assets/sections.tsv» - a path on a computer and nothing on Android - so
 * on the phone the table was empty and every place-inside-an-app rule was dead while the mirror measured them
 * working (found 20 December, the same defect the app name table had on 17 December). The phone now reads its own
 * asset stream at start, and this test is the proof that a stream fills the table: the bytes of the shipped file,
 * handed in the way the phone hands them.
 */
public class SectionsLoadTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        byte[] bytes = Files.readAllBytes(Paths.get("assets/sections.tsv"));
        Sections fromStream = Sections.load(new ByteArrayInputStream(bytes));
        t(fromStream != null && fromStream.size() >= 10, "a stream fills the table: " + fromStream.size() + " places");
        t(fromStream != null && "search".equals(fromStream.resolve("البحث")), "and the words in it resolve: «البحث»");
        t(Sections.shipped() == fromStream, "the table the phone read is the one every later read gets");
        t(Sections.shipped().near("البحت").equals("search"), "and the one-letter rule works on it: «البحت»");

        // a table that cannot be read is empty, never a guess
        Sections empty = Sections.load(new ByteArrayInputStream(new byte[0]));
        t(empty.size() == 0, "an empty stream is an empty table, not a wrong one");

        System.out.println(bad == 0 ? "SectionsLoadTest: PASS" : "SectionsLoadTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
