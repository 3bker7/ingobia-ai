import ai.ingobia.voice.Ladder;

import java.util.ArrayList;
import java.util.List;

/**
 * How a recorded step finds its element again, and when it refuses to press at all.
 *
 * <p>Ahmed and the review, 16 December: viewId → the words on it → its place in the tree → coordinates, and never a
 * press on a path or on coordinates without checking the element is the same kind. Not sure means stop, not guess.
 */
public class LadderTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static Ladder.Node n(String id, String text, String cls, boolean click, boolean edit, int path) {
        return new Ladder.Node(id, text, cls, click, edit, path);
    }

    static List<Ladder.Node> screen(Ladder.Node... ns) {
        List<Ladder.Node> l = new ArrayList<Ladder.Node>();
        for (int i = 0; i < ns.length; i++) l.add(ns[i]);
        return l;
    }

    public static void main(String[] a) {
        Ladder.Want save = new Ladder.Want().viewId("btnSave").text("حفظ").cls("android.widget.Button")
                .clickable(true).path(3).at(0.5, 0.9).orientation("portrait");

        // the id wins, and it is the same kind
        Ladder.Pick p = Ladder.find(save, screen(
                n("edName", "الاسم", "android.widget.EditText", false, true, 1),
                n("btnSave", "حفظ", "android.widget.Button", true, false, 3)));
        t(p.ok() && "viewId".equals(p.how), "found by its id first: " + p);
        t(p.node.viewId.equals("btnSave"), "and it is the right one");

        // the id is gone, the words are there: still found
        Ladder.Pick byText = Ladder.find(save, screen(
                n("btnX", "حفظ", "android.widget.Button", true, false, 7)));
        t(byText.ok() && "نص".equals(byText.how), "found by the words on it when the id changed: " + byText);

        // the words are gone, the place in the tree is there and the kind matches
        Ladder.Want onlyPath = new Ladder.Want().cls("android.widget.Button").clickable(true).path(4);
        Ladder.Pick byPath = Ladder.find(onlyPath, screen(
                n("a", "إلغاء", "android.widget.Button", true, false, 2),
                n("b", "حفظ", "android.widget.Button", true, false, 4)));
        t(byPath.ok() && "ترتيب".equals(byPath.how), "found by its place in the tree: " + byPath);

        // the place in the tree now holds a different kind: refused, not pressed
        Ladder.Pick wrongKind = Ladder.find(onlyPath, screen(
                n("b", "اكتب هنا", "android.widget.EditText", false, true, 4)));
        t(!wrongKind.ok() && wrongKind.why.indexOf("نوعه اتغير") > 0, "a changed kind is refused: " + wrongKind.why);

        // coordinates: the element under them is the same kind, so it is allowed
        Ladder.Want onlyCoords = new Ladder.Want().cls("android.widget.Button").clickable(true).at(0.5, 0.9);
        Ladder.Node under = n("z", "حفظ", "android.widget.Button", true, false, 9);
        under.rx = 0.52; under.ry = 0.91;
        Ladder.Pick byCoords = Ladder.find(onlyCoords, screen(under));
        t(byCoords.ok() && "إحداثيات".equals(byCoords.how), "coordinates are the last rung: " + byCoords);

        // coordinates with nothing under them: never a press on empty space
        Ladder.Pick empty = Ladder.find(onlyCoords, screen(n("z", "حفظ", "android.widget.Button", true, false, 9)));
        t(!empty.ok() && empty.why.indexOf("الفراغ") > 0, "no press on empty space: " + empty.why);

        // a button that became a text field is not pressed
        Ladder.Pick became = Ladder.find(save, screen(n("btnSave", "حفظ", "android.widget.EditText", false, true, 3)));
        t(!became.ok(), "a button that became a field is refused: " + became.why);

        // an empty screen is a refusal with a reason, never a crash
        Ladder.Pick none = Ladder.find(save, screen());
        t(!none.ok() && none.why.indexOf("فاضية") > 0, "an empty screen says so");
        Ladder.Pick nothing = Ladder.find(new Ladder.Want(), screen(n("a", "x", "c", true, false, 0)));
        t(!nothing.ok(), "a step with nothing to look for is refused");
        System.out.println(bad == 0 ? "LADDER: PASS" : "LADDER: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
