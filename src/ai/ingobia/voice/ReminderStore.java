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
        // Reading can still show the intact rows; it never repairs or overwrites the file.
        try {
            java.io.File f = file(c);
            return f.exists() ? new String(ReminderFile.read(f), java.nio.charset.StandardCharsets.UTF_8) : "";
        } catch (java.io.IOException e) { return ""; }
    }

    private static void loadForWrite(Context c) {
        try { Reminders.decode(ReminderFile.prepare(file(c))); }
        catch (java.io.IOException e) { throw new IllegalStateException("kept existing reminders file", e); }
    }

    static boolean save(Context c) {
        try {
            ReminderFile.replace(file(c), Reminders.encode().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return true;
        } catch (java.io.IOException e) { return false; }
    }

    private static int immutable() {
        return android.os.Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    private static Reminders.AlarmBackend backend(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) throw new IllegalStateException("no alarm manager");
        return new Reminders.AlarmBackend() {
            private Intent receiver() { return new Intent(c, RemindReceiver.class); }

            private Intent target(Reminders.Item item) {
                return receiver().setData(android.net.Uri.parse(item.alarmData()));
            }

            private void cancel(int request, Intent i) {
                PendingIntent pi = PendingIntent.getBroadcast(c, request, i,
                        immutable() | PendingIntent.FLAG_NO_CREATE);
                if (pi != null) { am.cancel(pi); pi.cancel(); }
            }

            public void cancelLegacy(int code) { cancel(code, receiver()); }
            public void cancel(Reminders.Item item) { cancel(0, target(item)); }

            public void arm(Reminders.Item item) {
                Intent i = target(item);
                i.putExtra(RemindReceiver.EXTRA_ID, item.id);
                i.putExtra(RemindReceiver.EXTRA_DUE, item.at);
                PendingIntent pi = PendingIntent.getBroadcast(c, 0, i, immutable() | PendingIntent.FLAG_UPDATE_CURRENT);
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 23)
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.at, pi);
                    else am.setExact(AlarmManager.RTC_WAKEUP, item.at, pi);
                } catch (RuntimeException e) {
                    pi.cancel();
                    throw e;
                }
            }

            public void reschedule(Reminders.Item item) {
                try { arm(item); }
                catch (RuntimeException e) {
                    // A failure to schedule tomorrow must not swallow the reminder that just fired.
                    Trail.add(c, "مقدرتش أظبط ميعاد التذكير الجاي: " + e.getClass().getSimpleName());
                }
            }

            public void save() {
                if (!ReminderStore.save(c)) throw new IllegalStateException("could not save reminders");
            }
        };
    }

    /** Schedules one reminder, keeping a distinct Android identity even at the same moment. */
    public static synchronized void arm(Context c, long at, String what, String every) {
        loadForWrite(c);
        Reminders.AlarmBackend alarms = backend(c);
        if (Reminders.hasLegacy()) Reminders.reconcile(System.currentTimeMillis(), alarms);
        Reminders.Item item = Reminders.add(at, what, every);
        try {
            alarms.save();
            alarms.arm(item);
        } catch (RuntimeException e) {
            Reminders.drop(item);
            ReminderStore.save(c);
            throw e;
        }
        Undo.rememberReminder(item, System.currentTimeMillis());
    }

    public static synchronized int cancel(Context c, java.util.Collection<Reminders.Item> chosen) {
        loadForWrite(c);
        Reminders.AlarmBackend alarms = backend(c);
        if (Reminders.hasLegacy()) Reminders.reconcile(System.currentTimeMillis(), alarms);
        return Reminders.cancelSelected(chosen, alarms);
    }

    public static synchronized boolean undo(Context c, String id) {
        loadForWrite(c);
        Reminders.Item item = Reminders.byId(id);
        return item != null && cancel(c, java.util.Collections.singletonList(item)) == 1;
    }

    /** Drop stale deliveries and accept each scheduled occurrence only once, across restarts too. */
    public static synchronized Reminders.Item fire(Context c, String id, long dueAt) {
        if (id == null || id.isEmpty()) return null;
        loadForWrite(c);
        Reminders.AlarmBackend alarms = backend(c);
        return Reminders.consume(id, dueAt, System.currentTimeMillis(), alarms);
    }

    /** A pending broadcast from before the update is still useful when migration did not complete. */
    static synchronized boolean fireLegacy(Context c, Intent original, long due) {
        if (due <= 0 || original.getData() != null || !original.hasExtra(RemindReceiver.LEGACY_WHAT)) return false;
        java.io.File f = file(c);
        if (!f.exists()) return true; // Old Android alarm without a file was already scheduled, not invented here.
        long anchor = original.getLongExtra(RemindReceiver.LEGACY_ANCHOR, due);
        String what = original.getStringExtra(RemindReceiver.LEGACY_WHAT);
        String every = original.getStringExtra(RemindReceiver.LEGACY_EVERY);
        try {
            String text = ReminderFile.strictText(ReminderFile.read(f));
            if (ReminderFile.valid(text)) {
                Reminders.decode(text);
                boolean found = false;
                for (Reminders.Item item : Reminders.list()) {
                    if (item.legacy && item.at == anchor && item.what.equals(what)) { found = true; break; }
                }
                if (!found) return false; // already migrated or cancelled; discard the stale legacy delivery
            }
        } catch (java.io.IOException ignored) {
            // Do not discard an existing Android alarm just because its saved list cannot be read.
        }
        if (every != null && !every.isEmpty()) {
            long next = due, now = System.currentTimeMillis();
            for (int guard = 0; guard < 5000 && next <= Math.max(now, due); guard++) {
                long advanced = Every.next(next, every, Reminders.dayOf(next));
                if (advanced <= next) break;
                next = advanced;
            }
            if (next > Math.max(now, due)) {
                try {
                    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                    if (am != null) {
                        Intent legacy = new Intent(c, RemindReceiver.class)
                                .putExtra(RemindReceiver.LEGACY_WHAT, what)
                                .putExtra(RemindReceiver.LEGACY_EVERY, every)
                                .putExtra(RemindReceiver.LEGACY_ANCHOR, anchor)
                                .putExtra(RemindReceiver.EXTRA_DUE, next);
                        PendingIntent pi = PendingIntent.getBroadcast(c, Reminders.legacyCode(anchor), legacy,
                                immutable() | PendingIntent.FLAG_UPDATE_CURRENT);
                        if (android.os.Build.VERSION.SDK_INT >= 23)
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi);
                        else am.setExact(AlarmManager.RTC_WAKEUP, next, pi);
                    }
                } catch (RuntimeException e) { Trail.add(c, "مقدرتش أظبط ميعاد التذكير القديم الجاي"); }
            }
        }
        return true;
    }

    /**
     * Puts every reminder on the list back on the alarm clock, after a restart.
     *
     * <p>A repeating one that was missed while the phone was off is armed at its next future moment, not at the moment it
     * should have rung - the series stays on its schedule. A one-off that was missed is dropped and said out loud, because
     * a notification for a moment that has passed is not a reminder.
     */
    public static synchronized void rearm(Context c, long now) {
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
        loadForWrite(c);
        int missed = Reminders.reconcile(now, backend(c));
        int armed = Reminders.list().size();
        Trail.add(c, "بعد التشغيل: رجّعت " + armed + " تذكير" + (missed > 0 ? "، و" + missed + " فاتوا" : ""));
        if (missed > 0) Speak.say(c, missed == 1 ? "تذكير واحد فات والتليفون كان مقفول" : missed + " تذكيرات فاتوا والتليفون كان مقفول");
    }
}
