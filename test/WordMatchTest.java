import ai.ingobia.voice.WordMatch;

/**
 * A word is a word: the three defects of 14 December, held as one rule.
 */
public class WordMatchTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        t(WordMatch.has("تكامل أنظمة الذكاء الاصطناعي", "كام") == false, "«كام» is not a word of «تكامل»");
        t(WordMatch.has("مباراة الكورة بكرة الساعة كام", "كام"), "but it is a word when it stands alone");
        t(WordMatch.has("Facebook", "ok") == false, "«ok» is not a word of «Facebook»");
        t(WordMatch.has("موافق ok تمام", "ok"), "and it is one when it stands alone");
        t(WordMatch.has("delete_account", "account"), "an id is split on underscores, so its word is a word");
        t(WordMatch.has("حذف الحساب", "حساب"), "and the Arabic word is found beside its verb");
        t(WordMatch.has("تعلم الآلة", "بيتعلم"), "the same root counts as the same word");
        t(WordMatch.has("علم البيانات", "تعلم") == false, "«تعلم» is not «علم»: a root is not a licence");
        t(WordMatch.is("تمام", "تمام"), "the whole thing is the word");
        t(WordMatch.is("تمام يا فندم", "تمام") == false, "and a word inside a sentence is not the whole thing");
        t(WordMatch.has("", "x") == false, "nothing holds no words");
        t(WordMatch.has("نص", "") == false, "an empty word is not a word");

        System.out.println(bad == 0 ? "PASS WordMatchTest" : "FAIL WordMatchTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
