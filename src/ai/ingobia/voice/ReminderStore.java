package ai.ingobia.voice;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/**
 * Setting, taking back, and putting back the reminders.
 *
 * <p>An alarm set through AlarmManager is gone when the phone restarts, and the app only brought the microphone back
 * (owner's second review, 18 December, item 2) - so every repeating reminder died silently at the first reboot. Here the
 * list on disk is the truth: set saves it, cancel removes one, and a restart arms them all again.
 *
 * <p>Also: the list was never saved when a reminder was set, only when one was taken away, so a restart had nothing to
 * put back even before the reboot problem.
 */
public final class ReminderStore {

    private ReminderStore() { }

    static java.io.File file(Context c) { return new java.io.File(c.getFilesDir(), "reminders.tsv"); }

    static String read(Context c) {
        try {
            java.io.File f = file(c);
            if (!f.exists()) return "";
            return Io.readText(f);
        } catch (Throwable t) { return ""; }
    }

    static boolean save(Context c) {
        try {
            java.io.File f = file(c);
            java.io.File tmp = new java.io.File(f.getAbsolutePath() + ".tmp");
            java.io.FileWriter w = new java.io.FileWriter(tmp, false);
            w.write(Reminders.encode());
            w.close();
            return tmp.renameTo(f) || true;
        } catch (Throwable t) { return false; }
    }

    /** Schedules one reminder and writes it down, so it can be found again and put back after a restart. */
    public static void arm(Context c, long at, String what, String every) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, RemindReceiver.class);
        i.putExtra(RemindReceiver.EXTRA_WHAT, what == null ? "" : what);
        i.putExtra(RemindReceiver.EXTRA_EVERY, every == null ? "" : every);
        i.putExtra(RemindReceiver.EXTRA_DUE, at);
        int flags = android.os.Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        PendingIntent pi = PendingIntent.getBroadcast(c, Reminders.code(at), i, flags);
        if (android.os.Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
        Reminders.add(at, what == null ? "" : what, every == null ? "" : every);
        save(c);
        // the one place a reminder is set is the one place that remembers it can be taken back (19 December)
        Undo.remember(Undo.REMINDER, at, what, System.currentTimeMillis());
    }

    /** Cancels the alarm set for this moment, if it is still there. */
    public static void cancel(Context c, long at) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(c, RemindReceiver.class);
            int flags = android.os.Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
            PendingIntent pi = PendingIntent.getBroadcast(c, Reminders.code(at), i, flags);
            am.cancel(pi);
            pi.cancel();
        } catch (Throwable ignored) { }
    }

    /**
     * Puts every reminder on the list back on the alarm clock, after a restart.
     *
     * <p>A repeating one that was missed while the phone was off is armed at its next future moment, not at the moment it
     * should have rung - the series stays on its schedule. A one-off that was missed is dropped and said out loud, because
     * a notification for a moment that has passed is not a reminder.
     */
    public static void rearm(Context c, long now) {
        // a reminder set before this version was never written down, so there is nothing to put back - and pretending
        // otherwise is a promise the app cannot keep. Said once, out loud, and never again (owner's instruction, 18
        // December: «تذكير قديم مفيش له سجل = مايتوعدش بيه»)
        try {
            android.content.SharedPreferences p = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE);
            if (!p.getBoolean("remindersNotice", false)) {
                p.edit().putBoolean("remindersNotice", true).commit();
                if (!file(c).exists()) {
                    Speak.say(c, "لو كنت ظبطت تذكيرات قبل كده، ظبطها تاني — التذكيرات اللي بتظبطها من دلوقتي هي اللي بتفضل بعد ما التليفون يتقفل");
                    Trail.add(c, "تنبيه مرة واحدة: تذكيرات قديمة مالهاش سجل");
                }
            }
        } catch (Throwable ignored) { }
        Reminders.decode(read(c));
        java.util.List<Reminders.Item> all = Reminders.list();
        Reminders.clear();
        int armed = 0, missed = 0;
        for (int i = 0; i < all.size(); i++) {
            Reminders.Item it = all.get(i);
            if (it.at > now) { arm(c, it.at, it.what, it.every); armed++; continue; }
            if (it.every == null || it.every.length() == 0) { missed++; continue; }
            long next = it.at;
            int guard = 0;
            while (next <= now && guard++ < 5000) next = Every.next(next, it.every);
            if (next > now) { arm(c, next, it.what, it.every); armed++; }
        }
        save(c);
        Trail.add(c, "بعد التشغيل: رجّعت " + armed + " تذكير" + (missed > 0 ? "، و" + missed + " فاتوا" : ""));
        if (missed > 0) Speak.say(c, missed == 1 ? "تذكير واحد فات والتليفون كان مقفول" : missed + " تذكيرات فاتوا والتليفون كان مقفول");
    }
}
