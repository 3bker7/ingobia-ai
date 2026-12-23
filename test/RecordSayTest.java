import ai.ingobia.voice.RecordSay;

/**
 * The words the app says while he records a route with his own hand (main, 23 December, five corrections).
 */
public final class RecordSayTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        // 1. the word that ends it is in the first line, or he records forever
        ok(RecordSay.START.indexOf("خلصت") >= 0, "the start names the word that finishes: «" + RecordSay.START + "»");
        ok(RecordSay.oneBreath(RecordSay.START), "and it is one breath");

        // 3. counts in words, no digits and no colon after a number
        String one = RecordSay.step(1, "القصص");
        ok(one.equals("سجلت دوسة واحدة: «القصص». كمّل."), "the first press: «" + one + "»");
        String two = RecordSay.step(2, "عمر");
        ok(two.equals("سجلت الدوسة التانية: «عمر». كمّل."), "the second: «" + two + "»");
        ok(one.indexOf("1") < 0 && two.indexOf("2") < 0, "no digits in either");

        // 2. every third press reminds him how to finish
        String three = RecordSay.step(3, "الرسائل");
        ok(three.indexOf("تلات دوسات") >= 0 && three.indexOf("خلصت") >= 0, "the third reminds him: «" + three + "»");
        ok(RecordSay.step(6, "x").indexOf("ست دوسات") >= 0, "and the sixth too");
        ok(RecordSay.step(4, "x").indexOf("خلصت") < 0, "but not the fourth");

        ok(RecordSay.UNREADABLE.indexOf("كمّل") >= 0, "an unreadable press lets him carry on");
        ok(RecordSay.EMPTY.indexOf("خلصت") >= 0, "even the nothing-yet line names the finish word");

        // 4. the app's name is in the save question, so two apps cannot collide on one name
        String done = RecordSay.doneAsk(4, "الانستجرام", "ستوري", false);
        ok(done.equals("سجلت أربع دوسات في الانستجرام. أحفظهم باسم «ستوري»؟"), "the save question: «" + done + "»");
        ok(done.endsWith("؟") && RecordSay.oneBreath(done), "one question, one breath");

        // the gap is said in the save line, not at the end on its own
        String gap = RecordSay.doneAsk(4, "الانستجرام", "ستوري", true);
        ok(gap.indexOf("خطوة ماعرفتش أسجلها") >= 0 && gap.endsWith("؟"),
                "a gap is admitted before he agrees: «" + gap + "»");
        ok(RecordSay.oneBreath(gap), "and it is still one breath");

        String saved = RecordSay.saved("ستوري", "الانستجرام");
        ok(saved.indexOf("افتح ستوري على الانستجرام") >= 0, "saved names the app too: «" + saved + "»");
        ok(RecordSay.oneBreath(saved), "one breath");

        // 5. an old route with the same name is asked about, never replaced quietly
        String repl = RecordSay.replaceAsk("ستوري", "الانستجرام");
        ok(repl.indexOf("مسار قديم") >= 0 && repl.endsWith("؟"), "replacing asks first: «" + repl + "»");
        ok(RecordSay.oneBreath(repl), "one breath");

        ok(RecordSay.oneBreath(RecordSay.NOT_SAVED), "a refusal says what still stands");

        // 6. LEAVING THE APP AND THE BACK BUTTON (main, 23 December)
        String left = RecordSay.leftApp("الانستجرام");
        ok(left.equals("خرجت من الانستجرام. أحفظ اللي سجلته؟"), "leaving the app asks, and does not save alone: «" + left + "»");
        ok(left.endsWith("؟") && RecordSay.oneBreath(left), "one question, one breath");
        ok(RecordSay.BACK_UNDO.indexOf("الرجوع مش خطوة") >= 0 && RecordSay.BACK_UNDO.indexOf("شيلت آخر دوسة") >= 0,
                "the back button is not a step: it takes the last press off");
        ok(RecordSay.oneBreath(RecordSay.BACK_UNDO) && RecordSay.oneBreath(RecordSay.BACK_EMPTY),
                "both back-button lines are one breath");
        ok(RecordSay.A11Y.indexOf("إمكانية الوصول") >= 0 && RecordSay.A11Y.indexOf("الإعدادات") >= 0,
                "the one settings trip is said in the app's own words: «" + RecordSay.A11Y + "»");

        System.out.println("RecordSayTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
