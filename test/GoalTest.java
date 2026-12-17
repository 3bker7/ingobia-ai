import ai.ingobia.voice.Goal;
import ai.ingobia.voice.KnownApps;
import java.io.FileInputStream;

/**
 * The three sentences that were acted on, and the rule behind them.
 *
 * Owner, 17 December: «قهوة الصبح أحسن من المسا» opened a search, «تلاتة وأربعة» was worked out, and «بابا قال لي
 * حاجة زي دي» opened an app. The rule is not those three lines: a sentence with no clear goal stops, and a single
 * word that is an app name passes.
 */
public final class GoalTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        KnownApps.load(new FileInputStream("assets/apps.tsv"));

        // the three that acted wrongly
        ok("a sentence about coffee in the morning is not a search", !Goal.enough("SEARCH", "قهوة الصبح أحسن من المسا"));
        ok("two numbers with no operation are not a sum", !Goal.enough("CALC", "تلاتة وأربعة"));
        ok("«بابا قال لي حاجة زي دي» does not open anything", !Goal.enough("OPEN", "بابا قال لي حاجة زي دي"));

        // and the real requests of the same shape still pass
        ok("«دور على قهوة» is a search", Goal.enough("SEARCH", "دور على قهوة"));
        ok("«فين أقرب صيدلية» is a search", Goal.enough("SEARCH", "فين أقرب صيدلية"));
        ok("«احسب ٢ في ٣» is a sum", Goal.enough("CALC", "احسب ٢ في ٣"));
        ok("«٢٥ زايد ٣٨» is a sum", Goal.enough("CALC", "٢٥ زايد ٣٨"));
        ok("«افتح واتساب» opens an app", Goal.enough("OPEN", "افتح واتساب"));
        ok("«الواتساب» alone is an app", Goal.enough("OPEN", "الواتساب"));
        ok("a call needs a person", Goal.enough("CALL", "كلم محمود"));
        ok("a call with no one in it has no goal", !Goal.enough("CALL", "اتصل"));
        ok("an alarm needs a time", Goal.enough("ALARM", "نبهني ٧ الصبح"));
        ok("an alarm with no time has no goal", !Goal.enough("ALARM", "المنبه"));
        ok("a family this rule does not know is left alone", Goal.enough("NOTE", "اكتب ملاحظة اشتري فاكهة"));
        ok("an empty sentence has no goal and no crash", !Goal.enough("SEARCH", ""));

        System.out.println("GoalTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
