package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * A few lines kept on disk so a failure that happens while no screen is open (a restart, a boot, an
 * install) still shows up in the log behind «ادخل جوا» instead of disappearing with a swallowed
 * exception. Lines older than a day, and anything past the newest few, are dropped.
 */
public final class Trail {

    private static final String PREFS = "ingobia";
    private static final String KEY = "trail";
    private static final long MAX_AGE_MS = 24L * 60L * 60L * 1000L;
    private static final int MAX_LINES = 40;

    private Trail() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void add(Context c, String line) {
        if (line == null || line.trim().length() == 0) return;
        final Context app = c == null ? null : c.getApplicationContext();
        if (app == null) return;
        final String one = line;
        // commit() waits for the disk. It is a log line, not a result, so it is written off the thread that
        // draws: the sentence he sees and the screen that opens do not wait for a write that nobody reads yet.
        Later.off(new Runnable() {
            public void run() {
                try {
                    long now = System.currentTimeMillis();
                    String text = LogMask.trail(one);
                    String all = now + "\t" + text + "\n" + kept(app, now);
                    if (!prefs(app).edit().putString(KEY, all).commit()) {
                        Diagnostics.add("trail", "الأثر ماتحفظش", "", 0, "failed", "commit");
                    }
                } catch (Throwable t) {
                    Diagnostics.add("trail", "الأثر ماتحفظش", "", 0, "failed", t.getClass().getSimpleName());
                }
            }
        });
    }

    /** The stored lines that are still worth keeping, newest first. */
    private static String kept(Context c, long now) {
        String old;
        try { old = prefs(c).getString(KEY, ""); } catch (Throwable t) { return ""; }
        StringBuilder out = new StringBuilder();
        String[] lines = old.split("\n");
        int kept = 0;
        for (int i = 0; i < lines.length && kept < MAX_LINES; i++) {
            String l = lines[i];
            if (l.length() == 0) continue;
            int tab = l.indexOf('\t');
            long ts = -1L;
            if (tab > 0) {
                try { ts = Long.parseLong(l.substring(0, tab)); } catch (Throwable ignored) { }
            }
            if (ts > 0 && now - ts > MAX_AGE_MS) continue;
            out.append(l).append('\n');
            kept++;
        }
        return out.toString();
    }

    /** Ready to show: «آخر مرة … 12/12 16:05». */
    public static String read(Context c) {
        long now = System.currentTimeMillis();
        String all = kept(c, now);
        if (all.length() == 0) return "";
        SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.US);
        StringBuilder out = new StringBuilder();
        String[] lines = all.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i];
            int tab = l.indexOf('\t');
            if (tab <= 0) continue;
            long ts;
            try { ts = Long.parseLong(l.substring(0, tab)); } catch (Throwable t) { continue; }
            if (out.length() > 0) out.append('\n');
            out.append(f.format(new Date(ts))).append(" · ").append(l.substring(tab + 1));
        }
        return out.toString();
    }

    public static void clear(Context c) {
        try { prefs(c).edit().remove(KEY).commit(); } catch (Throwable ignored) { }
    }
}
