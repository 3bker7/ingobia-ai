import ai.ingobia.voice.ScreenShape;
import ai.ingobia.voice.Skel;

import java.util.ArrayList;
import java.util.List;

/**
 * Row 18: what kind of screen is in front, from its structure alone, with no text read.
 *
 * <p>The rules are the UI ones: a scroller with several similar tappable rows is a feed, something to write in
 * plus something to send with is a composer, more than one field is a form, a few things in the middle with an
 * answer at the bottom is a dialog, a small set of actions around one block is one thing. None of them fitting is
 * an answer too: UNKNOWN, and the app says it does not understand the screen instead of guessing.
 */
public class ScreenShapeTest {

    static int pass = 0, fail = 0;

    static void ok(String label, boolean c) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    static Skel.Raw node(String role, String id, int x, int y, boolean clickable, boolean editable, boolean scrollable) {
        return new Skel.Raw(role, id, x, y, 200, 80, clickable, editable, scrollable, "نص", "");
    }

    static Skel skel(Skel.Raw... raws) {
        List<Skel.Raw> l = new ArrayList<Skel.Raw>();
        for (int i = 0; i < raws.length; i++) l.add(raws[i]);
        return Skel.of(l, 1080, 2000, 40);
    }

    public static void main(String[] a) {
        ok("an empty screen is not understood", ScreenShape.of(null) == ScreenShape.UNKNOWN);
        ok("and neither is a skeleton with nothing in it", ScreenShape.of(skel()) == ScreenShape.UNKNOWN);

        // a feed: a scroller and several similar rows
        Skel feed = skel(node("list", "feed", 0, 200, false, false, true),
                node("button", "row", 0, 300, true, false, false),
                node("button", "row", 0, 420, true, false, false),
                node("button", "row", 0, 540, true, false, false),
                node("button", "row", 0, 660, true, false, false),
                node("button", "row", 0, 780, true, false, false));
        ok("a list of similar tappable rows is a feed", ScreenShape.of(feed) == ScreenShape.FEED);
        ok("and a tap there opens the thing", ScreenShape.tapMeans(ScreenShape.FEED).contains("هفتح"));

        // a composer: somewhere to write, something to send
        Skel composer = skel(node("edit", "input", 0, 1700, false, true, false),
                node("button", "send", 800, 1750, true, false, false));
        ok("a place to write plus a send is a composer", ScreenShape.of(composer) == ScreenShape.COMPOSER);

        // a form: two fields
        Skel form = skel(node("edit", "name", 0, 300, false, true, false),
                node("edit", "phone", 0, 400, false, true, false),
                node("button", "ok", 500, 1800, true, false, false));
        ok("two fields make a form", ScreenShape.of(form) == ScreenShape.FORM);

        // a dialog: a few things in the middle, an answer at the bottom
        Skel dialog = skel(node("text", "title", 200, 800, false, false, false),
                node("text", "body", 200, 900, false, false, false),
                node("button", "ok", 300, 1600, true, false, false));
        ok("a few things in the middle with an answer is a dialog", ScreenShape.of(dialog) == ScreenShape.DIALOG);

        // one thing: a small set of actions, nothing scrolling like a list
        Skel detail = skel(node("text", "title", 0, 200, false, false, false),
                node("text", "body", 0, 400, false, false, false),
                node("button", "call", 0, 1600, true, false, false));
        ok("one block with a couple of actions is one thing", ScreenShape.of(detail) == ScreenShape.DETAIL);

        ok("the name is a word, for the log", "FEED".equals(ScreenShape.name(ScreenShape.FEED)));
        ok("and an unknown shape has no tap meaning", ScreenShape.tapMeans(ScreenShape.UNKNOWN).length() == 0);

        System.out.println("ScreenShapeTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
