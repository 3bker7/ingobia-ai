import ai.ingobia.voice.ListeningPlan;

/**
 * The listening screen: his sentence grows with a cursor at its end, «فهمت» only appears when something was
 * really understood and repeats his own words, and there is always one way out.
 */
public final class ListeningPlanTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("the title is «بيسمعك…»", "بيسمعك…".equals(ListeningPlan.TITLE));
        ok("there is one way out and it says «إلغاء»", "إلغاء".equals(ListeningPlan.CANCEL));
        ok("and it tells him he may leave the mic", ListeningPlan.LEAVE.indexOf("سيب المايك") >= 0);

        // --- the sentence lands letter by letter, and the cursor marks where his voice stopped
        ok("an empty box shows nothing", !ListeningPlan.showsSentence(""));
        ok("and nothing with only spaces", !ListeningPlan.showsSentence("   "));
        ok("a half sentence shows", ListeningPlan.showsSentence("ابعت لأمي"));
        ok("the cursor is at the end", ("ابعت لأمي" + ListeningPlan.CURSOR).equals(ListeningPlan.live("ابعت لأمي")));
        ok("a partial word shows too", ("ابع" + ListeningPlan.CURSOR).equals(ListeningPlan.live(" ابع ")));

        // --- «فهمت» repeats his words, and says nothing when nothing was understood
        ok("nothing understood means no line", ListeningPlan.understood("ابعت لأمي", "").length() == 0);
        ok("no sentence means no line", ListeningPlan.understood("", "ابعت").length() == 0);
        ok("understood repeats his sentence, not an intent name",
                ("فهمت: ابعت رسالة لأمي «وصلت البيت»").equals(
                        ListeningPlan.understood("ابعت رسالة لأمي «وصلت البيت»", "SEND")));
        ok("and it never names the intent in his line",
                ListeningPlan.understood("ابعت لأمي", "SEND").indexOf("SEND") < 0);

        System.out.println("ListeningPlanTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
