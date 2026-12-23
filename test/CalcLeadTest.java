import ai.ingobia.voice.Calc;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Lead;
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

        // a word in front that no list knows, because the rule does not need a list (main, 23 December)
        String[] unknown = {"كويس", "تمام", "أوكي", "طبعا"};
        for (int i = 0; i < unknown.length; i++) {
            String said = unknown[i] + " كام ٤ زايد ٤";
            String got = Calc.answerAfterLead(said);
            t("٨".equals(got), "«" + said + "» comes to eight with nobody having written «" + unknown[i] + "» anywhere: " + got);
        }
        // two words in front still come off, three do not: a sentence that needs three is not a command
        t("٨".equals(Calc.answerAfterLead("كويس تمام كام ٤ زايد ٤")), "two words in front still come off: " + Calc.answerAfterLead("كويس تمام كام ٤ زايد ٤"));
        t(Calc.UNSURE.equals(Calc.answerAfterLead("يا عم يا عم كام ٤ زايد ٤")), "three words in front is not a command with a word in front: " + Calc.answerAfterLead("يا عم يا عم كام ٤ زايد ٤"));

        // a negation is never taken off: «مش عايز أحسب» must not become «عايز أحسب»
        t(Calc.UNSURE.equals(Calc.answerAfterLead("مش كام ٤ زايد ٤")), "a sentence that starts with a negation is not peeled: " + Calc.answerAfterLead("مش كام ٤ زايد ٤"));
        t(Calc.UNSURE.equals(Calc.answerAfterLead("مش عايز أحسب ٤ زايد ٤")), "«مش عايز أحسب» never becomes a sum: " + Calc.answerAfterLead("مش عايز أحسب ٤ زايد ٤"));
        t(Calc.UNSURE.equals(Calc.answerAfterLead("بلاش كام ٤ زايد ٤")), "«بلاش» in front is not peeled either: " + Calc.answerAfterLead("بلاش كام ٤ زايد ٤"));
        t(Lead.negation("مش") && Lead.negation("بلاش") && !Lead.negation("كويس"), "the negation reader knows a negation and does not think every word is one");

        // a misheard sentence is not a sum however few words are left: the suite's verb sweep caught «احسب في ٤» being
        // peeled down to «٤» and answered four (24 December), so the remainder has to be a sum, not a number
        t(Calc.UNSURE.equals(Calc.answerAfterLead("احسب في ٤")), "«احسب في ٤» is not a sum: " + Calc.answerAfterLead("احسب في ٤"));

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
