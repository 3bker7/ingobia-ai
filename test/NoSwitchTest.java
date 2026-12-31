import ai.ingobia.voice.NoSwitch;

/**
 * Something he asked to switch off that has no switch: refused, and the thing named (main, 31 December).
 *
 * <p>Why this test exists: 74 rows of the 816 asked «مفهمتش» about nouns the phone has no switch for, and a question
 * about a thing that does not exist is a dead end. The refusal must name the thing - main's rule - so every word in
 * the table is checked here for the name inside the line, not only for a non-empty answer.
 */
public class NoSwitchTest {

    static int pass = 0, fail = 0;

    static void check(String what, boolean ok) {
        if (ok) { pass++; } else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] args) {
        // every hard word: refused, named, and the sentence says there is no switch for it
        for (String[] row : NoSwitch.HARD) {
            String said = "اطفي ال " + row[0];
            String line = NoSwitch.answer(said);
            check("hard «" + said + "» has a line", line.length() > 0);
            check("hard «" + said + "» names " + row[1], line.indexOf(row[1]) >= 0);
            check("hard «" + said + "» refuses", line.indexOf("مابقدرش") >= 0);
            check("hard «" + said + "» says why", line.indexOf("مفيش مفتاح") >= 0);
        }
        // every program: refused, named, and the sentence says a program is not a switch
        for (String[] row : NoSwitch.PROGRAM) {
            String said = "اطفي " + row[0];
            String line = NoSwitch.answer(said);
            check("program «" + said + "» has a line", line.length() > 0);
            check("program «" + said + "» names " + row[1], line.indexOf(row[1]) >= 0);
            check("program «" + said + "» says it is a program", line.indexOf("تطبيق مش مفتاح") >= 0);
        }
        // the turn-off verb is what makes it a switch: «شغل الكاميرا» is the camera he wants opened
        check("«شغل الكاميرا» is not a refusal", NoSwitch.answer("شغل الكاميرا").length() == 0);
        check("«افتح الالعاب» is not a refusal", NoSwitch.answer("افتح الالعاب").length() == 0);
        // a thing that has a screen is Setting's business, not a refusal
        check("«اطفي النغمة» is not a refusal", NoSwitch.answer("اطفي النغمة").length() == 0);
        check("«اطفي الاضاءة» is not a refusal", NoSwitch.answer("اطفي الاضاءة").length() == 0);
        // a Latin word is a whole word: «ship» is not «ip», and «shipping» is not «ip»
        check("«اطفي ال ship» is not a refusal", NoSwitch.answer("اطفي ال ship").length() == 0);
        check("«اطفي ال shipping» is not a refusal", NoSwitch.answer("اطفي ال shipping").length() == 0);
        check("«اطفي ال vpn» is a refusal", NoSwitch.answer("اطفي ال vpn").length() > 0);
        // the verb he said comes back in the refusal (main, 31 December)
        check("«قفل التسجيل الصوتي» is refused with his verb",
                NoSwitch.answer("قفل التسجيل الصوتي").indexOf("أقفل") > 0);
        check("«قفل التسجيل الصوتي» names the thing",
                NoSwitch.answer("قفل التسجيل الصوتي").indexOf("التسجيل الصوتي") >= 0);
        check("«اطفي الكاميرا» keeps the switching verb",
                NoSwitch.answer("اطفي الكاميرا").indexOf("أطفي") > 0);
        // the app's verb fixing shaves the last letter of the last word: «التسجيل الصوتي» reaches the parser as
        // «التسجيل الصوت», and the row the set expects refused must still be refused, with the name
        check("«قفل التسجيل الصوت» is still refused", NoSwitch.answer("قفل التسجيل الصوت").length() > 0);
        check("«قفل التسجيل الصوت» names the thing",
                NoSwitch.answer("قفل التسجيل الصوت").indexOf("التسجيل الصوتي") >= 0);
        // a sentence with no turn-off verb is not one of these at all
        check("«ال vpn ايه» is not a refusal", NoSwitch.answer("ال vpn ايه").length() == 0);
        System.out.println("NoSwitchTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
