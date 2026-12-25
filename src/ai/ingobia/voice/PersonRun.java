package ai.ingobia.voice;

import android.content.Context;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * «افتح شات محمود جوه واتساب»: opens the app, walks to search, types the name, and presses his row.
 *
 * <p>Every step is proved before the next one: the app has to be the one in front before anything is pressed or
 * typed, the search screen has to be reached before a name goes into it, and the row is pressed only when the name
 * on the screen is his - one row, never the first of two. Anything that does not happen is said in his words, and
 * the walk stops instead of standing still.
 */
public final class PersonRun {

    static final int WALK_WAIT_S = 40;
    static final int SETTLE_MS = 1600;
    /** The screen needs a moment after the name is typed before the results are there. */
    static final int RESULTS_MS = 1400;

    /** How long the results are waited for: a cap on patience, not a claim that they are there (rule 34). */
    static final long RESULTS_CAP_MS = 5000L;

    private PersonRun() { }

    /** "" when the chat is open, otherwise the sentence to say. Blocks; call it off the main thread. */
    public static String run(Context c, String appName, String person, boolean confirmed) {
        if (c == null || person == null || person.trim().length() == 0) {
            return PersonAsk.stopped(person, appName, "مفيش اسم");
        }
        String name = appName == null ? "" : appName.trim();
        String who = person.trim();
        AppIndex.Hit h = null;
        AppDictionary.Answer known = Apps.resolve(c, name);
        if (known != null && known.opens()) h = AppIndex.hitFor(c, known.key, name);
        if (h == null) h = AppIndex.hitFor(c, name, name);
        if (h == null || h.intent == null) {
            return PersonAsk.stopped(who, name, "مش لاقي البرنامج");
        }
        String pkg = Runner.pkgOf(h.intent);
        final WhatsAppStatusService svc = WhatsAppStatusService.instance();
        try {
            c.startActivity(h.intent);
        } catch (Throwable t) {
            return PersonAsk.stopped(who, name, "مش قادر أفتح «" + name + "»");
        }
        // A CONDITION, NOT A SLEEP (rule 34, main 25 December): the program comes to the front when it comes, and the
        // wait ends at a written cap instead of deciding that 1600 ms was enough
        if (!Wait.until(new Wait.Cond() {
            public boolean holds() { return Launcher.opened(WhatsAppStatusService.lastFrontPkg(), pkg); }
        }, Wait.STEP_MS, Wait.CAP_MS)) {
            return PersonAsk.stopped(who, name, "البرنامج ماجاش في المقدمة");
        }
        if (svc == null) return ProfileTap.needService();

        // 1) the search entry point, the same walk every other place goes through
        String walked = walk(svc, pkg, Dest.SEARCH, who, confirmed);
        if (walked != null && walked.length() > 0) return PersonAsk.stopped(who, name, walked);

        // 2) the name goes into the field that is in front, and only after the app was proved in front
        String typed = svc.typeIntoField(pkg, who);
        if (typed.length() > 0) return PersonAsk.stopped(who, name, typed);
        // THE RESULTS ARE A STATE TOO (rule 34): the rows appear when they appear, so the wait is for rows on the
        // screen, not for a number of milliseconds after typing
        Wait.until(new Wait.Cond() {
            public boolean holds() { return svc.cands() != null && !svc.cands().isEmpty(); }
        }, Wait.STEP_MS, RESULTS_CAP_MS);

        // 3) his row, chosen by the name on the screen - a tie is asked about, never guessed
        Dest.Pick pick = Dest.findNamed(svc.cands(), who);
        if (pick.ambiguous) return PersonAsk.stopped(who, name, Dest.AMBIGUOUS);
        if (!pick.found()) return PersonAsk.notFound(who, name);
        boolean pressed = svc.tapIn(pkg, pick.node.id, "", "");
        if (!pressed) return PersonAsk.stopped(who, name, "مقدرتش أدوس على اسمه");
        return "";
    }

    /** Null when the walk arrived, otherwise the sentence saying why it did not. */
    private static String walk(WhatsAppStatusService svc, String pkg, String dest, String said, boolean confirmed) {
        final CountDownLatch latch = new CountDownLatch(1);
        final boolean[] ok = {false};
        final String[] why = {""};
        svc.walk(pkg, dest, said, confirmed, new WhatsAppStatusService.Callback() {
            public void onStep(String message) { }
            public void onDone(boolean good, String message) {
                ok[0] = good;
                why[0] = message == null ? "" : message;
                latch.countDown();
            }
        });
        try { latch.await(WALK_WAIT_S, TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); return "اتقطعت"; }
        if (ok[0]) return null;
        return why[0].length() > 0 ? why[0] : "مش عارف أوصل للبحث";
    }
}
