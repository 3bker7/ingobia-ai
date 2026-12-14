package ai.ingobia.voice;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/**
 * The learned screens, stored where the walk already reads them: one file in the app's own directory.
 * Nothing in the cloud, and nothing in a backup: the app declares android:allowBackup="false", so this
 * file cannot be carried to his Google account by Android's own backup. The rules live in Learned; this
 * is only the file.
 */
public final class Maps {

    static final String FILE = "appmap.tsv";

    private Maps() { }

    public static Learned.Store store(final Context c) {
        return new Learned.Store() {
            public String get(String name) {
                try {
                    File f = new File(c.getFilesDir(), FILE);
                    if (!f.exists()) return "";
                    return Io.readText(f);
                } catch (Throwable t) {
                    return "";
                }
            }
            public void put(String name, String value) {
                try {
                    File f = new File(c.getFilesDir(), FILE);
                    FileOutputStream out = new FileOutputStream(f, false);
                    try { out.write((value == null ? "" : value).getBytes("UTF-8")); }
                    finally { out.close(); }
                } catch (Throwable t) {
                    Trail.add(c, "الشاشات ماتحفظتش: " + t.getClass().getSimpleName());
                }
            }
        };
    }

    public static int save(Context c, AppMap.Screen s) {
        if (!Learners.mayLearn("Maps.save")) return 0;           // row 19
        return Learned.put(store(c), s);
    }

    public static List<AppMap.Screen> screens(Context c) { return Learned.screens(store(c)); }

    public static int count(Context c) { return Learned.count(store(c)); }

    public static boolean remove(Context c, String pkg, String signature) {
        return Learned.remove(store(c), pkg, signature);
    }

    public static int removeApp(Context c, String pkg) { return Learned.removeApp(store(c), pkg); }

    public static void wipe(Context c) { Learned.wipe(store(c)); }

    /** What his phone calls that app, so the list reads like his home screen, not like package names. */
    public static String appName(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            if (label != null && label.length() > 0) return label.toString();
        } catch (Throwable ignored) { }
        return pkg == null ? "" : pkg;
    }
}
