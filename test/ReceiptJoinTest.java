import ai.ingobia.voice.DigitBind;
import ai.ingobia.voice.PictureRead;

/**
 * Row 89 on a dozen receipts: the two readings agree and the number is taken, or they do not and he is asked.
 *
 * Each case is one line as a receipt prints it - what the Arabic engine made of the number, and what the digit
 * reader made of the same place. The picture, the engine and the net are not here: they need a phone, and the
 * part that decides whether money is touched is the part this test holds. What it proves is the rule, not the
 * readers; the readers are measured by DigitBindTest and DigitLineTest.
 *
 * The second half is the join: an amount is only ever accepted when the text and the digit reader name the same
 * number, and every accepted amount carries the reading that produced it, so a wrong one can be traced.
 */
public class ReceiptJoinTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** One receipt: the engine's word, the digit reader's word, and what the rule must do with them. */
    static void receipt(int n, String engineText, String digitsText, boolean taken, String amount, String source) {
        String engine = DigitBind.amount(engineText);
        String digits = DigitBind.amount(digitsText);
        DigitBind.Read read = DigitBind.judge(engine, digits, engineText);
        String where = "receipt " + n + " («" + engineText + "» / «" + digitsText + "»): ";
        ok(where + "taken is " + taken, read.ok == taken);
        if (taken) {
            ok(where + "the amount is " + amount, amount.equals(read.western));
            ok(where + "and it says both readers produced it", "both".equals(read.source));
            ok(where + "a taken amount has nothing to ask", read.ask.length() == 0);
        } else {
            ok(where + "nothing is taken", read.western.length() == 0);
            ok(where + "and he is asked in words", read.ask.length() > 0);
            if (source != null) ok(where + "the reason is " + source, source.equals(read.source));
        }
    }

    public static void main(String[] a) {
        // ---- twelve receipts -------------------------------------------------------------------------
        receipt(1, "240.50", "240.50", true, "240.50", null);
        receipt(2, "1,240.00", "1240.00", true, "1240.00", null);
        receipt(3, "٢٤٠٫٥٠", "240.50", true, "240.50", null);
        receipt(4, "١٬٢٣٤٫٥", "1234.5", true, "1234.5", null);
        receipt(5, "240.50", "248.50", false, null, "ask-both");
        receipt(6, "240.50", "24.50", false, null, "ask-both");
        receipt(7, "59958", "599.58", false, null, "ask-both");
        receipt(8, "الإجمالي", "240.50", false, null, "ask-digits");
        receipt(9, "240.50", "", false, null, "ask-engine");
        receipt(10, "", "", false, null, "ask-none");
        receipt(11, "240.505", "240.505", false, null, "ask-none");
        receipt(12, "٠٢٤٠", "0240", false, null, "ask-none");

        // a disagreement names both readings, so the question is answerable
        DigitBind.Read clash = DigitBind.judge(DigitBind.amount("240.50"), DigitBind.amount("248.50"), "");
        ok("the question shows the number he read twice", clash.ask.indexOf("240.50") >= 0
                && clash.ask.indexOf("248.50") >= 0);

        // one reader alone never reaches a taken amount, however the caller labels it
        DigitBind.Read alone = DigitBind.digitsOnly("240.50", "240.50");
        ok("a digit reader on its own is not an agreement", !alone.ok && "ask-digits".equals(alone.source));
        ok("and it asks in a sentence", alone.ask.length() > 0);

        // ---- the join: text and digits must name the same number ---------------------------------------
        long now = 1700000000000L;
        String bill = "شركة الكهرباء\nالإجمالي 240.50\nتاريخ 25/12/2026";

        DigitBind.Read both = DigitBind.judge(DigitBind.amount("240.50"), DigitBind.amount("240.50"), "");
        PictureRead.Result joined = PictureRead.readBound(bill, both, now);
        ok("agreement and the same number in the text: the record is offered", joined.ok());
        ok("and it says both readers produced it", "both".equals(joined.read));
        ok("and the amount is the one they agreed on",
                joined.plan != null && joined.plan.lines.size() == 1 && joined.plan.lines.get(0).piastres == 24050L);

        PictureRead.Result disagreed = PictureRead.readBound(bill, clash, now);
        ok("a disagreement offers no record", !disagreed.ok() && disagreed.plan == null);
        ok("it carries his question, not a chosen number", clash.ask.equals(disagreed.reason));
        ok("and the reason it gives is not an amount", disagreed.read.indexOf("240.50") < 0
                || "ask-both".equals(disagreed.read));

        PictureRead.Result single = PictureRead.readBound(bill, alone, now);
        ok("a reading from one reader only offers no record, even when the text agrees with it",
                !single.ok() && single.plan == null);
        ok("it asks instead", single.reason.length() > 0 && alone.ask.equals(single.reason));

        PictureRead.Result textOnly = PictureRead.readBound(bill, null, now);
        ok("with no second reading the text alone still offers the record", textOnly.ok());
        ok("and the record says the engine was the only reading", "engine".equals(textOnly.read));

        PictureRead.Result otherNumber = PictureRead.readBound("شركة الكهرباء\nالإجمالي 300.00", both, now);
        ok("agreement on a number the text did not name is a question, not a record",
                !otherNumber.ok() && PictureRead.ASK_BOUND.equals(otherNumber.reason));

        // ---- traceability ------------------------------------------------------------------------------
        ok("every accepted result names a reading, so a wrong amount has a source",
                joined.read.length() > 0 && textOnly.read.length() > 0);
        ok("and a refused one carries the reason instead",
                disagreed.read.length() > 0 && single.read.length() > 0);

        // the stored plan keeps the reading with it, which is what a later correction can be traced to
        ok("the plan carries the reading, not only the result",
                joined.plan != null && "both".equals(joined.plan.read));
        ok("and a plan from typing or speech says nothing about readers",
                new ai.ingobia.voice.Records.Plan("كلم محمود").read.length() == 0);

        System.out.println("ReceiptJoinTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
