import ai.ingobia.voice.TextEngine;
import java.util.ArrayList;
import java.util.List;

/**
 * The app-name list has a ceiling, because the phone's heap does.
 *
 * Found 17 December: widening the app table (every alias the phone's own dictionary knows) made the whole path die
 * with `OutOfMemoryError: Java heap space` inside `setAppWords`, before a sentence was read. `editOne` makes about
 * eighty strings for every letter of every name, so the near-name set grows with the square of the list, and nothing
 * stopped it. The ceiling is the fix, and this test is the proof it holds.
 */
public final class EngineHeapTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        List<String> few = new ArrayList<String>();
        few.add("واتساب"); few.add("يوتيوب"); few.add("فيسبوك");
        e.setAppWords(few);
        ok("a small list still gets its near names", TextEngine.nearSize() > 0);

        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 6000; i++) many.add("برنامج" + i);
        long t0 = System.currentTimeMillis();
        e.setAppWords(many);
        long ms = System.currentTimeMillis() - t0;
        // one name's own spellings can overshoot the ceiling before the loop notices, so the test allows that much
        ok("six thousand names do not grow the near set past its ceiling",
                TextEngine.nearSize() <= 200000 + 2000);
        ok("and the list is built in a moment, not minutes (" + ms + " ms)", ms < 60000);

        System.out.println("EngineHeapTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
