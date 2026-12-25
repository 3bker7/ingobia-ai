package ai.ingobia.voice;

import android.content.Context;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * «افتح الملف الشخصي جوه فيسبوك»: opens the app, then presses the profile in it.
 *
 * <p>This is the press, not the explanation. The app is opened, the package in front is checked before anything
 * is pressed, and the walk that presses the profile is the same one that walks a learned route in any app - with
 * its own gate, its own map, and its own sentence when it cannot. When no route is known yet it learns one first,
 * and when it cannot it says where it stopped instead of standing still.
 */
public final class ProfileRun {

    /** How long the walk may take before the request is called stopped. */
    static final int WALK_WAIT_S = 40;
    /** How long the app gets to come to the front before the press is refused. */
    static final int SETTLE_MS = 1600;

    private ProfileRun() { }

    /** "" when the profile was reached, otherwise the sentence to say. Blocks; call it off the main thread. */
    public static String run(Context c, String appName, boolean confirmed) {
        return run(c, appName, Dest.PROFILE, confirmed);
    }

    /** The same for any place inside the app: the profile, the chat list. */
    public static String run(Context c, String appName, String dest, boolean confirmed) {
        if (c == null) return ProfileTap.stopped(appName, "مفيش تطبيق");
        String name = appName == null ? "" : appName.trim();
        if (name.length() == 0) return ProfileTap.needApp();
        AppIndex.Hit h = null;
        AppDictionary.Answer known = Apps.resolve(c, name);
        if (known != null && known.opens()) h = AppIndex.hitFor(c, known.key, name);
        if (h == null) h = AppIndex.hitFor(c, name, name);
        if (h == null || h.intent == null) {
            return "مش لاقي برنامج اسمه «" + name + "» — قولي اسمه زي ما هو على الشاشة";
        }
        String pkg = Runner.pkgOf(h.intent);
        final WhatsAppStatusService svc = WhatsAppStatusService.instance();
        try {
            c.startActivity(h.intent);
        } catch (Throwable t) {
            return "مش قادر أفتح «" + name + "»";
        }
        // the proof first: nothing is pressed in an app that is not the one in front
        // A CONDITION, NOT A SLEEP (rule 34): nothing is pressed in an app that is not in front, and the app waits
        // for it to be in front rather than assuming 1600 ms was enough
        Wait.until(new Wait.Cond() {
            public boolean holds() { return Launcher.opened(WhatsAppStatusService.lastFrontPkg(), pkg); }
        }, Wait.STEP_MS, Wait.CAP_MS);
        String front = WhatsAppStatusService.lastFrontPkg();
        if (!Launcher.opened(front, pkg)) {
            Trail.add(c, "البروفايل: البرنامج ماجاش في المقدمة (" + front + ")");
            return ProfileTap.stopped(name, "البرنامج ماجاش في المقدمة");
        }
        if (svc == null) return ProfileTap.needService();
        // a route it already knows is walked; only with no route at all does it learn one, and it says so
        int state = Routes.state(c, pkg, dest);
        if (!RouteState.usable(state) && WhatsAppStatusService.selfExploreOn(c)) {
            String why = explore(svc, pkg, h.label, dest, c);
            if (why.length() > 0) return ProfileTap.stopped(name, why);
        }
        String walked = walk(svc, pkg, h.label, name, dest, confirmed);
        if (walked.length() == 0) return "";
        if (walked.startsWith("OK:")) return ProfileTap.reachedFor(dest, name, walked.substring(3));
        return ProfileTap.stoppedFor(dest, name, walked);
    }

    /** Learns a way to the profile first; "" when it learned one, otherwise the reason. */
    private static String explore(WhatsAppStatusService svc, String pkg, String label, String dest, Context c) {
        final CountDownLatch latch = new CountDownLatch(1);
        final boolean[] ok = {false};
        final String[] why = {""};
        svc.selfExplore(pkg, label, dest, new WhatsAppStatusService.Callback() {
            public void onStep(String message) { }
            public void onDone(boolean good, String message) { ok[0] = good; why[0] = message == null ? "" : message; latch.countDown(); }
        });
        try { latch.await(WALK_WAIT_S, TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); return "اتقطعت"; }
        if (ok[0]) return "";
        return why[0].length() > 0 ? why[0] : "مش عارف أوصل للملف الشخصي لوحدي";
    }

    /** "OK:<what the walk said>" or the sentence saying why it stopped. */
    private static String walk(WhatsAppStatusService svc, String pkg, String label, String appName, String dest,
                               boolean confirmed) {
        final CountDownLatch latch = new CountDownLatch(1);
        final boolean[] ok = {false};
        final String[] said = {""};
        svc.walk(pkg, dest, Dest.name(dest), confirmed, new WhatsAppStatusService.Callback() {
            public void onStep(String message) { }
            public void onDone(boolean good, String message) { ok[0] = good; said[0] = message == null ? "" : message; latch.countDown(); }
        });
        try { latch.await(WALK_WAIT_S, TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); return "اتقطعت"; }
        if (ok[0]) return "OK:" + said[0];
        return said[0].length() > 0 ? said[0] : "مالقيتوش على الشاشة";
    }
}
