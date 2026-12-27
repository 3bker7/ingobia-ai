import ai.ingobia.voice.EnterPlan;
import java.io.File;
import ai.ingobia.voice.EnginePick;
import java.util.List;

/**
 * «ادخل»: four cards, each saying what is true now and giving one press to do something about it.
 */
public final class EnterPlanTest {

    static int pass = 0, fail = 0;


    static File root7() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static boolean has(File r, String path, String needle) {
        try {
            String t = new String(java.nio.file.Files.readAllBytes(new File(r, path).toPath()),
                    java.nio.charset.Charset.forName("UTF-8"));
            return t.indexOf(needle) >= 0;
        } catch (Exception e) {
            System.out.println("could not read " + path + ": " + e);
            return false;
        }
    }

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        EnterPlan.State s = new EnterPlan.State();
        s.engine = EnginePick.VOSK;
        s.version = "5.71";
        s.lastHeard = "ابعت رسالة لأمي «وصلت البيت»";
        s.packReady = true;
        List<EnterPlan.Card> c = EnterPlan.cards(s);

        ok("four cards, as the design: " + c.size(), c.size() == 4);
        // the elder screen is reached from this screen, and it does not become a fifth card (19 December)
        ok("the elder line names the simple screen", EnterPlan.ELDER_LINE.contains("إنجوبيا بسيطة"));
        ok("and the four cards stay four", c.size() == 4);

        // --- item 7 (19 December): the floor is 48dp and 18sp, and the way back says a word
        ok("the touch floor is 48dp: " + EnterPlan.MIN_TOUCH_DP, EnterPlan.MIN_TOUCH_DP >= 48);
        ok("the words floor is 18sp: " + EnterPlan.MIN_WORDS_SP, EnterPlan.MIN_WORDS_SP >= 18);
        ok("the way back is a word, not a bare arrow: " + EnterPlan.BACK,
                EnterPlan.BACK.length() > 2 && !EnterPlan.BACK.equals("›"));
        File r7 = root7();
        ok("the screen draws a worded back button", has(r7, "src/ai/ingobia/voice/EnterScreen.java", "backButton("));
        ok("and no longer draws the bare arrow", !has(r7, "src/ai/ingobia/voice/EnterScreen.java", "roundButton(\"›\""));
        ok("the screen takes both floors from the plan",
                has(r7, "src/ai/ingobia/voice/EnterScreen.java", "EnterPlan.MIN_TOUCH_DP")
                        && has(r7, "src/ai/ingobia/voice/EnterScreen.java", "EnterPlan.MIN_WORDS_SP"));
        ok("the ear is first", EnterPlan.CAP_EAR.equals(c.get(0).cap));
        ok("then the update", EnterPlan.CAP_UPDATE.equals(c.get(1).cap));
        ok("then what was heard last", EnterPlan.CAP_LAST.equals(c.get(2).cap));
        ok("then the check", EnterPlan.CAP_CHECK.equals(c.get(3).cap));

        ok("the ear says which one is listening", ai.ingobia.voice.Ear.MODE_PACK.equals(c.get(0).value));
        ok("and gives one press to switch it", EnterPlan.ACT_EAR.equals(c.get(0).action));
        ok("the update says the version on the phone: " + c.get(1).value, "الإصدار 5.71".equals(c.get(1).value));
        ok("and gives one press to get the new one", EnterPlan.ACT_UPDATE.equals(c.get(1).action));
        ok("the last words are his own sentence", s.lastHeard.equals(c.get(2).value));
        ok("and one press shows them", EnterPlan.ACT_LAST.equals(c.get(2).action));
        ok("the check says the app is in order when the voice is on the phone",
                EnterPlan.ALL_FINE.equals(c.get(3).value));
        ok("and its press is the quiet way into everything else", EnterPlan.ACT_CHECK.equals(c.get(3).action));

        // --- a missing voice pack is said plainly, not hidden behind "كل حاجة تمام"
        s.packReady = false;
        List<EnterPlan.Card> missing = EnterPlan.cards(s);
        ok("a missing pack is named: " + missing.get(3).value, EnterPlan.PACK_MISSING.equals(missing.get(3).value));
        ok("and it is not the all-fine line", !EnterPlan.ALL_FINE.equals(missing.get(3).value));

        // --- nothing heard yet is said, not left as an empty card
        s.packReady = true;
        s.lastHeard = "";
        List<EnterPlan.Card> empty = EnterPlan.cards(s);
        ok("nothing heard yet is said in words", EnterPlan.NOTHING_HEARD.equals(empty.get(2).value));
        s.lastHeard = "   ";
        ok("and spaces are nothing", EnterPlan.NOTHING_HEARD.equals(EnterPlan.cards(s).get(2).value));

        // --- the three pills are filled and the way into the details is quiet, as the design draws them
        ok("the ear, the update and the last words are filled buttons",
                c.get(0).strong && c.get(1).strong && c.get(2).strong);
        ok("the details one is a quiet arrow", !c.get(3).strong);

        // --- a version we do not know is not shown as a number
        s.version = "";
        ok("no version means no invented number", EnterPlan.cards(s).get(1).value.length() == 0);

        // --- the voice pack: a button while it is missing, and nothing to press once it is on the phone
        ok("no pack means a button that says what it does",
                EnterPlan.PACK_BUTTON.equals(EnterPlan.packButton(false)));
        ok("with the pack there is no button at all: a press that does nothing is a lie",
                EnterPlan.packButton(true).length() == 0);
        ok("the line says the pack is missing", EnterPlan.packLine(false).equals(EnterPlan.PACK_MISSING));
        ok("and says it is there when it is", EnterPlan.packLine(true).equals(EnterPlan.PACK_DONE));
        ok("the size is the real size, in megabytes and what it needs",
                EnterPlan.packSize(32152673L).indexOf("30.7 ميجا") >= 0
                        && EnterPlan.packSize(32152673L).indexOf("إنترنت") >= 0);
        ok("an unknown size says nothing instead of a wrong number", EnterPlan.packSize(0).length() == 0);

        System.out.println("EnterPlanTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
