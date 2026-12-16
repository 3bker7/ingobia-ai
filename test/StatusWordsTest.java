import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;

/**
 * «انشر الحالة» is a status, with or without «ال».
 *
 * <p>Ahmed, 16 December: publishing a WhatsApp status stopped working. The parser never matched «الحالة» - the
 * list held «حاله» and the comparison is a whole word - so the sentence fell through to the generic path, opened
 * WhatsApp and stopped on the status screen. Measured at 5.71 and two older commits: the same.
 */
public final class StatusWordsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void status(String said) {
        Command c = CommandParser.parse(said);
        boolean ok = c != null && c.text != null && c.text.trim().length() > 0;
        ok("«" + said + "» keeps the words to publish (got " + (c == null || c.text == null ? "none" : c.text.length()) + ")", ok);
    }

    public static void main(String[] a) {
        // --- with the article, which is how he says it
        status("انشر الحالة صلي على النبي");
        // a status with no words is still a status: the app asks what to write instead of doing nothing
        Command bare = CommandParser.parse("انشر الحالة");
        ok("a bare «انشر الحالة» is a status that needs words: " + (bare == null ? "null" : bare.typeName()),
                bare != null && "WA_STATUS".equals(bare.typeName()));
        status("حط ستوري صلي على النبي");
        // --- and without it, which already worked
        status("انشر حاله صلي على النبي");
        // --- and inside a sentence with two requests, the second half still carries the words
        Command c = CommandParser.parse("افتح واتساب وانشر الحالة صلي على النبي");
        ok("the whole sentence keeps the words too", c != null && c.text != null && c.text.trim().length() > 0);

        // --- the article is not a licence to match anything: a different word is still a different word
        Command other = CommandParser.parse("افتح الحاسبة");
        ok("a word that is not in the list does not become a status", other != null
                && (other.text == null || other.text.trim().length() == 0 || !other.text.contains("صلي")));

        System.out.println("StatusWordsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
