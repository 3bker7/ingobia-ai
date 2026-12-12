import ai.ingobia.voice.RouteSession;
import ai.ingobia.voice.Skel;

import java.util.ArrayList;
import java.util.List;

/**
 * S12: a screen that worked must stop being refused.
 *
 * The failure counter is written against the digest of the screen the model failed on. A success used to clear
 * the digest of the screen in front after the plan had run, which is a different screen, so the counter of the
 * real one survived and the app kept refusing a screen that had already worked twice. That poisons a route
 * corpus: it records failures that are not real.
 */
public class RouteSessionTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** A screen with one control whose label differs, so the two digests differ. */
    static Skel screen(String label, String id) {
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        raws.add(new Skel.Raw("Button", id, 100, 200, 300, 90, true, false, false, label, ""));
        raws.add(new Skel.Raw("Text", "com.example:id/title", 100, 40, 300, 60, false, false, false, label, ""));
        return Skel.of(raws, 1080, 1920, 40);
    }

    public static void main(String[] a) {
        RouteSession.forget();
        Skel start = screen("ابدأ", "com.example:id/ok");
        Skel after = screen("تمام", "com.example:id/done");

        ok("the two screens are different screens", !start.digest().equals(after.digest()));

        // two failures on the start screen: it is refused for this session
        RouteSession.noteFailure("com.example", start);
        RouteSession.noteFailure("com.example", start);
        ok("two failures refuse the screen", RouteSession.refused("com.example", start));

        // a success reported against the wrong screen changes nothing: this is the old behaviour, kept as a
        // test so nobody reintroduces it by passing whatever screen happens to be in front
        RouteSession.noteSuccess("com.example", after);
        ok("clearing the wrong screen does not clear the real one", RouteSession.refused("com.example", start));

        // a success reported against the screen the plan was made for clears it
        RouteSession.noteSuccessDigest("com.example", start.digest());
        ok("a success clears the screen it was made for", !RouteSession.refused("com.example", start));
        ok("and leaves the count at zero", RouteSession.count("com.example", start) == 0);

        // a failure on one app's screen does not touch another app's screen with the same layout
        RouteSession.noteFailure("com.other", start);
        RouteSession.noteFailure("com.other", start);
        ok("another app is counted on its own", RouteSession.refused("com.other", start));
        ok("and the first app is still clear", !RouteSession.refused("com.example", start));

        // an empty digest is never allowed to clear everything
        RouteSession.noteSuccessDigest("com.other", "");
        ok("an empty digest clears nothing", RouteSession.refused("com.other", start));

        RouteSession.forget();
        System.out.println("RouteSessionTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
