import ai.ingobia.voice.HisWords;

import java.io.File;
import java.util.List;

/**
 * His own words, kept on his phone and nowhere else.
 *
 * <p>The owner's ruling through the release gate, 21 December: the app learns from his speech, and the sentence he said
 * with what happened to it is the most valuable row the project can have. The other half of that ruling is the one
 * this test guards: the file stays on the phone - it is written and read, never sent - and it cannot grow without end
 * on a phone that is used every day.
 */
public class HisWordsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        File dir = new File("/tmp/hiswords-test-" + System.nanoTime());
        File f = new File(dir, HisWords.NAME);
        try {
            t(HisWords.lines(f).isEmpty(), "a file that does not exist yet is an empty list, not a crash");

            HisWords.keep(f, "افتح يوتيوب", "OPEN", 1L);
            HisWords.keep(f, "  ", "OPEN", 2L);
            HisWords.keep(f, "فكرني بكرة الصبح", "REMIND", 3L);
            List<String> rows = HisWords.lines(f);
            t(rows.size() == 2, "an empty sentence keeps nothing, and the two real ones are kept");
            t(rows.get(0).startsWith("1\tOPEN\t"), "the row is when, what the app did, then his words");
            t(rows.get(1).endsWith("\tفكرني بكرة الصبح"), "and the words are kept as he said them");

            // a tab or a newline inside the sentence cannot break the file into rows that look like other rows
            HisWords.keep(f, "ابعت\tرسالة\nلطارق", "SEND", 4L);
            t(HisWords.lines(f).size() == 3, "a sentence with a tab or a newline is still one row");

            // and the file is bounded: the oldest rows go first, and the newest are kept
            for (int i = 0; i < HisWords.MAX + 5; i++) HisWords.keep(f, "جملة " + i, "OPEN", 100L + i);
            List<String> capped = HisWords.lines(f);
            t(capped.size() == HisWords.MAX, "the file keeps at most " + HisWords.MAX + " rows");
            t(capped.get(capped.size() - 1).endsWith("جملة " + (HisWords.MAX + 4)), "the newest row is there");
            t(!capped.get(0).endsWith("جملة 0"), "and the oldest are the ones dropped");
        } finally {
            File[] kids = dir.listFiles();
            if (kids != null) for (int i = 0; i < kids.length; i++) kids[i].delete();
            dir.delete();
        }

        System.out.println(bad == 0 ? "HISWORDS: PASS" : "HISWORDS: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
