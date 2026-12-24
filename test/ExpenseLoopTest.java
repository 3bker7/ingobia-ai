import ai.ingobia.voice.RecordFile;
import ai.ingobia.voice.RecordRow;
import ai.ingobia.voice.SpendChat;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The whole loop on the simulator, in the order main asked for it (23 December): he says a record, he corrects it,
 * he corrects it again, he removes it - and the ROW IN THE STORE changes each time, not just the sentence.
 *
 * <p>The store here is a real file written the way the app writes it, so a correction that only changed a sentence
 * in memory would leave the file untouched and fail this test.
 *
 * <p>Numbers from the simulator: the sentences are the app's own reading, and no finger touched a phone.
 */
public final class ExpenseLoopTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static List<String> rows(File f) {
        List<String> r = RecordFile.lines(f);
        return r == null ? new ArrayList<String>() : r;
    }

    public static void main(String[] a) throws Exception {
        File f = new File(System.getProperty("java.io.tmpdir"), "expense-loop-" + System.nanoTime() + ".tsv");

        // --- 1. he says a record
        SpendChat.Turn t = SpendChat.turn("صرفت ٥٠ مواصلات", "", 1000L);
        ok("he says a record and it is ready: «" + t.reply + "»", t.saves());
        List<String> rows = rows(f);
        rows.add(t.plan.row(0) + "\t" + 1000L);
        ok("the store took the row", RecordFile.rewrite(f, rows));
        ok("and the store holds one row", rows(f).size() == 1);
        ok("of fifty pounds", RecordRow.parse(rows(f).get(0)).piastres == 5000);

        // --- 2. «لأ، ١٥ مش ٥٠»: the same row changes, and no second row appears
        SpendChat.Fix one = SpendChat.fix("لأ، ١٥ مش ٥٠", rows(f));
        ok("the correction is read", one != null && one.ok);
        ok("and the store changed", RecordFile.replace(f, one.oldLine, one.newLine));
        List<String> afterOne = rows(f);
        ok("still one row, not two: " + afterOne.size(), afterOne.size() == 1);
        ok("at fifteen pounds", RecordRow.parse(afterOne.get(0)).piastres == 1500);
        ok("and he hears it with the row named: «" + one.reply + "»",
                one.reply.equals("ظبطتها: ١٥ جنيه مواصلات."));

        // --- 3. «مش مواصلات، أكل»: the same row again, the name this time
        SpendChat.Fix two = SpendChat.fix("مش مواصلات، أكل", rows(f));
        ok("the second correction is read", two != null && two.ok);
        ok("and it aims at the row the first one left", two.oldLine.equals(afterOne.get(0)));
        ok("the store changed again", RecordFile.replace(f, two.oldLine, two.newLine));
        List<String> afterTwo = rows(f);
        ok("still one row", afterTwo.size() == 1);
        RecordRow now = RecordRow.parse(afterTwo.get(0));
        ok("with both corrections on it: " + now.piastres + " " + now.category,
                now.piastres == 1500 && "اكل".equals(now.category));
        ok("and he hears both: «" + two.reply + "»", two.reply.equals("ظبطتها: ١٥ جنيه اكل."));

        // --- 4. «شيل اللي سجلته»: the row goes, and only that row
        SpendChat.Fix three = SpendChat.fix("شيل اللي سجلته", rows(f));
        ok("the removal is read", three != null && three.ok && three.newLine == null);
        ok("and the store changed", RecordFile.drop(f, three.oldLine));
        ok("with nothing left: " + rows(f).size(), rows(f).size() == 0);
        ok("and he hears what went: «" + three.reply + "»", three.reply.equals("شلت آخر واحد: ١٥ جنيه اكل."));

        // --- 5. two records: the correction lands on the newest, the earlier one is untouched
        List<String> two1 = new ArrayList<String>();
        two1.add(SpendChat.turn("صرفت ٢٠ أكل", "", 2000L).plan.row(0) + "\t" + 2000L);
        two1.add(SpendChat.turn("صرفت ٥٠ مواصلات", "", 2001L).plan.row(0) + "\t" + 2001L);
        RecordFile.rewrite(f, two1);
        SpendChat.Fix four = SpendChat.fix("لأ، ١٥ مش ٥٠", rows(f));
        RecordFile.replace(f, four.oldLine, four.newLine);
        List<String> both = rows(f);
        ok("two rows stay two rows", both.size() == 2);
        ok("the newest is fifteen now", RecordRow.parse(both.get(1)).piastres == 1500);
        ok("and the one before it is still twenty: " + RecordRow.parse(both.get(0)).piastres,
                RecordRow.parse(both.get(0)).piastres == 2000);

        // --- 6. a correction when nothing is stored writes nothing and says so
        RecordFile.rewrite(f, new ArrayList<String>());
        SpendChat.Fix none = SpendChat.fix("لأ، ١٥ مش ٥٠", rows(f));
        ok("with nothing stored nothing is claimed: «" + (none == null ? "" : none.reply) + "»",
                none != null && !none.ok && none.reply.contains("مفيش حركة"));
        ok("and the store is still empty", rows(f).size() == 0);

        // ---- one movement, one row (main, 24 December): the sentence and the moment decide, not the sum ----
        long t0 = 1000000L;
        SpendChat.forget();
        SpendChat.Turn first = SpendChat.turn("صرفت ٢٠ مواصلات", "", t0);
        ok("the first sentence saves", first.saves());
        SpendChat.saved("صرفت ٢٠ مواصلات", first.plan, t0);
        SpendChat.Turn same = SpendChat.turn("صرفت ٢٠ مواصلات", "", t0 + 30000L);
        ok("the same sentence thirty seconds later writes nothing: " + same.reply,
                !same.saves() && same.reply.indexOf("قبل كده") >= 0);
        SpendChat.Turn later = SpendChat.turn("صرفت ٢٠ مواصلات", "", t0 + 3L * 60L * 60L * 1000L);
        ok("the same sentence three hours later is a new expense", later.saves());
        SpendChat.forget();
        SpendChat.Turn a1 = SpendChat.turn("صرفت ٢٠ مواصلات", "", t0);
        SpendChat.saved("صرفت ٢٠ مواصلات", a1.plan, t0);
        SpendChat.Turn a2 = SpendChat.turn("دفعت ٢٠ مواصلات النهاردة", "", t0 + 20000L);
        ok("the same amount in another sentence is a second expense", a2.saves());
        // and his «أيوه» twice on one offer: the second press has nothing left to write
        final java.util.List<String> once = new java.util.ArrayList<String>();
        ai.ingobia.voice.Records.Store store = new ai.ingobia.voice.Records.Store() {
            public boolean write(String row) { once.add(row); return true; }
        };
        ai.ingobia.voice.Records.Press press = new ai.ingobia.voice.Records.Press();
        ai.ingobia.voice.Records.Plan plan = ai.ingobia.voice.Records.parse("صرفت ٢٠ مواصلات");
        press.run(plan, "screen-9", store, t0);
        String twice = press.run(plan, "screen-9", store, t0);
        ok("«أيوه» twice on the same offer writes one row: " + once.size() + " / " + twice,
                once.size() == 1 && twice.indexOf("قبل كده") >= 0);
        f.delete();
        System.out.println("ExpenseLoopTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
