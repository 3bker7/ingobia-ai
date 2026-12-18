package ai.ingobia.voice;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.provider.AlarmClock;

/**
 * Carries out what the confirm screen approved, one thing at a time, and reports the concrete result.
 * Each path names its own failure; nothing here claims success it did not get back from the system.
 */
public final class AssistRun {

    private AssistRun() { }

    public static final String DONE = "تم";
    public static final String CANCELLED = "تمام — مفيش حاجة اتظبطت";
    public static final String NO_CLOCK_APP = "مفيش تطبيق ساعة على التليفون — ماقدرتش أظبطه";

    /** @return the sentence to say, always a real one. */
    public static String run(Context c, int kind, long at, String what) {
        return run(c, kind, at, what, "");
    }

    /** The same, with the repeat rule the sentence carried («كل يوم»، «كل شهر»، «كل ساعة»). */
    public static String run(Context c, int kind, long at, String what, String every) {
        if (kind == Assist.ALARM) {
            try {
                Intent i = new Intent(AlarmClock.ACTION_SET_ALARM);
                i.putExtra(AlarmClock.EXTRA_HOUR, hour(at));
                i.putExtra(AlarmClock.EXTRA_MINUTES, minute(at));
                i.putExtra(AlarmClock.EXTRA_SKIP_UI, true);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (c.getPackageManager().resolveActivity(i, 0) == null) return NO_CLOCK_APP;
                c.startActivity(i);
                return "المنبه اتظبط على " + When.readBack(at, "");
            } catch (Throwable t) {
                return "مقدرتش أظبط المنبه — " + t.getClass().getSimpleName();
            }
        }
        if (kind == Assist.TIMER) {
            try {
                long ms = Math.max(1000L, at - System.currentTimeMillis());
                Intent i = new Intent(AlarmClock.ACTION_SET_TIMER);
                i.putExtra(AlarmClock.EXTRA_LENGTH, (int) (ms / 1000));
                i.putExtra(AlarmClock.EXTRA_SKIP_UI, true);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (c.getPackageManager().resolveActivity(i, 0) == null) return NO_CLOCK_APP;
                c.startActivity(i);
                return "المؤقت اشتغل — هيرن " + When.readBack(at, "");
            } catch (Throwable t) {
                return "مقدرتش أظبط المؤقت — " + t.getClass().getSimpleName();
            }
        }
        if (kind == Assist.REMIND) {
            try {
                android.app.AlarmManager am = (android.app.AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                if (am == null) return "مفيش خدمة منبه على التليفون";
                Intent i = new Intent(c, RemindReceiver.class);
                i.putExtra(RemindReceiver.EXTRA_WHAT, what == null ? "" : what);
                // a reminder that comes back: the rule travels with it, so the next one is armed when this one fires
                i.putExtra(RemindReceiver.EXTRA_EVERY, every);
                i.putExtra(RemindReceiver.EXTRA_DUE, at);
                int flags = android.os.Build.VERSION.SDK_INT >= 23
                        ? android.app.PendingIntent.FLAG_IMMUTABLE : 0;
                android.app.PendingIntent pi =
                        android.app.PendingIntent.getBroadcast(c, (int) (at % 100000), i, flags);
                if (android.os.Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi);
                else am.setExact(android.app.AlarmManager.RTC_WAKEUP, at, pi);
                // kept, so «شيل تذكير الكهربا» can find this exact alarm and cancel it
                Reminders.add(at, what == null ? "" : what, every == null ? "" : every);
                String everySay = Every.spoken(every);
                return "هفكرك " + When.readBack(at, "") + (everySay.length() > 0 ? " و" + everySay : "")
                        + (what != null && what.length() > 0 ? " بـ«" + what + "»" : "");
            } catch (Throwable t) {
                return "مقدرتش أظبط التذكير — " + t.getClass().getSimpleName();
            }
        }
        if (kind == Assist.CALENDAR) {
            return CalendarWrite.add(c, at, what);
        }
        return "الحاجة دي لسه مش متوصلة";
    }

    static int hour(long at) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(at);
        return c.get(java.util.Calendar.HOUR_OF_DAY);
    }

    static int minute(long at) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(at);
        return c.get(java.util.Calendar.MINUTE);
    }
}
