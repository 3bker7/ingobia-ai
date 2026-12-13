import ai.ingobia.voice.RouteTree;

/**
 * The route as an action tree with four outcomes, and one mismatch that ends the whole route.
 */
public class RouteTreeTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] args) {
        // --- a recorded line is a chain: first is intermediate, then second-to-last, then last
        RouteTree.Node line = RouteTree.chain(new String[]{"الحالة", "نشر", "إرسال"});
        ok("the chain has three actions", line != null && line.children.size() == 1);
        RouteTree.Walk w = new RouteTree.Walk(line);
        ok("the first match is intermediate", w.choose("الحالة") == RouteTree.MATCHED_MID);
        ok("the second is second-to-last", w.choose("نشر") == RouteTree.MATCHED_SECOND_LAST);
        ok("the third is the last", w.choose("إرسال") == RouteTree.MATCHED_LAST);
        ok("and the route is finished", w.finished() && !w.mayStep());

        // --- a branch: two ways on from the same action, and both are the tree's
        RouteTree.Node root = new RouteTree.Node("الحالة");
        RouteTree.Node quick = new RouteTree.Node("صورة").add(new RouteTree.Node("إرسال"));
        RouteTree.Node text = new RouteTree.Node("نص").add(new RouteTree.Node("إرسال"));
        root.add(quick).add(text);
        RouteTree.Walk b = new RouteTree.Walk(root);
        ok("the first action is intermediate", b.choose("الحالة") == RouteTree.MATCHED_MID);
        ok("the picture branch is second-to-last", b.choose("صورة") == RouteTree.MATCHED_SECOND_LAST);

        // --- one mismatch abandons the whole route, and it cannot be resumed
        RouteTree.Walk bad = new RouteTree.Walk(root);
        bad.choose("الحالة");
        ok("an action that is not a child does not match", bad.choose("الأرشيف") == RouteTree.NO_MATCH);
        ok("and the route is abandoned", bad.abandoned() && !bad.mayStep());
        ok("the next action cannot resume it", bad.choose("صورة") == RouteTree.NO_MATCH);
        ok("and it stays abandoned", bad.abandoned());

        // --- nothing after the last action either
        RouteTree.Walk after = new RouteTree.Walk(line);
        after.choose("الحالة");
        after.choose("نشر");
        after.choose("إرسال");
        ok("a step after the last action is refused", after.choose("أي حاجة") == RouteTree.NO_MATCH);

        // --- a missing tree is a refusal, not a walk with nothing in it
        RouteTree.Walk none = new RouteTree.Walk(null);
        ok("no tree matches nothing", none.choose("الحالة") == RouteTree.NO_MATCH && none.abandoned());

        System.out.println("RouteTreeTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) {
            System.out.println("FAILED " + fail);
            System.exit(1);
        }
    }
}
