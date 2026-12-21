package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Remembers which app on this phone the owner wants for songs and Quran. Asked once. */
public final class Music {

    private static final String PREFS = "ingobia";
    private static final String KEY = "music_pkg";
    private static final String KEY_LABEL = "music_label";

    public static class App {
        public final String pkg;
        public final String label;
        public App(String p, String l) { pkg = p; label = l; }
    }

    private Music() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String chosen(Context c) {
        String p = prefs(c).getString(KEY, null);
        return p == null || p.trim().length() == 0 ? null : p;
    }

    public static String chosenLabel(Context c) {
        String l = prefs(c).getString(KEY_LABEL, null);
        return l == null ? "" : l;
    }

    public static void choose(Context c, String pkg, String label) {
        prefs(c).edit().putString(KEY, pkg).putString(KEY_LABEL, label).commit();
    }

    public static void forget(Context c) {
        prefs(c).edit().remove(KEY).remove(KEY_LABEL).commit();
    }

    /** Apps on this phone that can be asked to play or search something. */
    public static List<App> candidates(Context c) {
        List<App> out = new ArrayList<App>();
        PackageManager pm = c.getPackageManager();
        try {
            Intent play = new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH);
            play.addCategory(Intent.CATEGORY_DEFAULT);
            List<ResolveInfo> rs = pm.queryIntentActivities(play, 0);
            for (int i = 0; i < rs.size(); i++) add(out, pm, rs.get(i).activityInfo.packageName);
        } catch (Throwable ignored) { }
        try {
            Intent listen = new Intent(Intent.ACTION_VIEW);
            listen.setDataAndType(android.net.Uri.parse("file:///x.mp3"), "audio/*");
            List<ResolveInfo> rs2 = pm.queryIntentActivities(listen, 0);
            for (int i = 0; i < rs2.size(); i++) add(out, pm, rs2.get(i).activityInfo.packageName);
        } catch (Throwable ignored) { }
        try {
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (int i = 0; i < apps.size(); i++) {
                String label = String.valueOf(pm.getApplicationLabel(apps.get(i)));
                if (label.contains("موسيق") || label.contains("أغان") || label.contains("اغان")
                        || label.toLowerCase(java.util.Locale.ROOT).contains("music") || label.toLowerCase(java.util.Locale.ROOT).contains("player")
                        || label.contains("قرآن") || label.contains("قران")) {
                    add(out, pm, apps.get(i).packageName);
                }
            }
        } catch (Throwable ignored) { }
        Collections.sort(out, new Comparator<App>() {
            public int compare(App a, App b) { return a.label.compareToIgnoreCase(b.label); }
        });
        return out;
    }

    private static void add(List<App> out, PackageManager pm, String pkg) {
        for (int i = 0; i < out.size(); i++) if (out.get(i).pkg.equals(pkg)) return;
        try {
            if (pm.getLaunchIntentForPackage(pkg) == null) return;
            String label = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
            out.add(new App(pkg, label));
        } catch (Throwable ignored) { }
    }
}
