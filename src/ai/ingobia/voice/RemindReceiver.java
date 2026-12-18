package ai.ingobia.voice;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** The reminder firing on time, as a local notification. Nothing leaves the phone. */
public final class RemindReceiver extends BroadcastReceiver {

    public static final String CHANNEL = "ingobia_reminders";
    public static final String EXTRA_WHAT = "what";
    /** «DAY»، «MONTH»، «HOUR» or nothing: a reminder that comes back arms the next one here. */
    public static final String EXTRA_EVERY = "every";
    /** The moment it was due, so the next one is counted from the schedule and not from when the phone woke up. */
    public static final String EXTRA_DUE = "due";

    @Override public void onReceive(Context c, Intent i) {
        String what = i == null ? "" : i.getStringExtra(EXTRA_WHAT);
        if (what == null) what = "";
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "تذكيرات", NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                    Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
            b.setContentTitle("تذكير").setContentText(what.length() == 0 ? "فاكر اللي قلت عليه" : what)
             .setSmallIcon(android.R.drawable.ic_dialog_info).setContentIntent(pi).setAutoCancel(true);
            nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
            Speak.say(c, what.length() == 0 ? "تذكير" : "تذكير: " + what);
            Trail.add(c, "تذكير اتنبه: " + what);
            // a reminder that comes back: the next one is armed from this moment, before anything else can fail
            String every = i == null ? "" : i.getStringExtra(EXTRA_EVERY);
            if (every != null && every.length() > 0) {
                long dueAt = i != null && i.hasExtra(EXTRA_DUE) ? i.getLongExtra(EXTRA_DUE, System.currentTimeMillis())
                        : System.currentTimeMillis();
                long nextAt = Every.next(dueAt, every);
                AssistRun.run(c, Assist.REMIND, nextAt, what, every);
                Trail.add(c, "التذكير الجاي: " + When.readBack(nextAt, "") + " (" + Every.spoken(every) + ")");
            }
        } catch (Throwable t) {
            Trail.add(c, "التذكير فشل: " + t.getClass().getSimpleName());
        }
    }
}
