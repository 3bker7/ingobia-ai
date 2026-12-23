import ai.ingobia.voice.BillPay;
import ai.ingobia.voice.RecordRow;
import ai.ingobia.voice.Records;

import java.util.ArrayList;
import java.util.List;

/**
 * A bill is money he owes; an expense is money that left; «دفعتها» moves the same row from one to the other
 * (main, 23 December). Measured on the simulator before this existed, «دفعتها» answered «مفهمتش إن ده مصروف» - so a
 * bill could be recorded and never paid. Two rows would count the three hundred pounds twice.
 *
 * Numbers from the simulator: the app's own reading, no finger on a phone.
 */
public final class BillPayTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String bill(String name, long piastres, String said) {
        return "bill\t" + piastres + "\t" + name + "\t\t0\t" + said + "\t1700000000000";
    }

    public static void main(String[] a) {
        // --- the bill is owed, not spent
        List<String> rows = new ArrayList<String>();
        rows.add(bill("الكهربا", 30000, "فاتورة الكهربا ٣٠٠"));
        ok("a bill counts as owed, not spent", Records.Ledger.of(rows).owed() == 30000
                && Records.Ledger.of(rows).spent() == 0);

        // --- «دفعتها»: the same row, not a second one
        BillPay.Out paid = BillPay.read("دفعتها", rows);
        ok("«دفعتها» is a payment of the bill", paid.ok && paid.newLine != null);
        ok("and it aims at the stored row", paid.oldLine.equals(rows.get(0)));
        ok("the row is an expense now", RecordRow.parse(paid.newLine) != null
                && Records.EXPENSE.equals(RecordRow.parse(paid.newLine).kind));
        ok("with the same amount and name", RecordRow.parse(paid.newLine).piastres == 30000
                && "الكهربا".equals(RecordRow.parse(paid.newLine).category));
        ok("and he hears it: «" + paid.reply + "»",
                paid.reply.contains("الكهربا") && paid.reply.contains("٣٠٠") && paid.reply.contains("مابقيتش"));

        List<String> after = new ArrayList<String>();
        after.add(paid.newLine);
        ok("one row, not two: " + after.size(), after.size() == 1);
        ok("nothing is owed now", Records.Ledger.of(after).owed() == 0);
        ok("and the three hundred is spent once", Records.Ledger.of(after).spent() == 30000);

        // --- paying again says there is nothing waiting, and changes nothing
        BillPay.Out twice = BillPay.read("دفعتها", after);
        ok("paying it twice changes nothing: «" + twice.reply + "»", !twice.ok && twice.reply.contains("مفيش فاتورة"));

        // --- two bills: the name he said picks one, and the other stays owed
        List<String> two = new ArrayList<String>();
        two.add(bill("الكهربا", 30000, "فاتورة الكهربا ٣٠٠"));
        two.add("installment\t75000\tالتلاجة\t\t0\tقسط التلاجة ٧٥٠\t1700000000001");
        BillPay.Out named = BillPay.read("دفعت الكهربا", two);
        ok("«دفعت الكهربا» picks the electricity", named.ok
                && RecordRow.parse(named.oldLine).category.contains("كهربا"));
        BillPay.Out ask = BillPay.read("دفعتها", two);
        ok("«دفعتها» alone asks which one", !ask.ok && ask.asking);
        ok("and the question names both: «" + ask.reply + "»",
                ask.reply.contains("كهربا") && ask.reply.contains("التلاجة"));
        ok("the two questions are one question", ask.reply.indexOf('؟') == ask.reply.lastIndexOf('؟'));

        // --- a name that is not owed anything
        ok("a bill that is not there changes nothing",
                !BillPay.read("دفعت الميه", two).ok && BillPay.read("دفعت الميه", two).reply.contains("مفيش فاتورة"));

        // --- an amount with «دفعت» is an expense, and the record parser owns it
        ok("«دفعت ٥٠ مواصلات» is not a bill payment", !BillPay.isPay("دفعت ٥٠ مواصلات"));
        ok("and neither is «صرفت ٢٠ أكل»", !BillPay.isPay("صرفت ٢٠ أكل"));
        ok("while «دفعتها» is", BillPay.isPay("دفعتها"));
        ok("and «دفعت الفاتورة» is", BillPay.isPay("دفعت الفاتورة"));
        ok("and «سددت القسط» is", BillPay.isPay("سددت القسط"));

        // --- the installment: paying it is the same move
        BillPay.Out inst = BillPay.read("دفعت القسط", two);
        ok("«دفعت القسط» pays the installment", inst.ok
                && RecordRow.parse(inst.newLine).piastres == 75000);
        ok("and the electricity is still owed: " + Records.Ledger.of(two).owed(), Records.Ledger.of(two).owed() == 105000);

        System.out.println("BillPayTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
