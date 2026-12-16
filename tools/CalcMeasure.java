package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * The calculator family, measured on the answer and not on the route alone.
 *
 * <p>A row is right when the app answers the number the manifest asks for, or - for the muddled rows - when it says it
 * cannot and asks. «عايز اعرف ١٥ في المية من ٤٠٠» going to a web search is a wrong answer even though nothing crashed.
 */
public class CalcMeasure {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        List<String> lines = Files.readAllLines(Paths.get(a.length > 0 ? a[0] : "/downloads/manifest-2b0d3653.tsv"),
                StandardCharsets.UTF_8);
        String[] out = new String[1];
        int right = 0, wrong = 0, asked = 0;
        StringBuilder bad = new StringBuilder();
        for (int i = 1; i < lines.size(); i++) {
            String[] f = lines.get(i).split("\t");
            if (f.length < 6 || !"الحاسبة".equals(f[1])) continue;
            String id = f[0], ref = f[4], expected = f[5];
            String said = Numbers.digits(ref);
            String route = ShippedPath.act(said, true, true, out);
            String ans = Calc.answer(said);
            boolean numeric = expected.length() > 0 && (Character.isDigit(expected.charAt(0)));
            boolean nothing = "NOTHING".equals(route) || "ASK".equals(route) || "CANNOT".equals(route)
                    || route == null || route.length() == 0;
            boolean okRow;
            if (numeric) {
                // the app says the answer in his digits («١٠٠»); the manifest writes it in ours
                okRow = "CALC".equals(route) && sameNumber(ans, expected);
            } else {
                // a muddled row: the right answer is a question or a refusal, never a number
                okRow = nothing || Calc.UNSURE.equals(ans);
            }
            if (okRow) right++;
            else if (!numeric && nothing) asked++;
            else {
                wrong++;
                if (bad.length() < 1200) bad.append("  ").append(id).append(" «").append(ref).append("» route=")
                        .append(route).append(" answer=").append(ans).append(" wanted=").append(expected).append("\n");
            }
        }
        System.out.println("CALC FAMILY: " + right + " right, " + asked + " asked, " + wrong + " wrong");
        if (bad.length() > 0) System.out.println(bad);
    }

    /** Two numbers as text, in either digit set, compared as numbers. */
    static boolean sameNumber(String a, String b) {
        try {
            String x = Numbers.westernDigits(a).replace('٫', '.').replace(",", "").trim();
            String y = Numbers.westernDigits(b).replace('٫', '.').replace(",", "").trim();
            return Math.abs(Double.parseDouble(x) - Double.parseDouble(y)) < 0.0001;
        } catch (Throwable t) {
            return false;
        }
    }
}
