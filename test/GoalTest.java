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
        // three narrow rules, not a general one (owner's decision, 17 December): a call and an alarm are left
        // alone by this class - the rule for them is the app's own reader, and a gate here cost real requests
        ok("a call is not this rule's business", Goal.enough("CALL", "كلم محمود"));
        ok("an alarm is not this rule's business", Goal.enough("ALARM", "نبهني ٧ الصبح"));
        ok("«٥٢ زايد ٣٨» is a sum even with no verb: it has an operation", Goal.enough("CALC", "٥٢ زايد ٣٨"));
        ok("«كام ١٥ ناقص ٣» is a sum", Goal.enough("CALC", "كام ١٥ ناقص ٣"));
        ok("a question mark makes it a sum", Goal.enough("CALC", "٤٥ ناقص ٥؟"));
        ok("an app name inside a word is not an app", !Goal.enough("OPEN", "قال لي حاجة زي دي"));
        ok("a search with no search word is not a search", !Goal.enough("SEARCH", "الصيدلية القريبة"));
        ok("a family this rule does not know is left alone", Goal.enough("NOTE", "اكتب ملاحظة اشتري فاكهة"));
        ok("an empty sentence has no goal and no crash", !Goal.enough("SEARCH", ""));
        // a note needs a note verb: «عايز ابعت واتس لـالمدير» came back from the model as a note and was written down,
        // when the sentence is a message to somebody the book does not know and the answer is «أبعت لمين؟» (found
        // 21 December, the sixth held-out seed)
        ok("a message to a role is not a note", !Goal.enough("NOTE", "عايز ابعت واتس لـالمدير"));
        ok("a note with its own verb is still a note", Goal.enough("NOTE", "سجل عندك احجز دكتور أسنان"));
        ok("and the recogniser's «تسجل» is the same verb", Goal.enough("NOTE", "محتاج تسجل احجز دكتور"));

        System.out.println("GoalTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
