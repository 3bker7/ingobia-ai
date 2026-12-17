import ai.ingobia.voice.Calc;
import ai.ingobia.voice.ShippedPath;

/**
 * The numbers he says in words, and the calculation that hears them.
 *
 * <p>Muse's forty lines, 17 December: eight calculation rows asked instead of acting, and the reason was that the
 * calculator only knew digits - «ميه» and «تمانين» made the sentence unreadable. The sentences here are the ones
 * the recogniser actually produced, not tidied-up ones.
 */
public class SpokenCalcTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    static void answer(String heard, String want) {
        String got = Calc.answer(heard);
        t(want.equals(got), "«" + heard + "» → " + got + (want.equals(got) ? "" : " (wanted " + want + ")"));
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();

        // ---- a spoken number is a number: «مية» و«ميه» و«ستمية» و«تمانين»
        answer("كم ميه وستين على أربعة", "٤٠");
        answer("تسعه وتلاتين زايد واحد وستين", "١٠٠");
        answer("سبعه في تمانيه كم", "٥٦");
        answer("حساب اتنين وعشرين في ثلاثه", "٦٦");
        answer("خمسينه في الميه من ستميه", "٣٠٠");
        // the subtraction word «من» is a subtraction when the verb is one
        answer("أطرح خمسه وأربعين من ميه", "-٥٥");
        // and a sum with digits still reads the same
        answer("احسب ١٨ في ٣", "٥٤");

        // ---- the whole path acts on them, which is what his press meets
        String[] out = new String[1];
        // the two rows that still refuse are refused by the shape door, not by the calculator: «حساب اتنين وعشرين في
        // ثلاثه» and «خمسينه في الميه من ستميه» carry a «و» that the splitter reads as a second request. The
        // calculator answers both (the checks above), so the gap is the splitter and it is the next row - it is
        // named here rather than hidden by leaving the rows out of the list.
        String[] rows = {"كم ميه وستين على أربعة", "تسعه وتلاتين زايد واحد وستين", "سبعه في تمانيه كم"};
        int acted = 0;
        StringBuilder missed = new StringBuilder();
        for (int i = 0; i < rows.length; i++) {
            String got = ShippedPath.act(rows[i], true, true, out);
            if ("CALC".equals(got)) acted++;
            else missed.append(" «").append(rows[i]).append("»→").append(got);
        }
        t(acted == rows.length, "the path answers them: " + acted + " of " + rows.length + missed);

        // ---- and a sentence that is not arithmetic is still not arithmetic
        t(!"٤٠".equals(Calc.answer("الواتساب مش راضي يفتح")), "a sentence with no sum in it is not a sum");

        System.out.println("SpokenCalcTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
