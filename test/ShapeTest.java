import ai.ingobia.voice.Shape;

/**
 * The shape of a sentence with more than one thing in it, measured on the rows it was not read from.
 *
 * <p>The rules were read from the 150 training rows and measured on the 100 held out: 89 of 94 correct, and the
 * five that miss are all one kind - a sequential row whose first half is a request the app cannot do at all
 * («خد سكرين شوت»، «ترجم الرسالة»), so it reads as a list inside one request. They are named here rather than
 * hidden, because a classifier that is right about the shapes it knows and silent about the rest is only useful
 * if the rest is written down.
 */
public class ShapeTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        t(Shape.TWO.equals(Shape.of("شغل الكشاف ونبهني الساعة خمسة الفجر")), "two requests: torch and alarm");
        t(Shape.TWO.equals(Shape.of("كلم محمود وابعت لمحمد إني جاي")), "two requests: call and message");
        t(Shape.TWO.equals(Shape.of("اكتب رسالة شكر لابني وابعتها على الواتساب")), "a verb with a pronoun on it is still a verb");
        t(Shape.CONDITIONAL.equals(Shape.of("لو الجو حر شغل الكشاف")), "a condition is not done yet");
        t(Shape.CONDITIONAL.equals(Shape.of("لما أرجع البيت فكرني آخد الدوا")), "an event is a condition too");
        t(Shape.CHOICE.equals(Shape.of("إما افتح يوتيوب أو شغل الراديو")), "a choice is a question back");
        t(Shape.CHOICE.equals(Shape.of("يا ابعت لمحمد يا ابعت لسارة")), "the other way he says a choice");
        t(Shape.PSEUDO.equals(Shape.of("اكتب ملاحظة اشتري لبن وعيش وجبنة")), "one note with a list is one request");
        t(Shape.PSEUDO.equals(Shape.of("كلم محمود وسارة")), "two people, one call");
        t(Shape.PSEUDO.equals(Shape.of("افتح ألبوم صور العيلة والأصحاب")), "«صور» in a list is a noun, not a verb");
        t(Shape.PSEUDO.equals(Shape.of("شغل الكشاف")), "one request");
        t(Shape.ONE.equals(Shape.of("")), "nothing said is nothing, not two");
        // «لو» that asks politely is not a condition, and the recogniser's slip on it is the same word
        t(!Shape.CONDITIONAL.equals(Shape.of("لو سمحت كلم أبويا")), "«لو سمحت» is a request, not a condition");
        t(!Shape.CONDITIONAL.equals(Shape.of("لو سممحت كلم نور")), "a mangled «سمحت» is still politeness");
        t(Shape.CONDITIONAL.equals(Shape.of("لو الجو حر شغل التكييف")), "«لو الجو حر» is a real condition");
        // «دون» is a request like «سجل», and a time phrase in front of the first request does not hide it:
        // both read as one request before, and one half of two was acted on (the 150 training rows, 15 December)
        t(Shape.TWO.equals(Shape.of("دون عندك معاد التحاليل وكلم الدكتور")), "«دون … وكلم» is two requests");
        t(Shape.TWO.equals(Shape.of("بعد العشا دور على صيدلية قريبة وابعتلي العنوان")),
                "a time phrase in front does not make two requests one");

        // the number on the held-out rows, so a change to these rules shows up as a change here
        int n = 0, right = 0;
        try {
            java.util.List<String> lines = java.nio.file.Files.readAllLines(
                    java.nio.file.Paths.get("data/corpus/compose_held.tsv"), java.nio.charset.StandardCharsets.UTF_8);
            for (String line : lines) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] f = line.split("\t");
                if (f.length < 6 || "CANNOT".equals(f[1])) continue;
                String want = "independent".equals(f[1]) || "sequential".equals(f[1]) ? Shape.TWO : f[1];
                n++;
                if (want.equals(Shape.of(f[2]))) right++;
            }
        } catch (Throwable ignored) { }
        t(n >= 90, "the held-out composed rows are there: " + n);
        t(right * 100 / Math.max(1, n) >= 90, "the shape is right on " + right + " of " + n + " of them");
        System.out.println(bad == 0 ? "SHAPE: PASS" : "SHAPE: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
