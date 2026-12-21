import ai.ingobia.voice.Records;

/**
 * Expense sentences, on the parser the app records with.
 *
 * <p>Main's condition, 21 December: the expenses chat opens only if these read at 80% or more with nothing wrong. The
 * rows here are the shapes that failed: a note verb with an amount («سجل ٤٥ مواصلات» was saved as a note), a note verb
 * with no amount (which must stay a note), several expenses in one breath, and a bill waiting for its number.
 */
public class ExpenseParseTest {

    static int pass = 0, fail = 0;

    static void t(String what, boolean ok) {
        if (ok) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // a note verb with an amount and a word after it is a record, not a note (main, 21 December)
        Records.Plan note = Records.parse("سجل ٤٥ مواصلات");
        t("«سجل ٤٥ مواصلات» is a record, not a note", note != null && note.lines.size() == 1);
        if (note != null && note.lines.size() == 1) {
            t("and it is an expense of 45", "expense".equals(note.lines.get(0).kind) && note.lines.get(0).piastres == 4500);
            t("named مواصلات", note.lines.get(0).category.contains("مواصلات"));
        }
        Records.Plan two = Records.parse("سجل ٢٥ جنيه سجاير");
        t("«سجل ٢٥ جنيه سجاير» is a record too", two != null && two.lines.size() == 1);
        // a note verb with no amount is still a note: nothing to record
        t("«سجل اتصل بالمحاسب» stays a note", Records.parse("سجل اتصل بالمحاسب") == null);
        t("«سجل الملاحظة دي» stays a note", Records.parse("سجل الملاحظة دي") == null);
        // several expenses in one breath
        Records.Plan three = Records.parse("دفعت ٢٠ مواصلات ٢٦ أكل ٤٠ شحن");
        t("three expenses in one breath", three != null && three.lines.size() == 3);
        if (three != null && three.lines.size() == 3) {
            t("20 / 26 / 40", three.lines.get(0).piastres == 2000 && three.lines.get(1).piastres == 2600
                    && three.lines.get(2).piastres == 4000);
        }
        // a bill waiting for its number
        Records.Plan bill = Records.parse("ضيفها فاتورة كهربا");
        t("a bill with no number yet is still a bill", bill != null && bill.lines.size() == 1
                && "bill".equals(bill.lines.get(0).kind));
        // an instalment
        Records.Plan inst = Records.parse("ضيف ١٢٠ جنيه قسط التلاجة");
        t("an instalment is its own kind", inst != null && inst.lines.size() == 1
                && "installment".equals(inst.lines.get(0).kind));
        // a day word travels with the line
        Records.Plan day = Records.parse("دفعت امبارح ٤٠ أكل");
        t("the day he said travels with the record", day != null && day.lines.size() == 1
                && day.lines.get(0).when.contains("امبارح"));
        // the currency is not the name of the bill: the row written on the emulator said «bill 20000 جنيه» and the
        // word he needed to recognise it later, «كهربا», was gone (run 50904064565, 21 December)
        Records.Plan cur = Records.parse("ضيفها فاتورة كهربا ٢٠٠ جنيه");
        t("a bill with a currency still names the bill", cur != null && cur.lines.size() == 1
                && cur.row(0).contains("كهربا") && !cur.row(0).contains("\tجنيه\t"));
        Records.Plan trio = Records.parse("دفعت ٢٠ مواصلات ٢٦ أكل ٤٠ شحن");
        t("and the three expenses are untouched by that rule", trio != null && trio.lines.size() == 3
                && trio.row(0).contains("2000") && trio.row(1).contains("2600") && trio.row(2).contains("4000"));

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
