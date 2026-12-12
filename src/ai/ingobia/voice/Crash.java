package ai.ingobia.voice;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * The crash record and the heartbeat, on the phone, for the next time the app exits and we do not know why.
 *
 * No automatic upload, ever: the file sits in the app's own directory and he is the one who exports it, by one
 * press on the log page. What it carries is what a person would need to diagnose it: the exception, the twenty
 * lines before it, the device line, the ABI list, which build, and how long the run had lasted.
 */
public final class Crash {

    public static final String DIR = "crash";
    public static final String RECORD = "last-crash.txt";
    public static final String HEARTBEAT = "running";
    public static final String CLEAN = "clean-exit";

    private Crash() { }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), DIR);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Installs the handler once. Anything that reaches the top of the app is written down before the process dies. */
    public static void install(final Context c) {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    write(c, t, e);
                    // the process is about to die by our own hand, so the next start must not call it a system kill
                    new File(dir(c), CLEAN).delete();
                    File f = new File(dir(c), CLEAN);
                    FileOutputStream o = new FileOutputStream(f);
                    o.write("crashed".getBytes("UTF-8"));
                    o.close();
                } catch (Throwable ignored) { }
                if (previous != null) previous.uncaughtException(t, e);
            }
        });
    }

    private static void write(Context c, Thread t, Throwable e) {
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println("== the exception ==");
            pw.println("thread: " + (t == null ? "?" : t.getName()));
            e.printStackTrace(pw);
            pw.println();
            pw.println("== the build ==");
            pw.println("version: " + Updater.versionName(c) + " (" + Updater.versionCode(c) + ")");
            pw.println("flavour: " + Flavour.line(c));
            pw.println();
            pw.println("== the phone ==");
            pw.println(Profile.current(c).line());
            pw.println("android: " + Build.VERSION.RELEASE + " sdk " + Build.VERSION.SDK_INT);
            pw.println("abis: " + Abi.list(Build.SUPPORTED_ABIS));
            pw.println("uptime ms: " + Alive.startedAt());
            pw.println();
            pw.println("== the last twenty log lines ==");
            pw.println(lastLines(Trail.read(c), 20));
            pw.flush();
            FileOutputStream o = new FileOutputStream(new File(dir(c), RECORD));
            o.write(sw.toString().getBytes("UTF-8"));
            o.close();
        } catch (Throwable ignored) {
            // a crash handler that crashes is worse than no record: nothing here may throw out
        }
    }

    /** The record from the last crash, or "" when there is none. */
    public static String last(Context c) {
        try {
            File f = new File(dir(c), RECORD);
            if (!f.exists()) return "";
            byte[] b = new byte[(int) Math.min(f.length(), 200000L)];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int n = in.read(b);
            in.close();
            return n <= 0 ? "" : new String(b, 0, n, "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    /** Called when the app comes up: leaves the heartbeat, and decides what the previous run's end was. */
    public static int onStart(Context c) {
        int kind;
        try {
            File beat = new File(dir(c), HEARTBEAT);
            File clean = new File(dir(c), CLEAN);
            boolean crash = new File(dir(c), RECORD).exists();
            boolean wasClean = clean.exists() && "clean".equals(readSmall(clean));
            boolean beatLeft = beat.exists();
            kind = Exit.classify(!beatLeft || wasClean, crash);
            if (kind != Exit.CLEAN) {
                Trail.add(c, Exit.said(kind));
                SafeLog.add("EXIT", Exit.code(kind));
            }
            // this run starts now: heartbeat present, clean marker gone, crash record cleared until it happens
            FileOutputStream o = new FileOutputStream(beat);
            o.write(String.valueOf(System.currentTimeMillis()).getBytes("UTF-8"));
            o.close();
            clean.delete();
            new File(dir(c), RECORD).delete();
        } catch (Throwable t) {
            kind = Exit.CLEAN;
        }
        return kind;
    }

    /** Called from the app's own exit path, so a normal end is never mistaken for a system kill. */
    public static void onCleanExit(Context c) {
        try {
            new File(dir(c), HEARTBEAT).delete();
            FileOutputStream o = new FileOutputStream(new File(dir(c), CLEAN));
            o.write("clean".getBytes("UTF-8"));
            o.close();
        } catch (Throwable ignored) { }
    }

    /** The last n lines of a block of text, which is what the record needs and nothing more. */
    static String lastLines(String all, int n) {
        if (all == null || all.length() == 0) return "";
        String[] lines = all.split("\n");
        int from = lines.length - n;
        if (from < 0) from = 0;
        StringBuilder b = new StringBuilder();
        for (int i = from; i < lines.length; i++) {
            if (b.length() > 0) b.append('\n');
            b.append(lines[i]);
        }
        return b.toString();
    }

    private static String readSmall(File f) {
        try {
            byte[] b = new byte[(int) Math.min(f.length(), 64L)];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int n = in.read(b);
            in.close();
            return n <= 0 ? "" : new String(b, 0, n, "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }
}
