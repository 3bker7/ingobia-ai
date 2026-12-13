import ai.ingobia.voice.BillText;
import ai.ingobia.voice.Records;

/**
 * The text half of a bill photo: what the paper says, turned into a record.
 *
 * The OCR engine is a separate decision and is not installed; this is what happens to the text once anything has
 * read it. The rules are the recording engine's: the amount is the printed total, never an invented one, and a
 * paper with no total says the amount is still missing instead of guessing.
 */
public class BillTextTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static final long NOW = 1765584000000L;

    static final String ELECTRIC =
            "شركة شمال الدلتا لتوزيع الكهرباء\n"
            + "فاتورة استهلاك كهرباء\n"
            + "رقم المشترك 12345678901\n"
            + "تاريخ الاستحقاق 2026/12/25\n"
            + "الإجمالي المستحق 240.50 جنيه\n";

    public static void main(String[] args) {
        Records.Plan p = BillText.plan(ELECTRIC, NOW);
        ok("a bill's text makes one record", p != null && p.lines.size() == 1);
        Records.Line l = p == null || p.lines.isEmpty() ? null : p.lines.get(0);
        ok("it is a bill", l != null && l.kind.equals("BILL"));
        ok("with the printed total, to the piastre", l != null && l.piastres == 24050);
        ok("called what he calls it", l != null && l.category.equals("كهربا"));
        ok("with the due date the paper prints", l != null && l.when.equals("٢٥/١٢"));
        ok("and the text it was read from is kept", p != null && p.source.indexOf("الكهرباء") > 0);
        ok("so the plan can be saved", p != null && p.savable());

        Records.Plan ar = BillText.plan("فاتورة غاز\nالإجمالي ٨٧٫٥٠ جنيه\n", NOW);
        ok("his numerals are read", ar != null && ar.lines.get(0).piastres == 8750);
        ok("and the biller is his word for it", ar != null && ar.lines.get(0).category.equals("غاز"));

        Records.Plan none = BillText.plan("فاتورة مياه\nمن فضلك اقرا العداد\n", NOW);
        ok("a paper with no number has no amount", none != null && none.lines.get(0).piastres == 0);
        ok("and the plan cannot be saved", none != null && !none.savable());
        ok("and it says the amount is still missing", none != null && none.lines.get(0).text().indexOf("المبلغ لسه") >= 0);

        Records.Plan phone = BillText.plan("فاتورة تليفون\nاتصل بنا 01012345678\nتاريخ 2026/12/01\n", NOW);
        ok("a phone number is not the amount", phone != null && phone.lines.get(0).piastres != 1012345678L * 100L);
        ok("and a date is not the amount either", phone != null && phone.lines.get(0).piastres == 0);
        ok("the date is read as the due date", phone != null && phone.lines.get(0).when.equals("١/١٢"));

        Records.Plan other = BillText.plan("نقابة المهندسين\nالإجمالي 500\n", NOW);
        ok("an unknown biller is named from the paper", other != null && other.lines.get(0).category.equals("نقابة المهندسين"));
        ok("with its total", other != null && other.lines.get(0).piastres == 50000);

        ok("empty text is not a record", BillText.plan("", NOW) == null);
        ok("null is not a record", BillText.plan(null, NOW) == null);
        ok("a couple of letters is not a record", BillText.plan("ا", NOW) == null);

        Records.Plan en = BillText.plan("Electricity bill\nTotal 1,240.00 EGP\n", NOW);
        ok("an English total is read", en != null && en.lines.get(0).piastres == 124000);
        ok("and the biller is still his word", en != null && en.lines.get(0).category.equals("كهربا"));

        // --- a date or a long digit run on the total line is not a total
        Records.Plan before = BillText.plan("فاتورة كهربا\nالإجمالي المستحق قبل 25/12/2026\n", NOW);
        ok("a date on the total line is not the amount", before != null && before.lines.get(0).piastres == 0);
        Records.Plan hotline = BillText.plan("للاستفسار 19777 الإجمالي 240.50\n", NOW);
        ok("a hotline number on the total line is not the amount", hotline != null && hotline.lines.get(0).piastres == 24050);
        Records.Plan both = BillText.plan("للاستفسار 19777 الإجمالي\n", NOW);
        ok("and when the line has only those, there is no amount", both != null && both.lines.get(0).piastres == 0);
        Records.Plan comma = BillText.plan("فاتورة كهربا\n1,240.50\n", NOW);
        ok("a comma is a thousands separator, not a lost digit", comma != null && comma.lines.get(0).piastres == 124050);

        System.out.println("BillTextTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
