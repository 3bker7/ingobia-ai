import ai.ingobia.voice.Walk;
import ai.ingobia.voice.Words;
import ai.ingobia.voice.WordMatch;

/**
 * The names the app already used, still meaning what they meant.
 *
 * <p>Twice in one evening a new class was written into a file that already existed, and both times the suite was
 * green because the class that broke was not in the pure list: `Walk` (the learned-screen walk) and `Words` (the
 * JSON field reader the speech engine uses). The build caught them; the suite did not.
 *
 * <p>This holds the two names and one method each, so the next time a file is written over, it fails in seconds
 * instead of at the build.
 */
public class KeptNamesTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        // the JSON reader the speech engine reads its results with
        t("مرحبا".equals(Words.field("{\"text\":\"مرحبا\"}", "text")), "Words still reads a field out of JSON");
        t("".equals(Words.field("{}", "text")), "and gives an empty string for a field that is not there");

        // the learned-screen walk, which is not the web chooser
        t(Walk.PRESS == 1 && Walk.ASK == 3, "Walk still decides about a screen the app has a map for");

        // and the new one is its own class
        t(WordMatch.has("تعلم الآلة", "بيتعلم"), "WordMatch is the word comparison");

        System.out.println(bad == 0 ? "PASS KeptNamesTest" : "FAIL KeptNamesTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
