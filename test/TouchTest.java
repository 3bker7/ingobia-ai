import ai.ingobia.voice.Screen;
import ai.ingobia.voice.Touch;

import java.util.ArrayList;
import java.util.List;

/** The gate every general touch passes, and the sentences it refuses with. */
public class TouchTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Screen.Node node(String id, String text, int x, int y, boolean clickable, boolean editable, boolean password) {
        return new Screen.Node(id, text, "", "android.widget.Button", x, y, x + 100, y + 60,
                clickable, editable, true, true, password);
    }

    static Screen screen(String pkg, long at, Screen.Node... ns) {
        List<Screen.Node> l = new ArrayList<Screen.Node>();
        for (Screen.Node n : ns) l.add(n);
        return Screen.of(pkg, 1080, 1920, at, l, true);
    }

    public static void main(String[] a) {
        Screen.Node send = node("com.whatsapp:id/send", "إرسال", 900, 1700, true, false, false);
        Screen.Node box = node("com.whatsapp:id/entry", "", 100, 1700, true, true, false);
        Screen.Node pwd = node("com.bank:id/password", "", 100, 800, true, true, true);
        Screen s1 = screen("com.whatsapp", 1000, send, box);
        Screen s2 = screen("com.whatsapp", 1200, send, box);

        ok("a settled screen with a confirmed tap passes",
                Touch.decide(Touch.TAP, "com.whatsapp", s1, s2, send, true, true, false) == Touch.OK);
        ok("and says nothing when it passes", Touch.said(Touch.OK).length() == 0);

        ok("another app in front is refused",
                Touch.decide(Touch.TAP, "com.android.chrome", s1, s2, send, true, true, false) == Touch.WRONG_APP);
        ok("an unreadable screen is refused",
                Touch.decide(Touch.TAP, "com.whatsapp", null, s2, send, true, true, false) == Touch.NO_SCREEN);
        ok("a screen with no nodes is refused",
                Touch.decide(Touch.TAP, "com.whatsapp", Screen.empty("com.whatsapp", 1), s2, send, true, true, false)
                        == Touch.NO_SCREEN);

        ok("a missing target is refused",
                Touch.decide(Touch.TAP, "com.whatsapp", s1, s2, null, true, true, false) == Touch.NO_TARGET);
        Screen.Node hidden = new Screen.Node("id", "x", "", "Button", 0, 0, 10, 10, true, false, true, false, false);
        ok("an invisible target is refused",
                Touch.decide(Touch.TAP, "com.whatsapp", s1, s2, hidden, true, true, false) == Touch.NOT_VISIBLE);
        Screen.Node off = new Screen.Node("id", "x", "", "Button", 0, 0, 10, 10, true, false, false, true, false);
        ok("a disabled target is refused",
                Touch.decide(Touch.TAP, "com.whatsapp", s1, s2, off, true, true, false) == Touch.DISABLED);

        Screen moving = screen("com.whatsapp", 1400, send, node("other", "x", 10, 10, true, false, false));
        ok("a screen that changed between reads is refused",
                Touch.decide(Touch.TAP, "com.whatsapp", moving, s2, send, true, true, false) == Touch.MOVING);
        ok("and it says it will wait for it to settle", Touch.said(Touch.MOVING).indexOf("تتحرك") >= 0);

        // the review's finding: with no prior read there is nothing to compare, and an irreversible tap must wait
        // rather than assume the screen stood still (docs/TECH-AUDIT.md, finding 16)
        ok("an irreversible tap with no prior read waits instead of assuming",
                Touch.decide(Touch.TAP, "com.whatsapp", s2, null, send, true, true, false) == Touch.MOVING);
        ok("a reversible one with no prior read is allowed",
                Touch.decide(Touch.TAP, "com.whatsapp", s2, null, send, false, true, false) == Touch.OK);
        ok("a point tap with no prior read and nothing under it waits",
                Touch.decidePoint("com.whatsapp", s2, null, 5, 5, true, true, false) == Touch.MOVING);

        ok("an unconfirmed irreversible tap is refused",
                Touch.decide(Touch.TAP, "com.whatsapp", s1, s2, send, true, false, false) == Touch.NEEDS_CONFIRM);
        ok("a general tap counts as irreversible by default", Touch.irreversible(Touch.TAP)
                && Touch.irreversible(Touch.TAP_POINT) && Touch.irreversible(Touch.LONG_PRESS));
        ok("scrolling and going back are not", !Touch.irreversible(Touch.SCROLL) && !Touch.irreversible(Touch.BACK));

        ok("typing into a field passes when confirmed",
                Touch.decide(Touch.TYPE, "com.whatsapp", s1, s2, box, false, true, false) == Touch.OK);
        ok("typing into a password field is refused",
                Touch.decide(Touch.TYPE, "com.whatsapp", s1, s2, pwd, false, true, false) == Touch.PASSWORD_FIELD);
        ok("typing into a non-field is refused",
                Touch.decide(Touch.TYPE, "com.whatsapp", s1, s2, send, false, true, false) == Touch.NOT_EDITABLE);
        ok("the password refusal says what it is", Touch.said(Touch.PASSWORD_FIELD).indexOf("باسورد") >= 0);

        ok("a money screen refuses every touch",
                Touch.decide(Touch.TAP, "com.whatsapp", s1, s2, send, true, true, true) == Touch.MONEY_SCREEN);
        ok("even going back", Touch.decide(Touch.BACK, "com.whatsapp", s1, s2, null, false, true, true) == Touch.MONEY_SCREEN);

        ok("back is allowed on any readable screen",
                Touch.decide(Touch.BACK, "com.whatsapp", s1, null, null, false, false, false) == Touch.OK);
        ok("opening an app needs no screen at all",
                Touch.decide(Touch.OPEN, "", null, null, null, false, false, false) == Touch.OK);

        ok("a point over a node is gated like a tap on it",
                Touch.decidePoint("com.whatsapp", s1, s2, 950, 1730, true, true, false) == Touch.OK);
        ok("a point over a node without confirmation is refused",
                Touch.decidePoint("com.whatsapp", s1, s2, 950, 1730, true, false, false) == Touch.NEEDS_CONFIRM);
        Screen sparse = Screen.of("com.whatsapp", 1080, 1920, 1, new ArrayList<Screen.Node>(), false);
        ok("a point over nothing on an incomplete read is refused",
                Touch.decidePoint("com.whatsapp", sparse, null, 5, 5, true, true, false) == Touch.NO_SCREEN);

        ok("the description names the target", Touch.describe(Touch.TAP, send, "").indexOf("إرسال") >= 0);
        ok("the description shows the words to be typed",
                Touch.describe(Touch.TYPE, box, "ازيك").indexOf("ازيك") >= 0);

        ok("identical reads are settled", s1.settledWith(s2));
        ok("a changed read is not", !s1.settledWith(moving));
        ok("the smallest node under a point wins", s1.at(950, 1730) != null
                && s1.at(950, 1730).id.endsWith("send"));
        ok("the first editable field is found", s1.firstEditable() != null);
        ok("a node is found by the end of its id", s1.byId("send") != null && s1.byId("entry") != null);
        ok("a node is found by its text", s1.byText("إرسال") != null);

        System.out.println("TouchTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
