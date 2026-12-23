package ai.ingobia.voice;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * The daily check that speaks a due installment (main, 23 December).
 *
 * <p>Three things make this a reminder that works rather than one that only shows up in a test:
 * <ul>
 *   <li>it uses the app's own reminder channel and the same notification the other reminders use, so there is one
 *       place a reminder comes from and one place to look when one does not arrive;</li>
 *   <li>it is an INEXACT alarm ({@code AlarmManager.set}). An exact alarm needs its own permission on Android 12 and
 *       can be refused or withdrawn, and then the reminder goes quiet with nobody knowing. A bill or an installment
 *       is a day, not a moment;</li>
 *   <li>it re-arms itself after every fire and again after the phone restarts ({@link BootReceiver}), because a time
 *       set through AlarmManager does not survive a restart. A reminder that dies at the first reboot was never a
 *       reminder.</li>
 * </ul>
 */
public final class DuesTick {

    /** The identity the daily check uses in the reminder receiver. */
    public static final String EXTRA_DUES = "dues_check";

    /** How often the check runs. Once a day is enough: the sentence is about a day, not a minute. */
    static final long DAY = 24L * 60L * 60L * 1000L;

    private DuesTick() { }

    /** Put the next check in the system, inexactly, a day from now. */
    public static void schedule(Context c) {
        schedule(c, System.currentTimeMillis() + DAY);
    }

    static void schedule(Context c, long at) {
        if (c == null) return;
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(c, RemindReceiver.class).setData(android.net.Uri.parse("ingobia://dues"));
            i.putExtra(EXTRA_DUES, true);
            int flags = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
            PendingIntent pi = PendingIntent.getBroadcast(c, 0, i, flags | PendingIntent.FLAG_UPDATE_CURRENT);
            // inexact on purpose: no exact-alarm permission, and the day is what matters
            am.set(AlarmManager.RTC_WAKEUP, at, pi);
            Trail.add(c, "فحص الأقساط اتظبط");
        } catch (Throwable t) {
            Trail.add(c, "فحص الأقساط مش قادر يتظبط — " + t.getClass().getSimpleName());
        }
    }

    /**
     * The check itself: read the store, make this month's rows, and say the one reminder if today is the day. It
     * re-arms itself whatever happens, so one bad morning does not silence the rest of the month.
     */
    public static void fire(Context c) {
        if (c == null) return;
        try {
            long now = System.currentTimeMillis();
            java.util.List<String> rows = RecordStore.read(c);
            java.util.List<String> fresh = Dues.roll(rows, now);
            for (int i = 0; i < fresh.size(); i++) RecordStore.of(c).write(fresh.get(i));
            if (!fresh.isEmpty()) rows = RecordStore.read(c);
            Dues.Reminder r = Dues.reminder(rows, now);
            if (r == null) return;
            // 1. THE PERMISSION FIRST (main, 23 December, correcting his own earlier order): a reminder that
            // cannot be published must not be marked as said. If notifications are off - and on Android 13+ they
            // are off by default for a fresh install - the marker is not written at all, and he is told so.
            if (!canNotify(c)) {
                blocked = true;
                Trail.add(c, "تنبيه القسط مستحق والإشعارات مقفولة: " + r.said);
                Speak.say(c, NOTIFICATIONS_OFF);
                return;
            }
            blocked = false;
            // 2. PUBLISH, THEN MARK. A mark before a publish that fails is a reminder he never gets, and the money
            // is late without him knowing why. One extra reminder is noise; one missing reminder is money.
            if (!notify(c, r.said)) {
                Trail.add(c, "تنبيه القسط ماقدرتش أنشره — هيتعاد في الفحص الجاي: " + r.said);
                return;                      // no marker, so the next check says it again
            }
            RecordStore.replace(c, r.oldLine, r.newLine);
            Speak.say(c, r.said);
            Trail.add(c, "تنبيه القسط: " + r.said);
        } catch (Throwable t) {
            Trail.add(c, "فحص الأقساط فشل: " + t.getClass().getSimpleName());
        } finally {
            schedule(c);
        }
    }

    /** What he hears when a reminder is due and notifications are off. */
    public static final String NOTIFICATIONS_OFF =
            "عندك قسط مستحق، بس التنبيهات مقفولة في التليفون. افتح الإعدادات › الإشعارات وشغّل إشعارات إنجوبيا.";

    /** True while a reminder is due and could not be published. Shown on the screen, not only in the log. */
    private static volatile boolean blocked;
    public static boolean blocked() { return blocked; }

    /** Whether this app may post a notification at all: the runtime permission on 33+, and the channel setting. */
    public static boolean canNotify(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.areNotificationsEnabled();
        } catch (Throwable t) {
            return false;              // unreadable is not a permission to post
        }
    }

    /** Post it. False when nothing was posted, so the caller does not mark it as said. */
    static boolean notify(Context c, String said) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return false;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(RemindReceiver.CHANNEL, "تذكيرات",
                        NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                    Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, RemindReceiver.CHANNEL) : new Notification.Builder(c);
            b.setContentTitle("قسط").setContentText(said)
                    .setSmallIcon(android.R.drawable.ic_dialog_info).setContentIntent(pi).setAutoCancel(true);
            nm.notify("dues", 0, b.build());
            return true;
        } catch (Throwable t) {
            Trail.add(c, "تنبيه القسط مالوش إشعار: " + t.getClass().getSimpleName());
            return false;
        }
    }
}
