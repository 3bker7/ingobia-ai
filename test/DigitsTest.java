import ai.ingobia.voice.Digits;
import ai.ingobia.voice.RecordEdit;
import ai.ingobia.voice.Records;

/**
 * One conversion, both directions, and the places that use it: what he types, what he says, and what a bill says.
 *
 * «٢٤٠٫٥٠» and «240.50» are the same amount; every number shown is Western because his keyboard is English; and a
 * numeral that mixes the two sets is refused rather than guessed.
 */
public class DigitsTest {

    static int pass = 0, fail = 0;
    static void ok(String what, boolean b) { if (b) { pass++; return; } fail++; System.out.println("FAIL " + what); }

    public static void main(String[] args) {
        // --- the conversion itself, both ways
        ok("Arabic-Indic to Western", "240.50".equals(Digits.toWestern("٢٤٠٫٥٠")));
        ok("Persian digits too", "1977".equals(Digits.toWestern("۱۹۷۷")));
        ok("the Arabic decimal separator is a point", "0.5".equals(Digits.toWestern("٠٫٥")));
        ok("Western digits are left alone", "240.50".equals(Digits.toWestern("240.50")));
        ok("text around a number is not touched", "دفعت 20 مواصلات".equals(Digits.toWestern("دفعت ٢٠ مواصلات")));
        ok("round trip Western to Arabic-Indic", "٢٤٠٫٥٠".equals(Digits.toIndic("240.50")));
        ok("round trip back", "240.50".equals(Digits.toWestern(Digits.toIndic("240.50"))));
        ok("an empty string is an empty string", "".equals(Digits.toWestern(null)));

        // --- a mixed numeral is refused, not guessed
        ok("٢4 is ambiguous", Digits.ambiguous("٢4"));
        ok("2٤ is ambiguous", Digits.ambiguous("2٤"));
        ok("٢٤٠ is not ambiguous", !Digits.ambiguous("٢٤٠"));
        ok("240 is not ambiguous", !Digits.ambiguous("240"));
        ok("two separate numbers in different sets are not one ambiguous numeral",
                !Digits.ambiguous("٢٤٠ و 240"));
        ok("an ambiguous amount is refused by the parser", Records.amount("٢4٠") == -1);

        // --- the paths that read numbers now take both sets
        ok("typed Arabic-Indic with the Arabic separator", RecordEdit.amount("٢٥٫٥٠") == 2550);
        ok("typed Western", RecordEdit.amount("25.50") == 2550);
        ok("typed Arabic-Indic without a fraction", RecordEdit.amount("٢٤٠") == 24000);
        ok("a spoken amount in Arabic-Indic", Records.amount("٢٤٠٫٥٠") == 24050);
        ok("a spoken amount in Western", Records.amount("240.50") == 24050);
        Records.Plan p = Records.parse("دفعت ٢٤٠٫٥٠ كهربا");
        ok("a sentence in Arabic-Indic digits becomes the same record",
                p != null && !p.empty() && p.lines.get(0).piastres == 24050);
        Records.Plan w = Records.parse("دفعت 240.50 كهربا");
        ok("and the Western sentence gives the same number",
                w != null && !w.empty() && w.lines.get(0).piastres == p.lines.get(0).piastres);

        System.out.println("DigitsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
