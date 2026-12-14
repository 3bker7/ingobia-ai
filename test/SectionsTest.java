import ai.ingobia.voice.Records;
import ai.ingobia.voice.Sections2;

import java.util.ArrayList;
import java.util.List;

/**
 * «عالم إنجوبيا» shows sections, and a section shows its own rows.
 *
 * <p>He asked for two places: «ادخل» for what he controls, «عالم إنجوبيا» for the sections. A section that shows
 * the wrong rows is worse than a section that shows nothing, because the heading is a promise about what is
 * under it - «فواتيري» with a taxi ride in it teaches him the heading means nothing.
 *
 * <p>Three rules are checked here: a row lands in the section its kind names, a section name that is not one of
 * the sections shows nothing rather than everything, and an empty section says so in its own words.
 */
public class SectionsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    /** A stored row, in the shape the store writes. */
    static Records.Line row(String kind, long piastres, String cat, String source, long at) {
        String line = kind + "\t" + piastres + "\t" + cat + "\t\t0\t" + source + "\t" + at;
        return new Records.Line(kind, piastres, cat, "", false, at, line);
    }

    public static void main(String[] a) {
        List<Records.Line> all = new ArrayList<Records.Line>();
        all.add(row(Records.EXPENSE, 2000, "مواصلات", "دفعت ٢٠ مواصلات", 1000L));
        all.add(row(Records.BILL, 30000, "كهربا", "فاتورة الكهربا ٣٠٠", 2000L));
        all.add(row(Records.INSTALLMENT, 50000, "العربية", "قسط العربية ٥٠٠", 3000L));
        all.add(row(Records.EXPENSE, 4600, "أكل", "دفعت ٤٦ أكل", 4000L));

        t(Sections2.ALL.length == 3, "three sections, and no third place invented");
        t("محفظتي".equals(Sections2.ALL[0].key), "money first: that is what he opens it for");

        List<Records.Line> wallet = Sections2.filter(all, "محفظتي");
        List<Records.Line> bills = Sections2.filter(all, "فواتيري");
        List<Records.Line> installments = Sections2.filter(all, "أقساطي");
        t(wallet.size() == 2, "محفظتي holds the two expenses: " + wallet.size());
        t(bills.size() == 1 && bills.get(0).piastres == 30000, "فواتيري holds the bill and nothing else");
        t(installments.size() == 1 && installments.get(0).piastres == 50000, "أقساطي holds the installment");
        t(!bills.contains(wallet.get(0)), "a taxi ride is never in فواتيري");

        t(Sections2.filter(all, "فواتير").isEmpty(), "a name that is not a section shows nothing, not everything");
        t(Sections2.filter(all, "").isEmpty(), "and an empty name shows nothing either");
        t(Sections2.filter(null, "محفظتي").isEmpty(), "no rows, no crash");

        t(Sections2.empty("فواتيري").contains("فواتيري"), "an empty section says its own name: " + Sections2.empty("فواتيري"));
        t(!Sections2.empty("فواتيري").contains("ملاحظات"), "and does not say something else");

        // a row written before the section column existed still lands in the right place
        String oldLine = "bill\t30000\tكهربا\t\t0\tفاتورة الكهربا ٣٠٠";
        List<Records.Line> old = new ArrayList<Records.Line>();
        old.add(new Records.Line(Records.BILL, 30000, "كهربا", "", false, 0L, oldLine));
        t(Sections2.filter(old, "فواتيري").size() == 1, "an old bill with no section column is still a bill");

        System.out.println(bad == 0 ? "PASS SectionsTest" : "FAIL SectionsTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
