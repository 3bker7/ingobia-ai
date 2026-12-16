import ai.ingobia.voice.Lead;
import ai.ingobia.voice.ShippedPath;

/**
 * A word in front that carries nothing comes off: «طب كلم ماما» is «كلم ماما».
 *
 * <p>Measured, 16 December: with the filler in front the app did nothing at all for «طب كلم ماما» and «بص افتح واتساب».
 * And the guard matters as much as the strip: «خلاص» on its own is him closing a subject, not a request.
 */
public class LeadTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        t("كلم ماما".equals(Lead.strip("طب كلم ماما")), "«طب» comes off");
        t("افتح واتساب".equals(Lead.strip("بص افتح واتساب")), "«بص» comes off");
        t("ابحث عن ورشة".equals(Lead.strip("خلاص ابحث عن ورشة")), "«خلاص» comes off");
        t("خلاص".equals(Lead.strip("خلاص")), "«خلاص» alone is left alone: he is closing a subject");
        t("كلم ماما".equals(Lead.strip("كلم ماما")), "a sentence with nothing in front is untouched");
        t(Lead.strip("").equals(""), "and nothing stays nothing");

        // and the two sentences that were silent now act
        String[] out = new String[1];
        t("CALL".equals(ShippedPath.act("طب كلم ماما", true, true, out)), "«طب كلم ماما» is a call");
        t("OPEN".equals(ShippedPath.act("بص افتح واتساب", true, true, out)), "«بص افتح واتساب» opens it");
        System.out.println(bad == 0 ? "LEAD: PASS" : "LEAD: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
