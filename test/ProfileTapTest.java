import ai.ingobia.voice.Action;
import ai.ingobia.voice.ProfileTap;
import java.util.ArrayList;
import java.util.List;

/**
 * The profile is one visit: open the app, then press the profile in that app's own words.
 */
public final class ProfileTapTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Action open(String target) { return new Action(Action.OPEN, target, new ArrayList<String>()); }

    public static void main(String[] a) {
        // --- which label to press, per app
        ok("facebook and its lite build call it «الملف الشخصي»",
                ProfileTap.label("com.facebook.lite").equals("الملف الشخصي")
                        && ProfileTap.label("com.facebook.katana").equals("الملف الشخصي"));
        ok("instagram too", ProfileTap.label("com.instagram.android").equals("الملف الشخصي"));
        ok("an app nobody mapped still gets a label to look for",
                ProfileTap.label("com.example.unknown").length() > 0);

        // --- the two steps are one visit
        List<Action> steps = new ArrayList<Action>();
        steps.add(open("فيسبوك لايت"));
        steps.add(open("الصفحة الشخصية"));
        ok("an open followed by the profile is one visit", ProfileTap.followsOpen(steps, 1));
        ok("the first step is not the profile", !ProfileTap.followsOpen(steps, 0));
        List<Action> twoApps = new ArrayList<Action>();
        twoApps.add(open("واتساب"));
        twoApps.add(open("فيسبوك لايت"));
        ok("two apps are two apps, not a profile", !ProfileTap.followsOpen(twoApps, 1));
        ok("nothing at all is not a profile", !ProfileTap.followsOpen(null, 0));

        // --- the line he reads before it happens
        ok("the line names the place and the app: " + ProfileTap.line("فيسبوك لايت"),
                ProfileTap.line("فيسبوك لايت").indexOf("الملف الشخصي") >= 0
                        && ProfileTap.line("فيسبوك لايت").indexOf("فيسبوك لايت") >= 0);
        ok("with no app it still says what it will do", ProfileTap.line("").indexOf("الملف الشخصي") >= 0);
        ok("and with no app open it says which step is first", ProfileTap.needApp().indexOf("افتح البرنامج") >= 0);

        System.out.println("ProfileTapTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
