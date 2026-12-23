import ai.ingobia.voice.Records;
import ai.ingobia.voice.SpendChat;

/**
 * The chat asks for exactly what is missing (main, 23 December): «لو المبلغ أو الحاجة مش واضحة يسأل سؤال محدد،
 * مش «مش فاهم»». Before this, «صرفت ٥٠» and «صرفت ٢٠ جنيه امبارح» got «في سطر ناقص — كمّل المبلغ أو اكتب المصروف
 * إيه», a sentence that names nothing he can answer, and «صرفت مواصلات» / «دفعت الكهربا» got no answer at all
 * because a spending sentence with no number produced no plan.
 *
 * The amounts here are the app's own reading of his words, not the phone's.
 */
public final class ExpenseAskTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Records.Plan plan(String s) { return Records.parse(s); }

    public static void main(String[] a) {
        // --- an amount with no thing: the question names the amount he said
        Records.Plan p = plan("صرفت ٥٠");
        ok("«صرفت ٥٠» is a plan waiting for its thing", p != null && !p.empty() && !p.savable());
        ok("and the question asks what it was for: «" + (p == null ? "" : p.question()) + "»",
                p != null && p.question().contains("في إيه") && p.question().contains("٥٠"));

        // --- the thing with no amount: a question, never silence
        Records.Plan q = plan("صرفت مواصلات");
        ok("«صرفت مواصلات» is not null any more", q != null && !q.empty());
        ok("it asks the price of the thing he named: «" + (q == null ? "" : q.question()) + "»",
                q != null && q.question().equals("مواصلات بكام؟"));

        Records.Plan r = plan("دفعت الكهربا");
        ok("«دفعت الكهربا» asks for the amount with the article off: «" + (r == null ? "" : r.question()) + "»",
                r != null && r.question().equals("كهربا بكام؟"));

        // --- a day is not a thing: «امبارح» travelled as the day, so the thing is what is missing
        Records.Plan d = plan("صرفت ٢٠ جنيه امبارح");
        ok("«صرفت ٢٠ جنيه امبارح» keeps the day", d != null && d.lines.size() == 1
                && d.lines.get(0).when.contains("امبارح"));
        ok("and asks what the ٢٠ was for, not for the day it already has: «" + (d == null ? "" : d.question()) + "»",
                d != null && d.question().contains("في إيه"));

        // --- the kind travels with the question: an installment asked about as «صرفت» is the app filing it wrong
        Records.Plan i = plan("عليا قسط ٥٠٠ جنيه الشهر ده");
        ok("the installment question says قسط: «" + (i == null ? "" : i.question()) + "»",
                i != null && i.question().startsWith("قسط إيه"));

        // --- «بـ» on the number: «اشتريت عيش بـ٥ جنيه» was no plan at all
        Records.Plan b = plan("اشتريت عيش بـ٥ جنيه");
        ok("«اشتريت عيش بـ٥ جنيه» is one record", b != null && b.lines.size() == 1 && b.savable());
        ok("of five pounds", b != null && b.lines.size() == 1 && b.lines.get(0).piastres == 500);
        ok("named عيش", b != null && b.lines.size() == 1 && b.lines.get(0).category.contains("عيش"));

        // --- a complete record asks nothing
        Records.Plan f = plan("فاتورة الكهربا ٣٠٠ جنيه");
        ok("a complete bill is savable and asks nothing", f != null && f.savable() && f.question().length() == 0);

        // --- one question, two callers: the chat and the voice turn must not invent different questions
        String viaChat = SpendChat.missing(plan("صرفت ٥٠"));
        ok("the chat asks what the plan asks: «" + viaChat + "»",
                viaChat.equals(plan("صرفت ٥٠").question()));
        ok("the generic line is gone from the named cases", !viaChat.contains("في سطر ناقص"));

        // --- a sentence that is not money is still not a record
        ok("«مصاريفي كام» is a question, not an expense", plan("مصاريفي كام") == null);

        System.out.println("ExpenseAskTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
