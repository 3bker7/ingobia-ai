import ai.ingobia.voice.TextEngine;

/**
 * The app must not change a word he said into a word he did not say.
 *
 * <p>Two defects measured on 13 December 2026, both shipping, both in this class:
 *
 * <p>1. His spelling. The tables are keyed on the normalised form, and the engine used to return the whole
 * sentence in that form as soon as one token moved. So «بكرة» came back «بكره» and «الساعة» came back «الساعه»
 * because something else in the sentence was repaired, and a time he said, «19:54», came back «19 54» because
 * normalisation turns it into two words. A time is data: the app must hand it back as he said it.
 *
 * <p>2. App names. «واتسابو» came back «واتس ابو» because both halves cleared the split floor. An app name, and a
 * token one edit away from one, is not a word to be taken apart.
 *
 * <p>The words that are still wrong are not asserted as correct here: «افتكره» to «افت كره» and «شوفت» to «شوف»
 * are open defects, and a test that accepts them would be worse than no test.
 */
public final class HisSpellingTest {

    private static int passed = 0, failed = 0;

    private static void t(boolean ok, String what) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("BAD  " + what); }
    }

    private static boolean has(String sentence, String word) {
        String[] parts = sentence.split(" ");
        for (String p : parts) if (p.equals(word)) return true;
        return false;
    }

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");

        // 1. his spelling survives a repair that happens next to it
        String s1 = e.correct("هكلم محمود بكرة الساعة 19:54");
        t(has(s1, "بكرة"), "a word he said keeps its own spelling when another token is repaired: «بكرة» in " + s1);
        t(has(s1, "الساعة"), "and so does «الساعة»: " + s1);
        t(has(s1, "19:54"), "and a time he said comes back whole, not as two numbers: " + s1);
        t(!has(s1, "بكره") && !has(s1, "الساعه"), "and none of them comes back in the normalised spelling: " + s1);

        // 2. a sentence that needs no repair is handed back exactly
        String s2 = "صيدلية قريبة وافتح وتساب";
        t(s2.equals(e.correct(s2)), "a sentence with nothing to repair is handed back exactly: " + s2);
        String s3 = "حاجة وتساب";
        t(s3.equals(e.correct(s3)), "and a word with a ة keeps it when nothing moved: " + s3);

        // 3. app names are never taken apart
        String[] apps = {"واتساب", "الواتساب", "فيسبوك", "اليوتيوب", "انستجرام", "واتسابو", "تليجرام"};
        for (String app : apps) {
            String got = e.correct(app);
            t(app.equals(got), "an app name comes through whole: «" + app + "» -> «" + got + "»");
        }
        String s4 = e.correct("ابعتلى واتساب");
        t(has(s4, "واتساب"), "and inside a sentence: " + s4);

        // 4. the words that are still wrong are not quietly blessed here
        String s5 = e.correct("دورلي على صيدلية قريبة");
        t(has(s5, "قريبة"), "the feminine form still survives next to a repair: " + s5);
        String s6 = e.correct("ممكن تقولها اني جاي؟");
        t(s6.equals("ممكن تقولها اني جاي؟"), "and the question mark is still there: " + s6);

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
