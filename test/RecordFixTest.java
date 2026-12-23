import ai.ingobia.voice.RecordFix;
import ai.ingobia.voice.Records;

/**
 * He corrects, he does not delete (main, 23 December): «واحد بيتكلم مش بيمسح — بيصحّح». The rule that makes this
 * test worth having is the one that was broken on the simulator: «لأ، ١٥ مش ٥٠» came back «هيتسجلوا ٢ حركات»,
 * two new rows where he had asked for one to be fixed.
 */
public final class RecordFixTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static final String LAST = "«٥٠ مواصلات» و«٢٠ أكل»";

    public static void main(String[] a) {
        // --- the defect itself: a correction is never a record
        ok("«لأ، ١٥ مش ٥٠» makes no record at all", Records.parse("لأ، ١٥ مش ٥٠") == null);
        ok("and neither does «مش مواصلات، أكل»", Records.parse("مش مواصلات، أكل") == null);
        ok("nor «شيل اللي سجلته»", Records.parse("شيل اللي سجلته") == null);
        ok("and a plain expense is still a record", Records.parse("صرفت ٢٠ جنيه مواصلات") != null);

        // --- the amount: the number in front of «مش» is the one he wants
        RecordFix.Out amt = RecordFix.read("لأ، ١٥ مش ٥٠", LAST);
        ok("«لأ، ١٥ مش ٥٠» changes the amount", RecordFix.AMOUNT.equals(amt.kind));
        ok("to fifteen pounds, not fifty: " + amt.piastres, amt.piastres == 1500);
        ok("and without the «لأ» it reads the same", RecordFix.read("١٥ مش ٥٠", LAST).piastres == 1500);

        // --- the name: the break he dictated separates the wrong name from the right one
        RecordFix.Out what = RecordFix.read("مش مواصلات، أكل", LAST);
        ok("«مش مواصلات، أكل» changes the name", RecordFix.WHAT.equals(what.kind));
        ok("to «أكل», not to the two names run together: «" + what.category + "»", "اكل".equals(what.category));

        // --- the day
        RecordFix.Out when = RecordFix.read("امبارح مش النهاردة", LAST);
        ok("«امبارح مش النهاردة» changes the day", RecordFix.WHEN.equals(when.kind));
        ok("to «امبارح»: «" + when.when + "»", "امبارح".equals(when.when));

        // --- take it away
        ok("«شيل اللي سجلته» takes the last record away", RecordFix.REMOVE.equals(RecordFix.read("شيل اللي سجلته", LAST).kind));
        ok("«امسح آخر واحد» too", RecordFix.REMOVE.equals(RecordFix.read("امسح آخر واحد", LAST).kind));
        ok("«شيل الشنطة» is not about a record", RecordFix.NONE.equals(RecordFix.read("شيل الشنطة", LAST).kind));

        // --- when it cannot tell what he is fixing: one question, naming the last two records
        RecordFix.Out unsure = RecordFix.read("لأ", LAST);
        ok("«لأ» alone asks what to correct", RecordFix.UNSURE.equals(unsure.kind));
        ok("and the question names the last two records: «" + unsure.question + "»",
                unsure.question.contains("٥٠ مواصلات") && unsure.question.contains("٢٠ أكل"));
        ok("it is one question, not a list", unsure.question.indexOf('؟') == unsure.question.lastIndexOf('؟'));
        ok("«مش عارف» is him not knowing, so the app asks", RecordFix.UNSURE.equals(RecordFix.read("مش عارف", LAST).kind));
        ok("and with nothing recorded it still asks something he can answer",
                RecordFix.read("لأ", "").question.length() > 0);

        System.out.println("RecordFixTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
