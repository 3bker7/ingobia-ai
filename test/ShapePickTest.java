import ai.ingobia.voice.ShapePick;
import java.io.File;

/**
 * The first morning's one question, held by a test.
 *
 * <p>Main's review, 19 December: the big screen was reached from a grey line inside «ادخل», which is backwards -
 * the man who needs it is the man who will not go into «ادخل». The app asks once, in two big buttons, keeps the
 * answer, and opens that shape from then on. This test holds the words, the two answers, and the wiring that puts
 * the question on the first screen and the way back on both screens.
 */
public final class ShapePickTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static String read(File r, String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(new File(r, path).toPath()),
                    java.nio.charset.Charset.forName("UTF-8"));
        } catch (Exception e) {
            System.out.println("could not read " + path + ": " + e);
            return "";
        }
    }

    static boolean has(File r, String path, String needle) {
        return read(r, path).indexOf(needle) >= 0;
    }

    public static void main(String[] a) {
        // --- nothing chosen yet is not an answer, and an answer this class does not know is no answer either
        ok("nothing stored means he has not been asked", ShapePick.of(null).length() == 0);
        ok("and an empty string is not an answer", ShapePick.of("  ").length() == 0);
        ok("and a word this class does not know is not an answer", ShapePick.of("big").length() == 0);
        ok("so the app asks again instead of guessing a shape", !ShapePick.asked("big"));
        ok("the big shape is kept as it is stored", ShapePick.ELDER.equals(ShapePick.of("elder")));
        ok("and it is read even with a space around it", ShapePick.ELDER.equals(ShapePick.of(" elder ")));
        ok("the ordinary shape is kept too", ShapePick.NORMAL.equals(ShapePick.of("normal")));

        // --- the answer decides which screen opens, and only the big answer opens the big screen
        ok("an unanswered app is asked", !ShapePick.asked(""));
        ok("both answers count as answered", ShapePick.asked(ShapePick.ELDER) && ShapePick.asked(ShapePick.NORMAL));
        ok("only the big answer opens the simple screen", ShapePick.elder(ShapePick.ELDER));
        ok("the ordinary answer does not", !ShapePick.elder(ShapePick.NORMAL));
        ok("and neither does nothing", !ShapePick.elder(""));

        // --- the two buttons: the big one first, both readable, both different
        String[] two = ShapePick.choices();
        ok("there are two answers, not three: " + two.length, two.length == 2);
        ok("the big shape is the first button, because it is the one that must be found", ShapePick.BIG.equals(two[0]));
        ok("the ordinary shape is the second", ShapePick.PLAIN.equals(two[1]));
        ok("they are not the same words", !two[0].equals(two[1]));
        ok("the big button says what it gives: a big screen and one button",
                ShapePick.BIG.indexOf("شاشة كبيرة") >= 0 && ShapePick.BIG.indexOf("زرار") >= 0);

        // --- a press is read back to the shape it means
        ok("pressing the big button means the big shape", ShapePick.ELDER.equals(ShapePick.pick(ShapePick.BIG)));
        ok("pressing the ordinary button means the ordinary shape", ShapePick.NORMAL.equals(ShapePick.pick(ShapePick.PLAIN)));
        ok("a press on something else means nothing", ShapePick.pick("حاجة تانية").length() == 0);

        // --- the question is a question, in his words, with no technical word in it
        ok("the question is asked, not told: it ends with a question mark", ShapePick.ASK.endsWith("؟"));
        ok("and it has no Latin letters in it", !ShapePick.ASK.matches(".*[A-Za-z].*"));
        ok("the words of both buttons have no Latin letters either",
                !ShapePick.BIG.matches(".*[A-Za-z].*") && !ShapePick.PLAIN.matches(".*[A-Za-z].*"));

        // --- two ways back, one on each screen, and neither is the other
        ok("the first screen has a way to the simple shape", ShapePick.HOME_LINE.length() > 0);
        ok("the simple screen has a way out of it", ShapePick.BACK.length() > 0);
        ok("they are two different lines, because they are two different moves",
                !ShapePick.HOME_LINE.equals(ShapePick.BACK));
        ok("the way out is not one of the two answers, or the screen would read as the question",
                !ShapePick.BACK.equals(ShapePick.BIG) && !ShapePick.BACK.equals(ShapePick.PLAIN));

        // --- the wiring: the question is on the first screen, and both screens can undo the choice
        File r = root();
        ok("the first screen asks, once", has(r, "src/ai/ingobia/voice/Home.java", "ShapeScreen.askIfNew(this)"));
        ok("the first screen opens the shape he chose", has(r, "src/ai/ingobia/voice/Home.java", "ShapeScreen.shouldOpenElder(this)"));
        ok("the first screen draws the way back to the simple shape",
                has(r, "src/ai/ingobia/voice/Home.java", "ShapePick.HOME_LINE"));
        ok("and pressing it opens the simple screen",
                has(r, "src/ai/ingobia/voice/Home.java", "startActivity(ElderActivity.intent(Home.this))"));
        ok("the simple screen draws the way out of it", has(r, "src/ai/ingobia/voice/ElderActivity.java", "ShapePick.BACK"));
        ok("and pressing it stores the ordinary shape",
                has(r, "src/ai/ingobia/voice/ElderActivity.java", "ShapeScreen.remember(ElderActivity.this, ShapePick.NORMAL)"));
        ok("the question screen draws both answers from this one place",
                has(r, "src/ai/ingobia/voice/ShapeScreen.java", "ShapePick.choices()"));
        ok("and keeps the answer", has(r, "src/ai/ingobia/voice/ShapeScreen.java", "remember(this, shape)"));
        ok("in the app own preferences, under one word", has(r, "src/ai/ingobia/voice/ShapeScreen.java", "putString(KEY, shape)"));
        ok("the third route inside «ادخل» is still there", has(r, "src/ai/ingobia/voice/EnterScreen.java", "EnterPlan.ELDER_LINE"));

        // --- the question speaks alone: on the first open two lines were spoken at once and one cut the other
        ok("the first screen holds its own line while the question is up",
                has(r, "src/ai/ingobia/voice/Home.java", "holdSpeech = !measured && !ShapePick.asked(ShapeScreen.saved(this))"));
        ok("and the pack line goes through the hold, not straight to the voice",
                has(r, "src/ai/ingobia/voice/Home.java", "sayOrHold(\"الحزمة مية وأربعة ميجا، مرة واحدة بس\")"));
        ok("and it is said once, when he has answered",
                has(r, "src/ai/ingobia/voice/Home.java", "if (holdSpeech && ShapePick.asked(ShapeScreen.saved(this)))"));

        // --- the question screen is closed to other apps: nothing outside chooses his shape for him
        String man = read(r, "AndroidManifest.xml");
        int at = man.indexOf(".ShapeScreen");
        ok("the question screen is in the manifest", at > 0);
        int end = at > 0 ? man.indexOf("/>", at) : 0;
        ok("and it is closed to other apps", end > at && man.substring(at, end).indexOf("exported=\"false\"") > 0);

        System.out.println("ShapePickTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
