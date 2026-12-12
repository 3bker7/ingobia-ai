import ai.ingobia.voice.StatusSize;
import ai.ingobia.voice.StatusSize.Choice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The size control is found by what it says, and the largest is chosen by a rule written before it ran. */
public class StatusSizeTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Choice c(String label, int height, int right) {
        return new Choice(label, "", "", height, right, false);
    }

    static List<Choice> list(Choice... cs) {
        return new ArrayList<Choice>(Arrays.asList(cs));
    }

    public static void main(String[] a) {
        // --- the control that opens the sizes
        ok("«Aa» is the size control", StatusSize.isControl("Aa", "", ""));
        ok("and in lower case", StatusSize.isControl("aa", "", ""));
        ok("an Arabic label is too", StatusSize.isControl("حجم الخط", "", ""));
        ok("a content description alone is enough", StatusSize.isControl("", "Font size", ""));
        ok("an id alone is enough", StatusSize.isControl("", "", "com.whatsapp:id/font_size_button"));
        ok("the send button is not the size control", !StatusSize.isControl("إرسال", "", ""));
        ok("nor is Send in English", !StatusSize.isControl("Send", "", ""));
        ok("nor the status tab", !StatusSize.isControl("الحالات", "", ""));
        ok("a sentence that mentions size is not the control",
                !StatusSize.isControl("حجم الملف كبير", "", ""));
        ok("an empty node is not the control", !StatusSize.isControl("", "", ""));

        // --- which option is the largest
        ok("the tallest of a row of Aa is the largest",
                StatusSize.largest(list(c("Aa", 30, 100), c("Aa", 60, 300), c("Aa", 45, 200))) == 1);
        ok("on the same height the rightmost wins, because they run small to large",
                StatusSize.largest(list(c("Aa", 40, 200), c("Aa", 40, 400), c("Aa", 40, 300))) == 1);
        ok("a word that says large beats a taller box",
                StatusSize.largest(list(c("Aa", 90, 100), c("كبير", 20, 200))) == 1);
        ok("and in English", StatusSize.largest(list(c("Aa", 90, 100), c("Large", 20, 200))) == 1);
        ok("the control that opened the sheet is never the choice",
                StatusSize.largest(list(new Choice("Aa", "", "", 999, 999, true))) == -1);
        ok("no options at all is -1, not a guess", StatusSize.largest(null) == -1);
        ok("an empty sheet is -1", StatusSize.largest(list()) == -1);
        ok("options that are not font-like are ignored",
                StatusSize.largest(list(c("إرسال", 90, 100), c("حذف", 80, 200))) == -1);

        // --- what the stage line says, in both cases
        ok("a set size says it was set", StatusSize.said(true).indexOf("كبرت") >= 0);
        ok("the fallback says the default size was used", StatusSize.said(false).indexOf("الافتراضي") >= 0);
        ok("the fallback does not pretend it worked",
                StatusSize.said(false).indexOf("كبرت") < 0);
        ok("the two stage lines are different", !StatusSize.said(true).equals(StatusSize.said(false)));
        ok("the log codes are tokens, not sentences",
                StatusSize.code(true).equals("largest") && StatusSize.code(false).equals("default"));

        // --- the named target, and the bound on trying
        ok("the size asked for is the largest", "largest".equals(StatusSize.WANTED));
        ok("the sheet gets a bounded number of looks", StatusSize.LOOKS > 0 && StatusSize.LOOKS <= 3);
        ok("the stages are distinct", StatusSize.NOT_TRIED != StatusSize.OPENED
                && StatusSize.OPENED != StatusSize.PICKED && StatusSize.PICKED != StatusSize.DONE);

        System.out.println("StatusSizeTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
