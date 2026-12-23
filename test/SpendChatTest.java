import ai.ingobia.voice.Records;
import ai.ingobia.voice.SpendChat;

/**
 * The chat that understands what he spent: his own sentences, the question when something is missing, and
 * «سجلت» never said before the row is written.
 */
public final class SpendChatTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // --- his exact sentence: three expenses in one breath, digits as digits
        SpendChat.Turn t = SpendChat.turn("انا دفعت 20 مواصلات 26 أكل 40 شحن", "");
        ok("three records from one sentence: " + (t.plan == null ? -1 : t.plan.lines.size()),
                t.plan != null && t.plan.lines.size() == 3);
        ok("and it is ready to save", t.saves());
        ok("it is not waiting for him", !t.asking);
        ok("the three amounts are the three he said", t.plan != null
                && t.plan.lines.get(0).piastres == 2000 && t.plan.lines.get(1).piastres == 2600
                && t.plan.lines.get(2).piastres == 4000);
        ok("every one is an expense, not a bill", t.plan != null
                && Records.EXPENSE.equals(t.plan.lines.get(0).kind)
                && Records.EXPENSE.equals(t.plan.lines.get(1).kind)
                && Records.EXPENSE.equals(t.plan.lines.get(2).kind));

        // --- the same in his Arabic digits
        SpendChat.Turn words = SpendChat.turn("انا دفعت ٢٠ مواصلات ٢٦ أكل ٤٠ شحن", "");
        ok("the Arabic digits give the same three records",
                words.plan != null && words.plan.lines.size() == 3 && words.saves());

        // --- «ضيفها فاتورة كهربا» is a bill with no number: the chat asks for the number, it does not guess
        SpendChat.Turn bill = SpendChat.turn("ضيفها فاتورة كهربا", "");
        ok("a bill without a number is not saved", !bill.saves());
        ok("and the chat asks for the number, naming the thing: " + bill.reply,
                bill.asking && bill.reply.indexOf("كهربا") >= 0 && bill.reply.indexOf("بكام") >= 0);

        // --- with the number it saves, and it is a bill, not an expense
        SpendChat.Turn bill2 = SpendChat.turn("ضيف فاتورة الكهربا 300", "");
        ok("a bill with a number is saved", bill2.saves());
        ok("and it is a bill", bill2.plan != null && Records.BILL.equals(bill2.plan.lines.get(0).kind));
        ok("with the name it was given", bill2.plan != null && bill2.plan.lines.get(0).category.length() > 0);

        // --- an amount with no name asks what it was for
        SpendChat.Turn unnamed = SpendChat.turn("دفعت 50", "");
        ok("an amount with no name is not saved", unnamed.plan == null || !unnamed.saves());
        // the question names the amount he said and what it was for (main, 23 December: one specific question,
        // not «مش فاهم»). It used to be «50 على إيه؟» - a number with no noun - and the amount now comes with
        // «جنيه» and the word «صرفت», so his answer completes a sentence instead of filling a blank.
        ok("and the question asks what it was for: " + unnamed.reply,
                unnamed.reply.indexOf("في إيه") >= 0 || unnamed.reply.indexOf("بكام") >= 0);

        // --- nothing heard, and something that is not money
        ok("nothing heard is said plainly", SpendChat.turn("   ", "").reply.equals(SpendChat.HEARD_NOTHING));
        SpendChat.Turn notMoney = SpendChat.turn("ابعت رسالة لأمي", "");
        ok("a sentence that is not about money says so and asks for the shape",
                notMoney.asking && notMoney.reply.indexOf("مصروف") >= 0);

        // --- reading what is recorded
        SpendChat.Turn read = SpendChat.turn("مصاريفي كام", "صرفت ٢٦ جنيه في أكل");
        ok("asking to see the records reads them, it does not save", read.reading && !read.saves());
        ok("and it says what is recorded", read.reply.indexOf("أكل") >= 0);
        ok("with nothing recorded it says so", SpendChat.turn("مصاريفي كام", "").reply.equals(SpendChat.NOTHING_SAVED));

        // --- «سجلت» only for a real write, and it counts what was written
        ok("one row says one movement", SpendChat.saved(1).indexOf("واحدة") >= 0);
        ok("three rows say three", SpendChat.saved(3).indexOf("٣") >= 0);
        ok("nothing written is not a success", !SpendChat.saved(0).startsWith("سجلت"));
        ok("and it says nothing landed: " + SpendChat.saved(0), SpendChat.saved(0).indexOf("مفيش") >= 0);

        // --- a list is shown before it is written, a single record is not (Ahmed, 16 December)
        SpendChat.Turn list = SpendChat.turn("انا دفعت ٢٠ مواصلات ٢٦ أكل ٤٠ شحن", "");
        ok("three records are previewed first", SpendChat.needsPreview(list.plan));
        ok("and the preview numbers every line: " + list.plan.describe(),
                list.plan.describe().indexOf("1)") >= 0 && list.plan.describe().split("\n").length == 3);
        SpendChat.Turn one = SpendChat.turn("دفعت 20 مواصلات", "");
        ok("one record is written straight away", !SpendChat.needsPreview(one.plan));
        ok("nothing to write means nothing to preview", !SpendChat.needsPreview(null));
        ok("and an empty plan is not a preview either", !SpendChat.needsPreview(new Records.Plan()));

        System.out.println("SpendChatTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
