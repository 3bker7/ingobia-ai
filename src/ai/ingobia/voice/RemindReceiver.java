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
    public static final String EXTRA_ID = "reminder_id";
    public static final String EXTRA_DUE = "due";
    static final String LEGACY_WHAT = "what";
    static final String LEGACY_EVERY = "every";
    static final String LEGACY_ANCHOR = "legacy_anchor";

    @Override public void onReceive(Context c, Intent i) {
        if (i == null) return;
        // the daily installment check rides the same receiver, so every reminder comes from one place
        if (i.getBooleanExtra(DuesTick.EXTRA_DUES, false)) {
            DuesTick.fire(c);
            return;
        }
        try {
            String id = i.getStringExtra(EXTRA_ID);
            long due = i.getLongExtra(EXTRA_DUE, -1L);
            String what, tag;
            if (id == null || id.isEmpty()) {
                if (!ReminderStore.fireLegacy(c, i, due)) return;
                what = i.getStringExtra(LEGACY_WHAT);
                if (what == null) what = "";
                tag = "old-" + due;
            } else {
                Reminders.Item fired = ReminderStore.fire(c, id, due);
                if (fired == null) return;
                what = fired.what;
                tag = fired.id;
            }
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
            nm.notify(tag, 0, b.build());
            Speak.say(c, what.length() == 0 ? "تذكير" : "تذكير: " + what);
            Trail.add(c, "تذكير اتنبه: " + what);
        } catch (Throwable t) {
            Trail.add(c, "التذكير فشل: " + t.getClass().getSimpleName());
        }
    }
}
