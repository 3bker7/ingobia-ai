import ai.ingobia.voice.Records;
import ai.ingobia.voice.Signal;

import java.util.ArrayList;
import java.util.List;

/**
 * The money path, on the digits an Egyptian phone actually produces.
 *
 * <p>Two ways it lied about his money before this test existed. The dot in «٢٠.٥٠» was read as punctuation
 * because only Latin digits counted as digits on either side of it, so twenty pounds fifty was recorded as
 * two thousand fifty. And the kind of a record was decided once for the whole sentence, so
 * «فاتورة الكهربا ٣٠٠ ودفعت ٢٠ مواصلات» put the twenty-pound ride in the bill column, while a «و» glued to
 * the front of the number, which is how Arabic writes it, swallowed the rest of the sentence into the first
 * record's name and the second record vanished.
 *
 * <p>The total was the third lie: expenses, bills and installments added into one number, so a bill he had
 * not paid was spoken as money he had spent. What he spent and what he owes are said apart now, with the
 * days they cover.
 */
public class MoneyTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static Records.Plan p(String s) {
        return Records.parse(s);
    }

    static long pia(Records.Plan plan, int i) {
        return plan == null || plan.lines.size() <= i ? -1 : plan.lines.get(i).piastres;
    }

    static String kind(Records.Plan plan, int i) {
        return plan == null || plan.lines.size() <= i ? "?" : plan.lines.get(i).kind;
    }

    static String cat(Records.Plan plan, int i) {
        return plan == null || plan.lines.size() <= i ? "?" : plan.lines.get(i).category;
    }

    static int n(Records.Plan plan) {
        return plan == null ? -1 : plan.lines.size();
    }

    static String row(String kind, long piastres, String cat, long at) {
        return kind + "\t" + piastres + "\t" + cat + "\t\t0\t\t" + at;
    }

    public static void main(String[] a) {
        long day = 86400000L, now = 1765000000000L;

        Records.Plan arabicDot = p("دفعت ٢٠.٥٠ مواصلات");
        System.out.println("      «دفعت ٢٠.٥٠ مواصلات» -> " + pia(arabicDot, 0) + " piastres");
        t(n(arabicDot) == 1 && pia(arabicDot, 0) == 2050, "«٢٠.٥٠» is twenty pounds fifty, not two thousand fifty");

        Records.Plan latinDot = p("دفعت 20.50 مواصلات");
        System.out.println("      «دفعت 20.50 مواصلات» -> " + pia(latinDot, 0) + " piastres");
        t(pia(latinDot, 0) == 2050, "«20.50» still twenty pounds fifty");

        Records.Plan sep = p("دفعت ٢٠٫٥ مواصلات");
        System.out.println("      «دفعت ٢٠٫٥ مواصلات» -> " + pia(sep, 0) + " piastres");
        t(pia(sep, 0) == 2050, "«٢٠٫٥» twenty pounds fifty");

        Records.Plan billFirst = p("فاتورة الكهربا ٣٠٠ ودفعت ٢٠ مواصلات");
        System.out.println("      «فاتورة الكهربا ٣٠٠ ودفعت ٢٠ مواصلات» -> " + n(billFirst) + " lines: "
                + kind(billFirst, 0) + " " + pia(billFirst, 0) + " «" + cat(billFirst, 0) + "», "
                + kind(billFirst, 1) + " " + pia(billFirst, 1) + " «" + cat(billFirst, 1) + "»");
        t(n(billFirst) == 2, "two records out of a sentence with two amounts");
        t("bill".equals(kind(billFirst, 0)) && pia(billFirst, 0) == 30000, "the 300 is the bill");
        t("expense".equals(kind(billFirst, 1)) && pia(billFirst, 1) == 2000, "the 20 ride is an expense, not a bill");

        Records.Plan glued = p("دفعت ٢٠ مواصلات و٣٠٠ فاتورة كهربا");
        System.out.println("      «دفعت ٢٠ مواصلات و٣٠٠ فاتورة كهربا» -> " + n(glued) + " lines: "
                + kind(glued, 0) + " " + pia(glued, 0) + " «" + cat(glued, 0) + "», "
                + kind(glued, 1) + " " + pia(glued, 1) + " «" + cat(glued, 1) + "»");
        t(n(glued) == 2, "the second record survives the glued «و»");
        t(pia(glued, 0) == 2000 && pia(glued, 1) == 30000, "20 and 300, not 20 and nothing");
        t("bill".equals(kind(glued, 1)), "the 300 is a bill");
        t(!cat(glued, 0).contains("٣٠٠") && !cat(glued, 0).contains("300"), "the name does not swallow the next number");

        List<String> rows = new ArrayList<String>();
        rows.add(row("expense", 2000, "مواصلات", now - 3 * day));
        rows.add(row("bill", 30000, "كهربا", now - 2 * day));
        rows.add(row("installment", 50000, "قسط", now));
        Records.Ledger led = Records.Ledger.of(rows);
        String said = led.say();
        System.out.println("      ledger say() -> " + said);
        System.out.println("      spent=" + led.spent() + " owed=" + led.owed() + " total=" + led.total());
        t(led.spent() == 2000, "spent is the expense only: 2000");
        t(led.owed() == 80000, "owed is the bill and the installment: 80000");
        t(led.total() == 82000, "the whole sum is still there when something asks for it");
        t(said.contains("٢٠") && !said.contains("٨٢٠"), "the sentence does not speak the sum as money he spent");
        t(said.contains("يوم") || said.contains("أيام"), "the sentence says the days it covers: " + said);

        String billCalc = Signal.intent("فاتورة الكهربا 300 في شهر 12");
        System.out.println("      Signal(«فاتورة الكهربا 300 في شهر 12») -> «" + billCalc + "»");
        t(!"CALC".equals(billCalc), "a bill with «في» in it is a record, not a sum");
        String arabicSum = Signal.intent("احسب ٢٠ في ٣");
        System.out.println("      Signal(«احسب ٢٠ في ٣») -> «" + arabicSum + "»");
        t("CALC".equals(arabicSum), "«احسب ٢٠ في ٣» is a sum with Arabic-Indic digits");

        System.out.println(bad == 0 ? "PASS MoneyTest" : "FAIL MoneyTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
