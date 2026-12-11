package ai.ingobia.voice;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.CalendarContract;

/** Writes one event, and says plainly when it cannot: no calendar app, no permission, or a refusal. */
public final class CalendarWrite {

    private CalendarWrite() { }

    public static String add(Context c, long at, String title) {
        String what = title == null || title.trim().length() == 0 ? "موعد" : title.trim();
        try {
            if (c.checkSelfPermission(android.Manifest.permission.WRITE_CALENDAR)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                // the honest alternative: open the calendar's own new-event screen with the time filled in
                Intent i = new Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI);
                i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, at);
                i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, at + 60 * 60 * 1000);
                i.putExtra(CalendarContract.Events.TITLE, what);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (c.getPackageManager().resolveActivity(i, 0) == null) return "مفيش تطبيق تقويم على التليفون";
                c.startActivity(i);
                return "فتحتلك التقويم على الموعد — دوس حفظ";
            }
            ContentValues v = new ContentValues();
            v.put(CalendarContract.Events.DTSTART, at);
            v.put(CalendarContract.Events.DTEND, at + 60 * 60 * 1000);
            v.put(CalendarContract.Events.TITLE, what);
            v.put(CalendarContract.Events.CALENDAR_ID, 1);
            v.put(CalendarContract.Events.EVENT_TIMEZONE, java.util.TimeZone.getDefault().getID());
            Uri u = c.getContentResolver().insert(CalendarContract.Events.CONTENT_URI, v);
            if (u == null) return "التقويم رفض يضيف الموعد — مفيش حاجة اتضافت";
            return "الموعد اتضاف: " + what + " " + When.readBack(at, "");
        } catch (Throwable t) {
            return "مقدرتش أضيف الموعد — " + t.getClass().getSimpleName();
        }
    }
}
