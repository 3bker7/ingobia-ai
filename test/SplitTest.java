import ai.ingobia.voice.Split;
import java.util.List;

/** Two commands in one sentence, split only where both halves are commands. */
public class SplitTest {
    static int bad = 0;
    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }
    public static void main(String[] a) {
        List<String> one = Split.parts("اتصل على محمود");
        t(one.size() == 1, "split: one command stays one");

        List<String> two = Split.parts("افتح واتساب وبعدين ابعت لمحمود");
        t(two.size() == 2, "split: «وبعدين» splits two commands -> " + two);
        t(two.size() == 2 && two.get(0).contains("افتح"), "split: the first half keeps its verb");

        List<String> and = Split.parts("اتصل على محمود وانشر حالة صلي على النبي");
        t(and.size() == 2, "split: «و» splits when both halves are commands -> " + and);

        List<String> notCommands = Split.parts("انا في الطريق ومحتاج اروح البيت");
        t(notCommands.size() == 1, "split: prose with «و» is not split");

        List<String> half = Split.parts("شغل الفيسبوك وادخل على صفحتي الشخصية");
        t(half.size() == 1, "split: a half the app cannot do keeps the sentence whole -> " + half);
        // a «و» that begins a word is not a joiner: «ورشة» is a word, and reading its first letter as a joiner
        // refused the whole sentence - «ابحث عن ورشة قريبة» said nothing at all (measured 16 December: 18 rows)
        t(!Split.secondClause("ابحث عن ورشة قريبة"), "«ورشة» is not a joiner");
        t(!Split.secondClause("دور على ورشة حواليا"), "and neither is it in a longer sentence");
        t(Split.secondClause("كلم ماما و ابعت رسالة"), "a «و» standing on its own is still a joiner");
        t(Split.secondClause("شغل النور و بعدين اقفل الباب"), "and so is one with a word after it");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
