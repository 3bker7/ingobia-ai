import ai.ingobia.voice.Calc;

/**
 * The internal calculator, for money first.
 *
 * Money is the reason this exists: binary floating point makes «٠٫١ زايد ٠٫٢» not ٠٫٣, and a total that is
 * off by a fils is the kind of wrong an old man cannot check. Every case here is either a money case or a
 * percentage, and the answer is one short sentence in his digits.
 */
public class CalcTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String said(String s) { return Calc.answer(s); }

    public static void main(String[] a) {
        // ---- money, exactly ----
        ok("a tenth plus two tenths is three tenths", said("٠٫١ زايد ٠٫٢").indexOf("٠٫٣") >= 0);
        ok("and not 0.30000000000000004", said("٠٫١ زايد ٠٫٢").indexOf("0000") < 0);
        ok("nineteen ninety nine times three", said("١٩٫٩٩ في ٣").indexOf("٥٩٫٩٧") >= 0);
        ok("a sum of prices", said("١٢٫٥٠ زايد ٧٫٢٥ زايد ٣").indexOf("٢٢٫٧٥") >= 0);
        ok("a subtraction of money", said("١٠٠ ناقص ٣٧٫٧٥").indexOf("٦٢٫٢٥") >= 0);

        // a letter doubled or dropped in the operator is still the operator: «كام ١٠٠ زاييد ١٠٠» asked «أحسب إيه؟»
        // while «زايد» computed, and «كام ٥٠ زاد ٥٠» the same (found 21 December on the second held-out set)
        ok("«زاييد» with a doubled letter is still plus", said("كام ١٠٠ زاييد ١٠٠").indexOf("٢٠٠") >= 0);
        ok("«زاد» with a letter dropped is still plus", said("كام ٥٠ زاد ٥٠").indexOf("١٠٠") >= 0);
        // one rule instead of two spellings: a word one fault from «زايد» is «زايد», inside a sentence with two
        // numbers. The fourth held-out seed (681 rows, 21 December) had all four faults of the same operator and
        // every one of them said «مش فاهم العملية» with the answer in the sentence.
        ok("«زاايد» with the letter doubled is still plus", said("كام ١٨ زاايد ١٨").indexOf("٣٦") >= 0);
        ok("«زيد» with the letter dropped is still plus", said("كام ١٨ زيد ١٨").indexOf("٣٦") >= 0);
        ok("«زاظيد» with a letter inserted is still plus", said("كام ١٨ زاظيد ١٨").indexOf("٣٦") >= 0);
        ok("«زادي» with two letters swapped is still plus", said("كام ١٨ زادي ١٨").indexOf("٣٦") >= 0);
        // and it does not reach a name: one number in the sentence is not a sum, whatever the name looks like
        ok("a damaged name with one number is not an operation", Calc.value("كلم زايد الساعة ٢") == null);

        // the release gate, 21 December: «زايد» is a name in Egypt, and two numbers and a name must never become a sum
        // 1) the verb beats the operation: a sentence that orders somebody never reaches the calculator
        ok("«ابعت ٢ رسايل لزايد ٣ مرات» is a message, not ٥", Calc.value("ابعت ٢ رسايل لزايد ٣ مرات") == null);
        ok("and it says so instead of answering", Calc.UNSURE.equals(Calc.answer("ابعت ٢ رسايل لزايد ٣ مرات")));
        ok("«كلم زايد ٣ مرات» is not a sum either", Calc.value("كلم زايد ٣ مرات") == null);
        // 2) the name beats the operation: a word the phone's book knows is a person, even one letter from «زايد»
        Calc.people(new Calc.People() {
            public boolean isPerson(String w) { return w.equals("زايد") || w.equals("معاد"); }
        });
        ok("a person's name is not repaired into an operator", Calc.value("ابعت ٢ رسايل لزايد ٣ مرات") == null);
        ok("the name with its «ل» is still the name", Calc.named("لزايد"));
        ok("and the same sentence with the article is the name too", Calc.named("الزايد"));
        ok("a word that is nobody is still an operator when repaired", Calc.value("كام ١٨ زاايد ١٨") != null);
        Calc.people(null);

        // ---- percentages ----
        ok("twenty percent of three hundred", said("٢٠ بالمية من ٣٠٠").indexOf("٦٠") >= 0);
        ok("three hundred plus ten percent", said("٣٠٠ زايد ١٠ بالمية").indexOf("٣٣٠") >= 0);
        ok("two hundred minus fifteen percent", said("٢٠٠ ناقص ١٥ بالمية").indexOf("١٧٠") >= 0);
        ok("a percentage with the Latin sign", said("25% من 400").indexOf("١٠٠") >= 0);

        // ---- the ordinary operations still work ----
        ok("twenty five times four", said("احسب ٢٥ في ٤").indexOf("١٠٠") >= 0);
        ok("parentheses are respected", said("(2 زائد 3) في 4").indexOf("٢٠") >= 0);
        ok("a root", said("جذر ٨١").indexOf("٩") >= 0);
        ok("a square", said("٧ تربيع").indexOf("٤٩") >= 0);
        ok("a division keeps ten places", said("١٠٠ تقسيم ٣").indexOf("٣٣٫٣٣٣٣٣٣٣٣٣٣") >= 0);

        // ---- and it refuses what it cannot do instead of guessing ----
        ok("a sentence that is not arithmetic is refused", Calc.value("اتصل على محمود") == null);
        ok("division by zero is refused", Calc.value("١٠ تقسيم ٠") == null);
        ok("a bare percentage is not an answer", Calc.value("٢٠ بالمية") == null);
        ok("it says it does not understand", Calc.UNSURE.equals(Calc.answer("كام الساعة")));
        ok("an empty sentence is refused", Calc.value("") == null);

        System.out.println("CalcTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
