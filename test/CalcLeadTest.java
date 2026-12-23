import ai.ingobia.voice.Calc;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * A filler word in front of a sum does not stop the sum being a sum.
 *
 * <p>Found 23 December measuring the detail instead of the label: «خلاص كام ٤ زايد ٤» - a held-out row - answered
 * «مش فاهم العملية» while «كام ٤ زايد ٤» came to eight. «معلش احسبلي ٤ على ٤» the same, and «طيب»، «طب»، «بص» with
 * them. The app's lead rule already runs in front of every other request; the calculator was the one reading it never
 * reached, and the label said CALC either way, so no count of right answers could see it.
 *
 * <p>The rule is Calc.answerAfterLead: read the sentence as heard first, and take the word off only when that reading
 * leads nowhere. A sum that already worked cannot change, and a sentence that is not a sum cannot become one.
 */
public class CalcLeadTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");

        String[] fillers = {"خلاص", "طيب", "طب", "معلش", "بص"};
        for (int i = 0; i < fillers.length; i++) {
            String said = fillers[i] + " كام ٤ زايد ٤";
            String got = Calc.answerAfterLead(said);
            t("٨".equals(got), "«" + said + "» comes to eight: " + got);
        }
        // the four operators, each behind a filler word
        t("١٦".equals(Calc.answerAfterLead("خلاص كام ٤ في ٤")), "«خلاص كام ٤ في ٤» is sixteen: " + Calc.answerAfterLead("خلاص كام ٤ في ٤"));
        t("٢".equals(Calc.answerAfterLead("خلاص كام ٥ ناقص ٣")), "«خلاص كام ٥ ناقص ٣» is two: " + Calc.answerAfterLead("خلاص كام ٥ ناقص ٣"));
        t("١".equals(Calc.answerAfterLead("معلش احسبلي ٤ على ٤")), "«معلش احسبلي ٤ على ٤» is one: " + Calc.answerAfterLead("معلش احسبلي ٤ على ٤"));
        t("٩".equals(Calc.answerAfterLead("طب كام ٧ زايد ٢")), "«طب كام ٧ زايد ٢» is nine: " + Calc.answerAfterLead("طب كام ٧ زايد ٢"));
        t("٨".equals(Calc.answerAfterLead("خلاص كام ٤ زايد ٤ يساوي كام")), "a sum that repeats its question still comes to eight: " + Calc.answerAfterLead("خلاص كام ٤ زايد ٤ يساوي كام"));

        // what already worked is untouched
        t("٨".equals(Calc.answerAfterLead("كام ٤ زايد ٤")), "«كام ٤ زايد ٤» is still eight: " + Calc.answerAfterLead("كام ٤ زايد ٤"));
        t("٨".equals(Calc.answerAfterLead("احسبلي ٤ زايد ٤")), "«احسبلي ٤ زايد ٤» is still eight: " + Calc.answerAfterLead("احسبلي ٤ زايد ٤"));
        t(Calc.UNSURE.equals(Calc.answerAfterLead("خلاص")), "«خلاص» on its own is not a sum: " + Calc.answerAfterLead("خلاص"));
        t(Calc.UNSURE.equals(Calc.answerAfterLead("معلش طفي الفلاش")), "a softener in front of the torch is still not a sum: " + Calc.answerAfterLead("معلش طفي الفلاش"));
        t(Calc.UNSURE.equals(Calc.answerAfterLead("خلاص ابحث عن ورشة")), "a softener in front of a search is not a sum: " + Calc.answerAfterLead("خلاص ابحث عن ورشة"));
        // the mirror and the app read it the same way
        String d = ShippedPath.detail("خلاص كام ٤ زايد ٤");
        t("calc=٨".equals(d), "the shipped path carries the sum's answer as its detail: " + d);

        System.out.println(bad == 0 ? "CalcLeadTest: PASS" : "CalcLeadTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
