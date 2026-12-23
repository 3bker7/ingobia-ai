import ai.ingobia.voice.Records;

/**
 * The day an installment comes down is a day, not money (main, 23 December). Measured on the simulator before this:
 * «عليا قسط ٥٠٠ يوم ٥» became TWO records - an installment of 500 named «يوم», and a five-pound expense he never
 * spent - so the ledger held money that never left and the installment had no name.
 *
 * Numbers from the simulator.
 */
public final class InstallmentDayTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // --- the named installment: one row, the day in it, no phantom expense
        Records.Plan p = Records.parse("قسط التلاجة ٧٥٠ يوم ١٠");
        ok("a named installment is one row: " + (p == null ? -1 : p.lines.size()),
                p != null && p.lines.size() == 1);
        ok("and it is ready to save", p != null && p.savable());
        ok("of seven hundred and fifty", p != null && p.lines.get(0).piastres == 75000);
        ok("named «التلاجة»: «" + (p == null ? "" : p.lines.get(0).category) + "»",
                p != null && "التلاجة".equals(p.lines.get(0).category));
        ok("with the day it comes down: «" + (p == null ? "" : p.lines.get(0).when) + "»",
                p != null && p.lines.get(0).when.contains("١٠"));
        ok("and it is an installment, not an expense", p != null
                && Records.INSTALLMENT.equals(p.lines.get(0).kind));

        // --- the five pounds that never left
        Records.Plan one = Records.parse("عليا قسط ٥٠٠ يوم ٥");
        ok("«عليا قسط ٥٠٠ يوم ٥» makes no five-pound expense: " + (one == null ? -1 : one.lines.size()),
                one != null && one.lines.size() == 1);
        ok("the day is kept on the row", one != null && one.lines.get(0).when.contains("٥"));
        ok("and the row is not named after the word «يوم»: «" + (one == null ? "" : one.lines.get(0).category) + "»",
                one != null && !one.lines.get(0).category.contains("يوم"));
        ok("so the app asks what the installment is: «" + (one == null ? "" : one.question()) + "»",
                one != null && one.question().startsWith("قسط إيه"));

        // --- the day is not a second record anywhere
        String[] withDay = {"قسط العربية ١٢٠٠ يوم ٢٠", "عليا قسط ٣٠٠ يوم ١٥", "قسط الموبايل ٤٠٠ يوم ١"};
        for (int i = 0; i < withDay.length; i++) {
            Records.Plan q = Records.parse(withDay[i]);
            ok("«" + withDay[i] + "» is one row", q != null && q.lines.size() == 1);
        }

        // --- and the day never becomes money in the ledger
        java.util.List<String> rows = new java.util.ArrayList<String>();
        rows.add("installment\t75000\tالتلاجة\tيوم ١٠\t0\tقسط التلاجة ٧٥٠ يوم ١٠\t1700000000000");
        Records.Ledger led = Records.Ledger.of(rows);
        ok("the installment is owed, not spent", led.owed() == 75000 && led.spent() == 0);

        System.out.println("InstallmentDayTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
