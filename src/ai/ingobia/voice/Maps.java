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

    /**
     * The kinship answers he taught, in the app's own directory: «خالتي = هدى».
     *
     * <p>Its own file, and the same rules as the screens above: nothing in the cloud, nothing in a backup
     * (allowBackup is false), and the rules live in {@link KinStore} so the phone's file and a test run the same code.
     */
    static final String KIN_FILE = "kin.tsv";

    public static KinStore.Store kinStore(final Context c) {
        return new KinStore.Store() {
            public String get(String name) {
                try {
                    File f = new File(c.getFilesDir(), KIN_FILE);
                    if (!f.exists()) return "";
                    return Io.readText(f);
                } catch (Throwable t) {
                    return "";
                }
            }
            public void put(String name, String value) {
                try {
                    File f = new File(c.getFilesDir(), KIN_FILE);
                    FileOutputStream out = new FileOutputStream(f, false);
                    try { out.write((value == null ? "" : value).getBytes("UTF-8")); }
                    finally { out.close(); }
                } catch (Throwable t) {
                    Trail.add(c, "أسماء القرابة ماتحفظتش: " + t.getClass().getSimpleName());
                }
            }
        };
    }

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
        int n = Learned.put(store(c), s);
        // and in the one memory: a screen learned again for the same place replaces the old answer, so the app
        // never carries two ways into the same screen (Memory, Ahmed 15 December)
        try {
            Memory m = memory(c);
            m.correct("screen", s.pkg + ":" + s.title, s.signature, System.currentTimeMillis());
            writeMemory(c, m);
        } catch (Throwable t) {
            Trail.add(c, "الذاكرة ماتحفظتش: " + t.getClass().getSimpleName());
        }
        return n;
    }

    /**
     * The one memory: the snapshot with the log of what changed since applied on top.
     *
     * <p>Reading merges the two, so a turn never pays for the size of the memory to write one fact.
     */
    public static Memory memory(Context c) {
        try {
            String snapshot = Io.readText(new File(c.getFilesDir(), MEMORY_FILE));
            String log = Io.readText(new File(c.getFilesDir(), LOG_FILE));
            if (log.length() == 0) return Memory.load(snapshot);
            return Memory.load(MemoryFile.merge(snapshot, log));
        } catch (Throwable t) {
            return new Memory();
        }
    }

    static final String MEMORY_FILE = "memory.tsv";
    static final String LOG_FILE = "memory.log";

    /** One fact, appended. This is what a turn pays: one line, whatever the memory has grown to. */
    public static void append(Context c, String kind, String key, String value, long at) {
        try {
            File f = new File(c.getFilesDir(), LOG_FILE);
            java.io.FileOutputStream out = new java.io.FileOutputStream(f, true);
            try { out.write((MemoryFile.record(kind, key, value, at) + "\n").getBytes("UTF-8")); }
            finally { out.close(); }
            // the fold happens here, after the fact is already safe, and it is one pass over a file we just read
            if (MemoryFile.needsCompact(Io.readText(f))) compact(c);
        } catch (Throwable t) {
            Trail.add(c, "الذاكرة ماتحفظتش: " + t.getClass().getSimpleName());
        }
    }

    /**
     * Folds the log into the snapshot and empties it.
     *
     * <p>The snapshot is written to a second file and renamed over the first, so a phone that dies mid-fold still
     * has a whole memory: either the old snapshot with its log, or the new snapshot with an empty one.
     */
    public static synchronized void compact(Context c) {
        try {
            File dir = c.getFilesDir();
            File snap = new File(dir, MEMORY_FILE), log = new File(dir, LOG_FILE);
            String merged = MemoryFile.merge(Io.readText(snap), Io.readText(log));
            File tmp = new File(dir, MEMORY_FILE + ".tmp");
            java.io.FileOutputStream out = new java.io.FileOutputStream(tmp, false);
            try { out.write(merged.getBytes("UTF-8")); } finally { out.close(); }
            if (!tmp.renameTo(snap)) {
                // the rename can fail on a phone that has the old file open; write it in place and lose nothing
                java.io.FileOutputStream direct = new java.io.FileOutputStream(snap, false);
                try { direct.write(merged.getBytes("UTF-8")); } finally { direct.close(); }
                tmp.delete();
            }
            java.io.FileOutputStream empty = new java.io.FileOutputStream(log, false);
            try { empty.write(new byte[0]); } finally { empty.close(); }
        } catch (Throwable t) {
            Trail.add(c, "الذاكرة ماتضغطتش: " + t.getClass().getSimpleName());
        }
    }

    /** The whole memory written at once. Kept for the fold and for anything that must start from a clean file. */
    public static void writeMemory(Context c, Memory m) {
        try {
            File f = new File(c.getFilesDir(), MEMORY_FILE);
            java.io.FileOutputStream out = new java.io.FileOutputStream(f, false);
            try { out.write(m.save().getBytes("UTF-8")); } finally { out.close(); }
            // the log is already inside what was just written
            java.io.FileOutputStream empty = new java.io.FileOutputStream(new File(c.getFilesDir(), LOG_FILE), false);
            try { empty.write(new byte[0]); } finally { empty.close(); }
        } catch (Throwable t) {
            Trail.add(c, "الذاكرة ماتكتبتش: " + t.getClass().getSimpleName());
        }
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
