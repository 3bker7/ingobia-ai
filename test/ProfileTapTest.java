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

        // --- «الملف الشخصي جوه فيسبوك»: the place first, then the app it is inside
        String[] one = ProfileTap.split("الملف الشخصي جوه فيسبوك");
        ok("the place and the app are read apart", one != null && one[0].equals("فيسبوك") && one[1].equals("الملف الشخصي"));
        String[] two = ProfileTap.split("الصفحة الشخصية في فيسبوك لايت");
        ok("a two-word place and a two-word app", two != null && two[0].equals("فيسبوك لايت"));
        String[] three = ProfileTap.split("حسابي جوه انستجرام");
        ok("«حسابي» is the same place", three != null && three[0].equals("انستجرام"));
        ok("a plain app name is not a place", ProfileTap.split("فيسبوك لايت") == null);
        ok("the place alone is not a split", ProfileTap.split("الملف الشخصي") == null);
        ok("nothing at all is not a split", ProfileTap.split(null) == null && ProfileTap.split("  ") == null);

        // --- one visit, not two apps
        List<Action> two2 = new ArrayList<Action>();
        two2.add(open("فيسبوك لايت"));
        two2.add(open("الملف الشخصي"));
        List<Action> merged = ProfileTap.merge(two2);
        ok("open app + profile is one step", merged.size() == 1);
        ok("and the step is the app, carrying the profile",
                merged.get(0).target.equals("فيسبوك لايت") && merged.get(0).arg(0).equals(ai.ingobia.voice.Dest.PROFILE));
        List<Action> keep = new ArrayList<Action>();
        keep.add(open("واتساب"));
        keep.add(open("فيسبوك لايت"));
        ok("two apps stay two apps", ProfileTap.merge(keep).size() == 2);
        List<Action> lone = new ArrayList<Action>();
        lone.add(open("الملف الشخصي"));
        ok("a profile with no app before it stays as it is", ProfileTap.merge(lone).size() == 1);

        // --- the two sentences he hears
        ok("reaching it says the place and the app: " + ProfileTap.reached("فيسبوك لايت", ""),
                ProfileTap.reached("فيسبوك لايت", "").indexOf("الملف الشخصي") >= 0);
        ok("stopping says where it stopped: " + ProfileTap.stopped("فيسبوك لايت", "مالقيتوش"),
                ProfileTap.stopped("فيسبوك لايت", "مالقيتوش").indexOf("وقفت عند") >= 0);
        ok("and a stop with no reason still names the place",
                ProfileTap.stopped("فيسبوك لايت", "").indexOf("مالقيتوش على الشاشة") >= 0);

        // --- the same path for the chat list, and for a place with no app named
        String[] chat = ProfileTap.splitDest("المحادثات جوه فيسبوك");
        ok("the chat list inside an app is read apart",
                chat != null && chat[0].equals("فيسبوك") && chat[1].equals(ai.ingobia.voice.Dest.CHAT));
        String[] chat2 = ProfileTap.splitDest("الشات في انستجرام");
        ok("«الشات» is the same place", chat2 != null && chat2[1].equals(ai.ingobia.voice.Dest.CHAT));
        String[] prof = ProfileTap.splitDest("الملف الشخصي جوه فيسبوك");
        ok("the profile still reads as the profile", prof != null && prof[1].equals(ai.ingobia.voice.Dest.PROFILE));
        ok("a place with no app named is not a split", ProfileTap.splitDest("المحادثات") == null);
        ok("a plain app name is not a place", ProfileTap.splitDest("فيسبوك") == null);
        ok("«الرئيسية» is not a place the app knows", ProfileTap.splitDest("الرئيسية جوه فيسبوك") == null);

        // --- the three sentences, for a place that is not the profile
        ok("the line names the place and the app: " + ProfileTap.planLine(ai.ingobia.voice.Dest.CHAT, "فيسبوك"),
                ProfileTap.planLine(ai.ingobia.voice.Dest.CHAT, "فيسبوك").contains("المحادثات")
                        && ProfileTap.planLine(ai.ingobia.voice.Dest.CHAT, "فيسبوك").contains("فيسبوك"));
        ok("reaching the chat list says so: " + ProfileTap.reachedFor(ai.ingobia.voice.Dest.CHAT, "فيسبوك", ""),
                ProfileTap.reachedFor(ai.ingobia.voice.Dest.CHAT, "فيسبوك", "").contains("المحادثات"));
        ok("stopping says where: " + ProfileTap.stoppedFor(ai.ingobia.voice.Dest.CHAT, "فيسبوك", "مالقيتوش"),
                ProfileTap.stoppedFor(ai.ingobia.voice.Dest.CHAT, "فيسبوك", "مالقيتوش").contains("وقفت عند"));

        System.out.println("ProfileTapTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
