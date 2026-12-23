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

        // --- landing it: the row that changes is the row he hears named, and a second correction lands on it
        ai.ingobia.voice.RecordRow row = ai.ingobia.voice.RecordRow.parse(
                "expense\t5000\tمواصلات\t\t0\tصرفت ٥٠ مواصلات\t1700000000000");
        ok("the row reads back", row != null && row.piastres == 5000);
        RecordFix.Landed one = RecordFix.land(row, RecordFix.read("لأ، ١٥ مش ٥٠", LAST));
        ok("the correction lands", one.ok && one.row != null && one.row.piastres == 1500);
        ok("and it says so with the row named: «" + one.said + "»",
                one.said.contains("١٥") && one.said.contains("مواصلات") && one.said.startsWith("ظبطتها"));
        // the second correction goes to the row the first one produced, not back to the fifty
        RecordFix.Landed two = RecordFix.land(one.row, RecordFix.read("مش مواصلات، أكل", LAST));
        ok("a second correction lands on the same row", two.ok && two.row != null && two.row.piastres == 1500
                && "اكل".equals(two.row.category));
        ok("and names both changes: «" + two.said + "»", two.said.contains("١٥") && two.said.contains("اكل"));
        RecordFix.Landed gone = RecordFix.land(two.row, RecordFix.read("شيل اللي سجلته", LAST));
        ok("and it can be taken away: «" + gone.said + "»", gone.ok && gone.row == null
                && gone.said.startsWith("شلت") && gone.said.contains("اكل"));
        ok("nothing to correct is said, not guessed",
                !RecordFix.land(null, RecordFix.read("لأ، ١٥ مش ٥٠", LAST)).ok);
        ok("a day correction lands too",
                RecordFix.land(row, RecordFix.read("امبارح مش النهاردة", LAST)).row.when.equals("امبارح"));

        // --- the live shape: the correction aimed at the newest row of the store, then written over it
        java.util.List<String> rows = new java.util.ArrayList<String>();
        rows.add("expense\t2000\tاكل\t\t0\tصرفت ٢٠ أكل\t1700000000000");
        rows.add("expense\t5000\tمواصلات\t\t0\tصرفت ٥٠ مواصلات\t1700000000001");
        ai.ingobia.voice.SpendChat.Fix f1 = ai.ingobia.voice.SpendChat.fix("لأ، ١٥ مش ٥٠", rows);
        ok("the correction aims at the newest row, not the one before it",
                f1 != null && f1.ok && f1.oldLine.equals(rows.get(1)));
        ok("and the new line is the same row at fifteen", f1 != null && f1.newLine != null
                && ai.ingobia.voice.RecordRow.parse(f1.newLine).piastres == 1500);
        ok("while the row before it is untouched: «" + rows.get(0) + "»",
                ai.ingobia.voice.RecordRow.parse(rows.get(0)).piastres == 2000);
        ok("and the line he hears names the row: «" + (f1 == null ? "" : f1.reply) + "»",
                f1 != null && f1.reply.startsWith("ظبطتها") && f1.reply.contains("مواصلات"));
        // the second correction is aimed at the corrected row, which is now the newest one in the store
        java.util.List<String> after = new java.util.ArrayList<String>(rows);
        after.set(1, f1.newLine);
        ai.ingobia.voice.SpendChat.Fix f2 = ai.ingobia.voice.SpendChat.fix("مش مواصلات، أكل", after);
        ok("a second correction lands on the same row", f2 != null && f2.ok && f2.oldLine.equals(f1.newLine)
                && "اكل".equals(ai.ingobia.voice.RecordRow.parse(f2.newLine).category)
                && ai.ingobia.voice.RecordRow.parse(f2.newLine).piastres == 1500);
        after.set(1, f2.newLine);
        ai.ingobia.voice.SpendChat.Fix f3 = ai.ingobia.voice.SpendChat.fix("شيل اللي سجلته", after);
        ok("and the removal aims at that same row and takes it out",
                f3 != null && f3.ok && f3.newLine == null && f3.oldLine.equals(f2.newLine));
        ok("the row before it is still there", ai.ingobia.voice.RecordRow.parse(rows.get(0)).piastres == 2000);
        // nothing to aim at is said, and the question names the last two records
        ai.ingobia.voice.SpendChat.Fix empty = ai.ingobia.voice.SpendChat.fix("لأ، ١٥ مش ٥٠",
                new java.util.ArrayList<String>());
        ok("with nothing stored it says so instead of writing: «" + (empty == null ? "" : empty.reply) + "»",
                empty != null && !empty.ok && empty.reply.contains("مفيش حركة"));
        ai.ingobia.voice.SpendChat.Fix ask = ai.ingobia.voice.SpendChat.fix("لأ", rows);
        ok("and «لأ» alone asks, naming the last two: «" + (ask == null ? "" : ask.reply) + "»",
                ask != null && !ask.ok && ask.asking && ask.reply.contains("مواصلات") && ask.reply.contains("اكل"));
        ok("a plain expense is not a correction", ai.ingobia.voice.SpendChat.fix("صرفت ٢٠ مواصلات", rows) == null);
        // «لأ» correcting a command belongs to the phrase path, not to the ledger: it must not take a row away
        ok("«لأ، افتح الفيسبوك» is not a record correction",
                ai.ingobia.voice.SpendChat.fix("لأ، افتح الفيسبوك", rows) == null);
        ok("and neither is «لا تكلم محمود»", ai.ingobia.voice.SpendChat.fix("لا تكلم محمود", rows) == null);

        System.out.println("RecordFixTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
