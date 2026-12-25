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
        // --- item 21 (19 December): «افتح واتساب وشات سمر» is two steps, and the verb is inherited once
        List<String> twoSteps = Split.parts("افتح واتساب وشات سمر");
        t(twoSteps.size() == 2, "the app and the place inside it are two steps: " + twoSteps);
        t(twoSteps.size() == 2 && "افتح واتساب".equals(twoSteps.get(0)), "the first is the app");
        t(twoSteps.size() == 2 && "افتح شات سمر".equals(twoSteps.get(1)), "and the second inherits the verb: " + twoSteps);
        List<String> spoken = Split.parts("افتح واتساب وافتح شات سمر");
        t(spoken.size() == 2, "the same sentence with both verbs is still two: " + spoken);
        t(Split.parts("افتح واتساب والنت").size() == 1, "«افتح واتساب والنت» stays one sentence");
        t(Split.parts("افتح تيك تيك والاشعارات").size() == 2, "a place inside an app is a place");
        // 24 December: a second call inherits the verb. «رن على محمود وبعدين على طارق» was «مقدرتش أفصلها», and a
        // person asking for two calls in order got nothing at all.
        List<String> calls = Split.parts("رن على محمود وبعدين على طارق");
        t(calls.size() == 2, "two calls in order are two steps: " + calls);
        t(calls.size() == 2 && "رن على طارق".equals(calls.get(1)), "and the second inherits the verb: " + calls);
        t(Split.parts("كلم محمود وبعدين كلم طارق").size() == 2, "both verbs said: still two");
        t(!"كلم كلم طارق".equals(Split.parts("كلم محمود وبعدين كلم طارق").get(1)), "and the verb is not doubled");
        t(Split.parts("اتصل بمحمود وبعدين بنور").size() == 2, "«اتصل بمحمود وبعدين بنور» is two calls");
        // THE APP'S OWN VERBS START A REQUEST, NOT A SECOND HAND LIST (found 25 December, sweeping the compound axis):
        // «حط» and «ذكرني» are verbs the app answers to and were not in this list, so «حط منبه ٧ الصبح وذكرني ادفع
        // الكهربا الساعة ٩» was read as one alarm and answered «المنبه الساعة كام؟» - a question about a time the
        // sentence had just said - while the same sentence with «نبهني» split into two.
        t(Split.parts("حط منبه ٧ الصبح وذكرني ادفع الكهربا الساعة ٩").size() == 2,
                "«حط منبه … وذكرني …» is two requests: " + Split.parts("حط منبه ٧ الصبح وذكرني ادفع الكهربا الساعة ٩"));
        t(Split.parts("حط منبه ٧ الصبح وافتح يوتيوب").size() == 2,
                "and an alarm and an app are two: " + Split.parts("حط منبه ٧ الصبح وافتح يوتيوب"));
        t(Split.parts("حط منبه ٧ الصبح واكتب في الملاحظات اشتري لبن").size() == 2,
                "and an alarm and a note are two: " + Split.parts("حط منبه ٧ الصبح واكتب في الملاحظات اشتري لبن"));
        t(Split.parts("حط منبه ٧ الصبح").size() == 1, "one request stays one");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
