import ai.ingobia.voice.DidYouMean;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Repair;

/**
 * «تقصد الساعة؟» — the question a word two faults away from a name earns, and the cases where it must stay quiet.
 *
 * <p>The owner's ruling through the release gate, 21 December: in a sentence whose goal is empty, a word at most two
 * faults from a known app name or section is a question, not a web search and not another action. The one-fault rule
 * stays the rule for ACTING; asking is allowed to be looser because a question costs him one word and a wrong guess
 * costs him the wrong app.
 *
 * <p>The quiet cases matter as much as the question: a clean name opens without asking, an ordinary word he looks up
 * («أشوف الجو») stays a search, and a sentence that names an app anywhere is never a question about its last word.
 */
public class DidYouMeanTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        KnownApps.load("assets/apps.tsv");

        // the row that started it: «اسلاعةه» is «الساعة» with two letters swapped and one added
        t("تقصد الساعة؟".equals(DidYouMean.ask("محتاج أشوف اسلاعةه")), "a clock with two faults earns the question");
        t(Repair.faults("اسلاعةه", "الساعة") == 2, "and the count is two faults, because a swap is one");

        // and the quiet cases
        t(DidYouMean.ask("محتاج أشوف الملفات").length() == 0, "a clean name opens without asking");
        t(DidYouMean.ask("أشوف الجو").length() == 0, "an ordinary word he looks up is not a question");
        t(DidYouMean.ask("محتاج أشوف").length() == 0, "a verb with nothing after it asks nothing");
        t(DidYouMean.ask("وريني الجروبات في فيسبوك لايت").length() == 0, "a sentence that names an app is not a question");
        t(DidYouMean.ask("ابعت رسالة لماما").length() == 0, "a sentence that is not a show verb is not this question");
        t(DidYouMean.ask("").length() == 0, "an empty sentence asks nothing");

        System.out.println(bad == 0 ? "DIDYOUMEAN: PASS" : "DIDYOUMEAN: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
