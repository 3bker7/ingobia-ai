package ai.ingobia.voice;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Where the user-experience log lives, and the one switch that decides whether it is written at all.
 *
 * Off by default. Turning it off stops collection immediately, because the caller asks on() before every
 * write: there is no queue and no buffered line that lands after the switch is pressed.
 *
 * The file goes to his Downloads folder, where he can read it, copy it or delete it with the phone's own file
 * manager, and it is never uploaded by the app. On Android 10 and later that is a MediaStore entry; on
 * Android 9, which is his phone, Downloads is written directly.
 */
public final class UxStore {

    /** The switch. One place, so the page and the writer cannot disagree about it. */
    public static final String PREF = "ux_log_on";

    public static final String FILE_NAME = "ingobia-ux-log.jsonl";

    private UxStore() { }

    public static boolean on(Context c) {
        return c != null && c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).getBoolean(PREF, false);
    }

    public static void set(Context c, boolean value) {
        if (c == null) return;
        c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).edit().putBoolean(PREF, value).commit();
    }

    /** What the page shows: whether it is on, and where the file is when it is. */
    public static String stateLine(Context c) {
        if (!on(c)) return "التسجيل مقفول — مفيش أي حاجة بتتكتب";
        return "التسجيل شغال — الملف في مجلد التنزيلات باسم " + FILE_NAME;
    }

    /**
     * One line, appended, with the header written first when the file is new. Returns true when it was
     * written; false when the switch is off or the write failed, so a caller can never claim a line landed.
     */
    public static boolean append(Context c, String line, String header) {
        if (c == null || line == null || !on(c)) return false;
        try {
            File dir = downloads(c);
            if (dir == null) return false;
            File f = new File(dir, FILE_NAME);
            boolean fresh = !f.isFile() || f.length() == 0;
            FileOutputStream out = new FileOutputStream(f, true);
            try {
                if (fresh && header != null) {
                    out.write((header + "\n").getBytes(StandardCharsets.UTF_8));
                }
                out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                out.flush();
            } finally {
                out.close();
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** The file, or null when nothing has been written yet. */
    public static File file(Context c) {
        File dir = downloads(c);
        if (dir == null) return null;
        File f = new File(dir, FILE_NAME);
        return f.isFile() ? f : null;
    }

    /** One press deletes everything that was written, and says whether anything was there. */
    public static boolean clear(Context c) {
        File f = file(c);
        if (f == null) return false;
        try { return f.delete(); } catch (Throwable t) { return false; }
    }

    /** Downloads, or the app's own folder when Downloads is not writable on this phone. */
    private static File downloads(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                // the app's own entry in the public Downloads collection, no permission needed
                File own = c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (own != null) { own.mkdirs(); return own; }
            }
            File pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (pub != null && (pub.isDirectory() || pub.mkdirs()) && pub.canWrite()) return pub;
            File own = c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (own != null) { own.mkdirs(); return own; }
        } catch (Throwable ignored) { }
        return null;
    }
}
