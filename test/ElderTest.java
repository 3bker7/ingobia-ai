import ai.ingobia.voice.Elder;

/**
 * The elder screen's promises, held by a test so the design survives when nobody is looking at a picture: one
 * primary control on every screen, a touch target bigger than a fingertip, text big enough to read on a small
 * phone, three steps at most, and the sentence said back word for word before anything runs.
 */
public final class ElderTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] args) {
        Elder e = new Elder();

        // --- the first screen: one button and a line, nothing else
        Elder.Screen home = e.home();
        ok("home is the first screen", home.state == Elder.HOME);
        ok("home has one button", home.buttons() == 1);
        ok("home's button says what it does", home.primary.length() > 0);
        ok("home has a status line", home.line.length() > 0);
        ok("home passes the design rules", Elder.usable(home));

        // --- what he says is repeated back word for word
        Elder.Screen c = e.confirm("كلم محمود");
        ok("confirm repeats his sentence", "كلم محمود".equals(c.line));
        ok("confirm says the same thing aloud", "كلم محمود".equals(c.spoken));
        ok("confirm has exactly two answers", c.buttons() == 2);
        ok("confirm passes the design rules", Elder.usable(c));

        // --- nothing heard is said, not guessed
        Elder.Screen nothing = e.confirm("   ");
        ok("an empty sentence asks again", nothing.state == Elder.HOME);
        ok("and it says it heard nothing", nothing.line.indexOf("ماسمعتش") >= 0);

        // --- a no runs nothing
        Elder.Screen no = e.cancelled();
        ok("cancelling goes home", no.state == Elder.HOME);
        ok("and says nothing was done", no.line.indexOf("ماعملتش") >= 0);
        ok("with one button", no.buttons() == 1);

        // --- the result says what happened, in his words
        Elder.Screen done = e.done("بعتت الرسالة", true);
        ok("the result shows what happened", "بعتت الرسالة".equals(done.line));
        ok("the result is spoken too", "بعتت الرسالة".equals(done.spoken));
        ok("a good result is titled done", "خلصت".equals(done.title));
        ok("the result has one way out", done.buttons() == 1 && "تمام".equals(done.primary));
        ok("the result passes the design rules", Elder.usable(done));
        ok("the result is remembered as good", e.lastGood());

        Elder.Screen bad = e.done("ماعرفتش أفتح البرنامج", false);
        ok("a bad result is titled differently", "ماحصلش".equals(bad.title));
        ok("and it is not remembered as good", !e.lastGood());
        ok("a bad result still passes the design rules", Elder.usable(bad));

        // --- and back to the beginning with nothing left half done
        Elder.Screen back = e.home();
        ok("home again", back.state == Elder.HOME);
        ok("with nothing heard", e.heard().length() == 0);

        // --- the design rules themselves
        ok("a screen with no button is not usable", !Elder.usable(new ScreenNoButton()));
        ok("text under the minimum is refused", !Elder.usable(new ScreenSmallText()));
        ok("a small button is refused", !Elder.usable(new ScreenSmallButton()));
        ok("three steps is the most", Elder.MAX_STEPS == 3);
        ok("the minimum text is readable at arm's length", Elder.MIN_TEXT_SP >= 22);
        ok("the minimum button is bigger than a fingertip", Elder.MIN_BUTTON_DP >= 64);

        // --- listening: one fixed line, and one visible control that only cancels
        Elder.Screen l = e.listening();
        ok("listening is its own state", l.state == Elder.LISTENING);
        ok("listening says it is listening", l.line.length() > 0);
        ok("listening leaves one control on screen", l.buttons() == 1 && "إلغاء".equals(l.primary));
        ok("the cancel does not claim to do anything else", l.secondary.length() == 0);

        // --- heard but unsure is not the same words as heard nothing
        Elder.Screen u = e.unsure();
        ok("unsure has its own words", u.line.indexOf("مش متأكد") >= 0);
        ok("and they are not the words for hearing nothing", u.line.indexOf("ماسمعتش") < 0);
        ok("unsure offers one way to try again", u.buttons() == 1);

        // --- his sentence is kept whole up to what fits on the screen
        Elder e2 = new Elder();
        StringBuilder longOne = new StringBuilder("ابعت رسالة لمحمود ");
        while (longOne.length() <= Elder.SHOWN_CHARS + 10) longOne.append("وقوله ");
        String full = longOne.toString().trim();
        Elder.Screen cut = e2.confirm(full);
        ok("a long sentence is not shortened quietly", cut.note.length() > 0);
        ok("the cut is visible in the line", cut.line.endsWith("…"));
        ok("what is spoken is still the whole sentence", full.equals(cut.spoken));
        ok("and what runs is still the whole sentence", full.equals(new Elder().confirm(full).spoken));
        Elder.Screen fits = new Elder().confirm("كلم محمود");
        ok("a short sentence is shown whole with no note", fits.note.length() == 0);

        // --- a phone with no Arabic voice says so on the screen instead of staying silent
        Elder.Screen voice = new Elder().confirm("كلم محمود");
        Elder.Screen silent = Elder.withVoiceNotice(voice, false, "مفيش صوت عربي");
        ok("a phone with no Arabic voice gets the line", silent.note.indexOf("مفيش صوت عربي") >= 0);
        ok("and keeps his sentence and both answers", "كلم محمود".equals(silent.line) && silent.buttons() == 2);
        ok("a phone with a voice is left alone", Elder.withVoiceNotice(voice, true, "مفيش صوت عربي") == voice);
        ok("the line is still allowed by the design rules", Elder.usable(silent));

        // --- the notification is honest on its own, because a result arrives when he is not looking at the screen
        String withVoice = Elder.noticeLine("بعتت الرسالة", true, "مفيش صوت عربي");
        ok("the notification carries the result", "بعتت الرسالة".equals(withVoice));
        ok("and says nothing about voices when there is one", withVoice.indexOf("مفيش صوت عربي") < 0);
        String withoutVoice = Elder.noticeLine("بعتت الرسالة", false, "مفيش صوت عربي");
        ok("with no Arabic voice it says so in the notification", withoutVoice.indexOf("مفيش صوت عربي") >= 0);
        ok("and still carries the result first", withoutVoice.startsWith("بعتت الرسالة"));
        ok("an empty result with no voice is still a sentence", Elder.noticeLine("", false, "مفيش صوت عربي").length() > 0);

        System.out.println("ElderTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) {
            System.out.println("FAILED " + fail);
            System.exit(1);
        }
    }

    /** A screen that breaks a rule, to prove the rule is checked rather than described. */
    static final class ScreenNoButton extends Elder.Screen {
        ScreenNoButton() { super(Elder.HOME, "t", "l", "", "", "", 26, Elder.MIN_BUTTON_DP); }
    }

    static final class ScreenSmallText extends Elder.Screen {
        ScreenSmallText() { super(Elder.HOME, "t", "l", "b", "", "", 12, Elder.MIN_BUTTON_DP); }
    }

    static final class ScreenSmallButton extends Elder.Screen {
        ScreenSmallButton() { super(Elder.HOME, "t", "l", "b", "", "", 26, 20); }
    }
}
