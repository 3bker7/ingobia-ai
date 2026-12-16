package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

/**
 * The learning loop's memory on the phone: one book of lessons, in the app's own private preferences,
 * nothing uploaded, wiped by one button.
 *
 * The review runs only when the app is open, the phone is charging and nothing else is happening. It
 * reads facts (is the app still installed, is the label still on the screen) and marks entries stale. It
 * never presses, never opens an app, and never runs on a schedule of its own.
 */
public final class Lessons {

    private static final String PREFS = "ingobia";
    private static final String KEY = "lessons";

    private Lessons() { }

    public static Lesson book(Context c) {
        try {
            String raw = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
            return Lesson.decode(raw);
        } catch (Throwable t) {
            return new Lesson();
        }
    }

    /** True when it was written. The app learned something from him; losing it silently is how it forgets him. */
    public static boolean save(Context c, Lesson l) {
        try {
            boolean ok = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, l.encode()).commit();
            if (!ok) Diagnostics.add("lessons", "الدرس ماتحفظش", "", 0, "failed", "commit");
            return ok;
        } catch (Throwable t) {
            Diagnostics.add("lessons", "الدرس ماتحفظش", "", 0, "failed", t.getClass().getSimpleName());
            return false;
        }
    }

    /** A command that actually worked teaches the phrase, the intent, the target and the screen. */
    public static boolean success(Context c, String phrase, String intent, String target, String screen) {
        if (!Learners.mayLearn("Lessons.success")) return true;  // row 19: no evidence and no exemption, no learning
        return success(c, phrase, intent, target, screen, "");
    }

    /** False only when there was something to keep and it did not get kept: he taught it and it was lost. */
    public static boolean success(Context c, String phrase, String intent, String target, String screen, String app) {
        if (phrase == null || phrase.trim().length() == 0 || intent == null || intent.length() == 0) return true;
        Lesson l = book(c);
        long now = System.currentTimeMillis();
        l.success(phrase, intent, target, screen, app, now);
        boolean kept = save(c, l);
        // and in the one memory: the phrase he said is one record, and saying it again with a different intent
        // replaces the old answer instead of leaving two (Memory, Ahmed 15 December)
        if (kept) {
            try {
                Memory m = Maps.memory(c);
                m.correct("phrase", phrase.trim(), intent, now);
                if (app != null && app.trim().length() > 0) m.correct("app", app.trim(), intent, now);
                Maps.writeMemory(c, m);
            } catch (Throwable t) {
                Trail.add(c, "الذاكرة ماتحفظتش: " + t.getClass().getSimpleName());
            }
        }
        return kept;
    }

    /** The per-label review for one app, while charging: marks what is gone, deletes nothing. */
    public static int reviewApp(Context c, String app, java.util.List<String> labelsOnScreen) {
        if (!charging(c)) return 0;
        Lesson l = book(c);
        int marked = l.reviewApp(app, labelsOnScreen, System.currentTimeMillis());
        if (marked > 0) {
            save(c, l);
            Trail.add(c, "المراجعة: " + marked + " حاجة في " + app + " بقت قديمة (اتعلمت مش اتمسحت)");
        }
        return marked;
    }

    /** A failure is kept with its own reason, so the same approach is not retried blindly. */
    public static void failure(Context c, String phrase, String reason) {
        if (!Learners.mayLearn("Lessons.failure")) return;       // row 19
        if (phrase == null || phrase.trim().length() == 0) return;
        Lesson l = book(c);
        l.failure(phrase, reason, System.currentTimeMillis());
        save(c, l);
    }

    /** He corrected it once: the correction wins and the old entry decays. */
    public static void correction(Context c, String phrase, String rightIntent) {
        if (phrase == null || phrase.trim().length() == 0 || rightIntent == null) return;
        Lesson l = book(c);
        l.correction(phrase, rightIntent, System.currentTimeMillis());
        save(c, l);
    }

    /**
     * The intent a correction taught for exactly this sentence, or "" when there is none.
     *
     * <p>He taught it once with «اتعلمت غلط»; before this, the lesson was written and nothing read it, so the same
     * sentence failed the same way the next time (review of 16 December). The match is the whole sentence, folded
     * the same way the store folds it, so a lesson never reaches a sentence he did not correct.
     */
    public static String taughtIntent(Context c, String said) {
        if (said == null || said.trim().length() == 0) return "";
        Lesson l = book(c);
        Lesson.Entry e = l.best(said);
        if (e == null || e.state == Lesson.STALE || e.intent == null) return "";
        return e.intent;
    }

    /** The most recently taught phrase, which is the one a correction is about. */
    public static String lastPhrase(Context c) {
        Lesson l = book(c);
        Lesson.Entry best = null;
        for (int i = 0; i < l.entries.size(); i++) {
            Lesson.Entry e = l.entries.get(i);
            if (best == null || e.lastAt > best.lastAt) best = e;
        }
        return best == null ? "" : best.phrase;
    }

    public static void wipe(Context c) {
        try { c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).commit(); }
        catch (Throwable ignored) { }
    }

    /** True when the phone is charging: the only condition under which a review may run. */
    public static boolean charging(Context c) {
        try {
            Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b == null) return false;
            int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * The self-review: marks stale entries and returns how many. It only ever runs while charging, and it
     * takes the facts it needs as arguments, so it has no way to open an app or press anything.
     */
    public static int review(Context c, boolean appInstalled, java.util.List<String> labelsOnScreen) {
        if (!charging(c)) return 0;
        Lesson l = book(c);
        int marked = l.review(appInstalled, labelsOnScreen, System.currentTimeMillis());
        if (marked > 0) {
            save(c, l);
            Trail.add(c, "المراجعة: " + marked + " حاجة اتعلمها بقت قديمة (اتعلمت مش اتمسحت)");
        }
        return marked;
    }
}
