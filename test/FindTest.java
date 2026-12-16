import ai.ingobia.voice.Find;

/**
 * A search answer is used only when it names the app, names the place, and says what to press.
 *
 * <p>Ahmed, 15 December: a path built from a page can be right for another phone and wrong on his.
 */
public class FindTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        String good = "افتح واتساب واضغط على الحالة من تحت";
        t(Find.certain(good, "واتساب", "الحالة"), "names the app, the place and what to press");
        t(!Find.certain(good, "فيسبوك", "الحالة"), "another app is not this app");
        t(!Find.certain(good, "واتساب", "الإعدادات"), "another place is not this place");
        t(!Find.certain("واتساب برنامج محادثات مشهور", "واتساب", "الحالة"), "a page that only describes it is not an answer");
        t(!Find.certain("", "واتساب", "الحالة"), "an empty answer is not an answer");
        t(Find.certain("في واتساب دوس على الحالة", "واتساب", "الحالة"), "another way of saying what to press");
        t(Find.query("واتساب", "الحالة").contains("الحالة") && Find.query("واتساب", "الحالة").contains("واتساب"),
                "the question uses his words: " + Find.query("واتساب", "الحالة"));
        t(Find.key("واتساب", "الحالة").equals("screen:واتساب:الحالة"), "what is kept says which place it is");
        System.out.println(bad == 0 ? "FIND: PASS" : "FIND: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
