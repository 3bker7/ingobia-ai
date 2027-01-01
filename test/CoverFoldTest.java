import ai.ingobia.voice.ArabicText;
import ai.ingobia.voice.Cover;
import ai.ingobia.voice.NameSlot;

/**
 * One fold, not two.
 *
 * <p>main, 25 December: «أي مِرور بيقلّد نص المسار هو مِرور بيكذب. دوّر على أي مكان تاني فيه نسخة مخففة من القراية زي
 * دي وصلّحه». The read folds the letters once, in {@code ArabicText}. The coverage rule kept its own copy of that
 * fold, and the copy was weaker: 17 characters of the Arabic block were folded by the reader and left alone by the
 * copy - the Arabic-Indic digits ٠ to ٩, ٲ, ٳ, and پ چ ڤ ڨ گ.
 *
 * <p>This pins the fact that there is no gap left: every letter and digit of the Arabic block folds the same way in
 * the coverage rule, in the name comparison and in the reader, and the words people actually say with those letters
 * fold to the same word. It does not pin a copy - the copies are gone; {@code Cover.norm} and {@code NameSlot.norm}
 * both ask {@code ArabicText.foldLetters}.
 */
public final class CoverFoldTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // ---- every letter and digit of the Arabic block, inside a word, folds the same in both ----
        int letters = 0;
        for (int cp = 0x0600; cp <= 0x06FF; cp++) {
            char ch = (char) cp;
            if (!Character.isLetterOrDigit(ch)) continue;
            letters++;
            String w = "ال" + ch + "ب";
            ok(ArabicText.normText(w).equals(Cover.norm(w)), "fold of «ال" + ch + "ب» is not the reader's: "
                    + ArabicText.normText(w) + " vs " + Cover.norm(w));
        }
        ok(letters > 100, "the sweep did not reach the Arabic block: " + letters + " letters");

        // ---- the 17 characters the copy used to miss ----
        String[] missed = {"٠", "١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "ٲ", "ٳ", "پ", "چ", "ڤ", "ڨ", "گ"};
        for (String m : missed) {
            ok(!Cover.norm(m).equals(m), "«" + m + "» is left unfolded by the coverage rule");
        }
        ok(Cover.norm("٢").equals("2"), "٢ is not 2 for the coverage rule");
        ok(Cover.norm("گ").equals(Cover.norm("ك")), "گ and ك are not the same letter for the coverage rule");
        ok(Cover.norm("چات").equals(Cover.norm("جات")), "«چات» and «جات» are not the same word");
        ok(Cover.norm("الڤيديو").equals(Cover.norm("الفيديو")), "«الڤيديو» and «الفيديو» are not the same word");

        // ---- the name comparison asks the same fold, and it is the one with the widest reach ----
        int names = 0;
        for (int cp = 0x0600; cp <= 0x06FF; cp++) {
            char ch = (char) cp;
            if (!Character.isLetterOrDigit(ch)) continue;
            names++;
            String w = "ال" + ch + "ب";
            ok(ArabicText.normText(w).equals(NameSlot.fold(w)), "name fold of «ال" + ch + "ب» is not the reader's: "
                    + ArabicText.normText(w) + " vs " + NameSlot.fold(w));
        }
        ok(names > 100, "the name sweep did not reach the Arabic block: " + names + " letters");
        ok(NameSlot.fold("محمد ٢").equals(NameSlot.fold("محمد 2")), "«محمد ٢» and «محمد 2» are not the same name");
        ok(NameSlot.fold("چات").equals(NameSlot.fold("جات")), "«چات» and «جات» are not the same name");
        // A HARAKA IS NOT PART OF THE WORD (1 January, mutation M20): the name comparison has to fold «أَحْمَد» and
        // «احمد» to one word, and the harakat are dropped by the fold's own loop. Removing that loop changed no number
        // anywhere, because every other reader strips the harakat before the name is compared - so the entry measured a
        // fold nothing outside a test ever sees. The rule it holds is the one written here.
        ok(NameSlot.fold("أَحْمَد").equals(NameSlot.fold("احمد")), "«أَحْمَد» and «احمد» are not the same name");
        ok(NameSlot.fold("مُحَمَّد").equals(NameSlot.fold("محمد")), "«مُحَمَّد» and «محمد» are not the same name");
        ok(NameSlot.fold("نَبِّهني ٧ الصبح").equals(NameSlot.fold("نبهني ٧ الصبح")),
                "a sentence with harakat folds to the sentence without them");
        ok(NameSlot.fold("أَحْمَد").indexOf('\u064E') < 0, "and no haraka is left in the folded word");
        // THE ZERO, AND EVERY DIGIT, FOLDS HERE (1 January, mutation M21): the Arabic-Indic zero is written as 0 by the
        // fold and again by Numbers.westernDigits, so changing the fold alone moved no number anywhere - the app stayed
        // right because the second belt caught it, and the catalogue entry measured nothing. westernDigits is not the
        // duplicate to remove: it is what a caller with raw text asks (tools/CalcMeasure hands it arguments straight
        // from the shell). What was missing is this: the fold's own promise, tested where it is made.
        ok(NameSlot.fold("٠").equals("0"), "the Arabic-Indic zero folds to 0");
        ok(NameSlot.fold("١٠").equals("10"), "and a ten is ten: " + NameSlot.fold("١٠"));
        ok(NameSlot.fold("٢٠٣٤").equals("2034"), "a year is a year: " + NameSlot.fold("٢٠٣٤"));
        ok(NameSlot.fold("نبهني ١٠ الصبح").equals("نبهني 10 الصبح"),
                "and inside a sentence: " + NameSlot.fold("نبهني ١٠ الصبح"));
        ok(NameSlot.fold("الڤيديو").equals(NameSlot.fold("الفيديو")), "«الڤيديو» and «الفيديو» are not the same name");
        ok(NameSlot.fold("  محمد   طارق ").equals("محمد طارق"), "the name fold stopped collapsing spaces");

        // ---- what the coverage rule keeps as its own: punctuation and case ----
        ok(Cover.norm("07:00").equals("07:00"), "the coverage rule lost the colon a label is split on");
        ok(Cover.norm("YouTube").equals("youtube"), "the coverage rule stopped lowering the case");

        System.out.println("CoverFoldTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
