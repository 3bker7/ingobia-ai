import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Utilities;

/**
 * The order the app actually runs, on the sentences the rules are about.
 *
 * <p>Ahmed's rule, 15 December: a number measured on a function alone has no value. Two of the day's five rules were
 * true on the function and absent here, because the parser answered first - a reminder that mentions sending became a
 * send, and «شوف» never reached the route. So this runs the parser, the corrector, the model and the route in the
 * shipped order, and every intent rule from now on has to pass it before it counts as done.
 */
public class EndToEndTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");

        String[][] rows = {
                // a reminder with nothing to fire at asks: «بكرة» with no hour, an event the app cannot
                // watch, and no time at all. These three used to be expected to reach REMIND because the
                // harness returned the frame without asking the assistant, which the app never did
                // (measured 15 December, when the frame went through Assist on the path)
                {"فكرني لما أوصل الشغل أكلم المدير", "ASK"},
                {"افتكرني أكلم المدير بكرة", "ASK"},
                {"نبهني أكلم المدير الصبح", "REMIND"},
                {"فكرني أبعت للمدير الرسالة", "ASK"},
                {"فكرني بكرة الصبح آخد الدوا", "REMIND"},
                {"دوّن عندي إني أكلم المدير بكرة", "NOTE"},
                {"اطفي النور", "TORCH"},
                {"ولع الكشاف", "TORCH"},
                {"اقفل الكشاف", "TORCH"},
                {"شغل النور ده", "TORCH"},
                {"اطفي النور ده", "TORCH"},
                {"اقفل الكشاف ده", "TORCH"},
                {"ولع الكشاف ده", "TORCH"},
                {"torch on", "TORCH"},
                {"شوف الواتساب", "OPEN"},
                {"شوف الواتساب ده", "OPEN"},
                {"شوف أخبار الأهلي", "SEARCH"},
                {"شوف الطقس بكرة", "SEARCH"},
                {"كلم المدير", "CALL"},
                {"اتصل بماما", "CALL"},
                {"ابعت لماما إني جاي", "SEND"},
                {"افتح الواتساب", "OPEN"},
        };
        for (int i = 0; i < rows.length; i++) {
            String said = rows[i][0];
            String want = rows[i][1];
            String[] out = new String[1];
            String acted = ShippedPath.act(said, true, true, out);
            String heard = out[0] == null ? said : out[0];
            t(want.equals(acted), "«" + said + "» -> " + acted + " (want " + want + "), heard «" + heard + "»");
        }

        t(Utilities.capability("اطفي النور").equals("TORCH_OFF"), "«اطفي النور» is off, not on");
        String[] vague = {"اطفي", "اطفي ده"};
        for (int i = 0; i < vague.length; i++) {
            String[] o = new String[1];
            String acted = ShippedPath.act(vague[i], true, true, o);
            t(!"TORCH".equals(acted), "still a question on the path: «" + vague[i] + "» -> " + acted);
        }
        t(Utilities.capability("ولع الكشاف").equals("TORCH_ON"), "«ولع الكشاف» is on, not off");

        String[] out2 = new String[1];
        ShippedPath.act("شوف الطقس بكرة", true, true, out2);
        t("شوف الطقس بكرة".equals(out2[0]), "the sentence itself is what was read: «" + out2[0] + "»");

        System.out.println(bad == 0 ? "PASS EndToEndTest" : "FAIL EndToEndTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
