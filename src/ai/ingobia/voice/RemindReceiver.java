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
        } catch (Throwable t) {
            Trail.add(c, "التذكير فشل: " + t.getClass().getSimpleName());
        }
    }
}
