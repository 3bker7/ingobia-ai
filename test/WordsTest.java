import ai.ingobia.voice.Words;

/**
 * A word is a word: the three defects of 14 December, held as one rule.
 */
public class WordsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        t(Words.has("تكامل أنظمة الذكاء الاصطناعي", "كام") == false, "«كام» is not a word of «تكامل»");
        t(Words.has("مباراة الكورة بكرة الساعة كام", "كام"), "but it is a word when it stands alone");
        t(Words.has("Facebook", "ok") == false, "«ok» is not a word of «Facebook»");
        t(Words.has("موافق ok تمام", "ok"), "and it is one when it stands alone");
        t(Words.has("delete_account", "account"), "an id is split on underscores, so its word is a word");
        t(Words.has("حذف الحساب", "حساب"), "and the Arabic word is found beside its verb");
        t(Words.has("تعلم الآلة", "بيتعلم"), "the same root counts as the same word");
        t(Words.has("علم البيانات", "تعلم") == false, "«تعلم» is not «علم»: a root is not a licence");
        t(Words.is("تمام", "تمام"), "the whole thing is the word");
        t(Words.is("تمام يا فندم", "تمام") == false, "and a word inside a sentence is not the whole thing");
        t(Words.has("", "x") == false, "nothing holds no words");
        t(Words.has("نص", "") == false, "an empty word is not a word");

        System.out.println(bad == 0 ? "PASS WordsTest" : "FAIL WordsTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
