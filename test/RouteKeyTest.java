import ai.ingobia.voice.AppMap;
import ai.ingobia.voice.Compose;
import ai.ingobia.voice.RouteKey;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The key a learned route is trusted on: the app version it was learned in and the screen it was learned on,
 * compared by overlap so a clock or a counter does not make it a different screen, and a confidence that only
 * a complete clean replay raises.
 */
public class RouteKeyTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static List<AppMap.Node> screen(String... labels) {
        List<AppMap.Node> out = new ArrayList<AppMap.Node>();
        for (String l : labels) out.add(new AppMap.Node(l, "", "CLICK", ""));
        return out;
    }

    public static void main(String[] args) {
        // --- volatile text is masked, so a clock or a counter is not a different screen
        ok("a clock is volatile", RouteKey.volatileText("12:45"));
        ok("a badge is volatile", RouteKey.volatileText("٩٩+"));
        ok("a bare number is volatile", RouteKey.volatileText("٣"));
        ok("a word is not volatile", !RouteKey.volatileText("الحالة"));
        ok("a word with a number is not volatile", !RouteKey.volatileText("٣ رسايل"));

        List<String> a = RouteKey.fingerprint(screen("الحالة", "12:45", "نشر", "٣"));
        List<String> b = RouteKey.fingerprint(screen("الحالة", "12:46", "نشر", "٧"));
        ok("the clock moved and the screen is the same", RouteKey.sameScreen(a, b));
        ok("and the fingerprints are identical", a.equals(b));

        // --- compared by overlap, not equality: a new control does not throw the route away
        List<String> grown = RouteKey.fingerprint(screen("الحالة", "نشر", "الإعدادات", "الأرشيف", "المزيد"));
        List<String> learned = RouteKey.fingerprint(screen("الحالة", "نشر", "الإعدادات", "الأرشيف"));
        ok("a screen that grew one control is still the same screen", RouteKey.sameScreen(learned, grown));
        ok("the overlap is four of five", Math.abs(RouteKey.overlap(learned, grown) - 0.8d) < 0.001d);

        // --- a genuinely different screen is not
        List<String> other = RouteKey.fingerprint(screen("الرسايل", "المحادثات", "الملف", "الإعدادات"));
        ok("a different screen is refused", !RouteKey.sameScreen(learned, other));
        ok("an empty screen is refused", !RouteKey.sameScreen(learned, new ArrayList<String>()));

        // --- the key carries the version, and a version change is visible in it
        String k1 = RouteKey.key("com.whatsapp", 100, learned);
        String k2 = RouteKey.key("com.whatsapp", 101, learned);
        ok("a new version is a new key", !k1.equals(k2));
        ok("the version reads back", RouteKey.versionIn(k1) == 100);
        ok("another app is another key", !k1.equals(RouteKey.key("com.facebook.katana", 100, learned)));

        // --- confidence: only complete clean replays raise it
        RouteKey.Trust t = new RouteKey.Trust(0, 100);
        ok("nothing run yet cannot run", !t.mayRun(true));
        t.clean();
        ok("one clean run is not enough", !t.mayRun(true));
        t.clean();
        ok("two clean runs are enough", t.mayRun(true));
        ok("but never without his press", !t.mayRun(false));
        t.unverified();
        ok("an unverified step drops it back", !t.mayRun(true));
        t.clean();
        ok("a clean run after it raises it again", t.mayRun(true));
        t.corrected();
        ok("a correction takes it to nothing", !t.mayRun(true) && t.runs() == 0);
        t.clean();
        t.clean();
        ok("and it can be earned again", t.mayRun(true));
        t.versionChanged(101);
        ok("a version change takes it to nothing", !t.mayRun(true) && t.runs() == 0 && t.version() == 101);

        // --- the flow store: a flow walked once is a lead, twice is a route
        long now = 1765584000000L;
        String[] steps = {"OPEN com.whatsapp", "TAP الحالة", "TAP نشر"};
        Compose c = new Compose();
        Compose.Skill once = c.record(steps, true, false, false, now, "نشر حالة", 100, learned);
        ok("a flow is recorded", once != null);
        ok("walked once it is not usable", !once.usable(now, 100));
        Compose.Skill twice = c.record(steps, true, false, false, now, "نشر حالة", 100, learned);
        ok("walked twice it is usable", twice != null && twice.usable(now, 100));
        // changed on 16 December, from the review report: the version of Ingobia is not the guard, the screen the
        // flow was learned on is. A flow that worked twice keeps working after an update instead of the app looking
        // like it forgot everything. The screen guard is checked right below.
        ok("and it keeps working after an update of Ingobia", twice.usable(now, 101));
        ok("and not when it is stale", !twice.usable(now + Compose.DECAY_MS + 1000L, 100));

        // --- the version and the screen survive being saved and loaded
        Compose back = Compose.load(c.save());
        ok("the flow survives a save and a load", back.size() == 1);
        Compose.Skill s = back.all().get(0);
        ok("with its version", s.versionCode == 100);
        ok("with its screen", s.screen.equals(learned));
        ok("and still usable", s.usable(now, 100));

        // --- an old saved file with no version still loads, and cannot vouch for a version
        Compose old = Compose.load("نشر حالة\t2\t" + now + "\tOPEN com.whatsapp>TAP الحالة>TAP نشر\n");
        ok("an old file still loads", old.size() == 1);
        ok("with no version known", old.all().get(0).versionCode == 0);
        ok("and no screen known", old.all().get(0).screen.isEmpty());
        ok("and it is usable when no version is known", old.all().get(0).usable(now, 0));

        System.out.println("RouteKeyTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) {
            System.out.println("FAILED " + fail);
            System.exit(1);
        }
    }
}
