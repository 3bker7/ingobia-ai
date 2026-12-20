import ai.ingobia.voice.Numbers;

/**
 * The numbers he says, written as digits before anything is compared: «خمسة وعشرون في أربعة» is «25 في 4».
 *
 * <p>Muse's measure of the five families, 16 December: without this layer every number answer looks wrong by thirty to
 * forty points, because the engine writes the number out in words and the reference has it in digits.
 */
public class NumbersTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static void eq(String want, String got, String label) {
        t(want.equals(got), label + (want.equals(got) ? "" : " — want «" + want + "» got «" + got + "»"));
    }

    public static void main(String[] a) {
        // the two writings of the same number compare equal
        t(Numbers.same("خمسة وعشرون في أربعة", "٢٥ في ٤"), "words and digits are the same number");
        t(Numbers.same("احسب ٢٥ في ٤", "احسب 25 في 4"), "Arabic digits and Western digits are the same number");
        eq("احسب 25 في 4", Numbers.digits("احسب ٢٥ في ٤"), "the sentence keeps its words and gets its digits");

        // what Egyptians actually say
        eq("100", Numbers.digits("مية"), "«مية» is a hundred");
        eq("200", Numbers.digits("ميتين"), "«ميتين» is two hundred");
        eq("300", Numbers.digits("تلتمية"), "«تلتمية» is three hundred");
        eq("150", Numbers.digits("مية وخمسين"), "a hundred and fifty");
        // every teen carries its own number (20 December): the list held two spellings of eleven and the number was
        // read off the list's position, so «اتناشر» was thirteen and a reminder for twelve rang at one
        eq("12", Numbers.digits("اتناشر"), "«اتناشر» is twelve");
        eq("11", Numbers.digits("احداشر"), "and «احداشر» is eleven, not twelve");
        eq("13", Numbers.digits("تلتاشر"), "«تلتاشر» is thirteen");
        eq("16", Numbers.digits("ستاشر"), "«ستاشر» is sixteen");
        eq("19", Numbers.digits("تسعتاشر"), "«تسعتاشر» is nineteen");
        eq("25", Numbers.digits("خمسة وعشرون"), "twenty five");
        eq("11", Numbers.digits("حداشر"), "eleven the Egyptian way");
        eq("40", Numbers.digits("اربعين"), "forty");
        eq("1000", Numbers.digits("الف"), "a thousand");
        eq("2000", Numbers.digits("الفين"), "two thousand");
        eq("3000", Numbers.digits("تلات تلاف"), "three thousand");

        // the fractions that change a duration
        eq("0.5", Numbers.digits("نص"), "«نص» is a half");
        eq("0.25", Numbers.digits("ربع"), "a quarter");
        eq("0.75", Numbers.digits("تلات ترباع"), "three quarters");
        eq("-0.25", Numbers.digits("إلا ربع"), "«إلا ربع» is a quarter less");
        eq("2.75", Numbers.digits("تلاتة إلا ربع"), "three less a quarter");

        // a sentence with no numbers is left as it is
        eq("حط موقت", Numbers.digits("حط مؤقت"), "a sentence with no numbers keeps its letters (normalised, nothing added)");
        eq("", Numbers.digits(""), "and nothing stays nothing");

        // the errors Muse named: the verb at the start must not be eaten by the numbers
        t(Numbers.digits("في المية").indexOf("100") >= 0 || Numbers.digits("في المية").indexOf("الميه") >= 0,
                "«في المية» is read as a number, not glued into a word: «" + Numbers.digits("في المية") + "»");
        t(Numbers.digits("حط مؤقت").indexOf("حط") == 0, "the verb at the front survives: «" + Numbers.digits("حط مؤقت") + "»");
        System.out.println(bad == 0 ? "NUMBERS: PASS" : "NUMBERS: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
