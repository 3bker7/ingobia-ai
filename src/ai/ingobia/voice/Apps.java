package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Wires the app dictionary to the phone: the two bundled files in assets, what is actually installed,
 * and the name he picked once from the list (kept as a permanent alias). One place builds the answer
 * and writes the Diagnostics line, so the screen, the log and the behaviour cannot drift apart.
 */
public final class Apps {

    private static final String PREFS = "ingobia";
    private static final String KEY_PICK = "app_pick_";     // written by AppIndex.remember

    private static AppDictionary dict;
    private static Pronounce pronounce;
    private static long loadedAt;
    private static final long CACHE_MS = 10 * 60 * 1000L;

    private Apps() { }

    /** Which engine the owner picked. Vosk unless he chose otherwise; never switches by itself. */
    public static String chosenEngine(Context c) {
        try {
            return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("engine", EnginePick.VOSK);
        } catch (Throwable t) {
            return EnginePick.VOSK;
        }
    }

    public static void setChosenEngine(Context c, String name) {
        try {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("engine", name).commit();
        } catch (Throwable ignored) { }
    }

    public static synchronized Pronounce pronounce(Context c) { load(c); return pronounce; }

    public static synchronized AppDictionary dictionary(Context c) { load(c); return dict; }

    private static void load(Context c) {
        if (dict != null && System.currentTimeMillis() - loadedAt < CACHE_MS) return;
        try {
            pronounce = Pronounce.load(asset(c, "words.json"));
            dict = AppDictionary.load(asset(c, "apps.json"), pronounce);
            loadedAt = System.currentTimeMillis();
            if (dict.size() == 0) Trail.add(c, "قاموس البرامج فاضي — اتأكد من assets/apps.json");
        } catch (Throwable t) {
            if (dict == null) {
                pronounce = Pronounce.load(null);
                dict = AppDictionary.load(null, pronounce);
            }
            Trail.add(c, "قاموس البرامج مش قادر يتقرا: " + t.getClass().getSimpleName());
        }
    }

    private static String asset(Context c, String name) {
        InputStream in = null;
        try {
            in = c.getAssets().open(name);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return "";
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { }
        }
    }

    /** The ladder, plus the one line that says what he said, what it understood and what it chose. */
    public static AppDictionary.Answer resolve(Context c, String said) {
        long t0 = System.currentTimeMillis();
        AppDictionary.Answer an;
        try {
            an = dictionary(c).match(said, installed(c), learned(c));
        } catch (Throwable t) {
            Diagnostics.add("apps", "dictionary", said == null ? "" : said,
                    System.currentTimeMillis() - t0, "error", t.getClass().getSimpleName());
            Trail.add(c, "قاموس البرامج وقع: " + t.getClass().getSimpleName());
            return null;
        }
        long ms = System.currentTimeMillis() - t0;
        String decision = an.kind == AppDictionary.OPEN ? "open"
                : an.kind == AppDictionary.CHOOSE ? "choose" : "none";
        Diagnostics.add("apps", "dictionary", said == null ? "" : said, ms, decision, an.line);
        Trail.add(c, an.line);
        return an;
    }

    /** Every app that can actually be launched, with the label the owner sees on the phone. */
    static List<AppDictionary.Installed> installed(Context c) {
        List<AppDictionary.Installed> out = new ArrayList<AppDictionary.Installed>();
        try {
            PackageManager pm = c.getPackageManager();
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (int i = 0; i < apps.size(); i++) {
                ApplicationInfo ai = apps.get(i);
                Intent launch = pm.getLaunchIntentForPackage(ai.packageName);
                if (launch == null) continue;
                String label;
                try { label = String.valueOf(pm.getApplicationLabel(ai)); }
                catch (Throwable t) { label = ai.packageName; }
                out.add(new AppDictionary.Installed(label, ai.packageName));
            }
        } catch (Throwable t) {
            Trail.add(c, "مش قادر يقرا البرامج المتسطبة: " + t.getClass().getSimpleName());
        }
        return out;
    }

    /** Names he picked once before, as permanent aliases. */
    static Map<String, String> learned(Context c) {
        Map<String, String> out = new HashMap<String, String>();
        try {
            SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            Map<String, ?> all = p.getAll();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                String k = e.getKey();
                if (k == null || !k.startsWith(KEY_PICK)) continue;
                Object v = e.getValue();
                if (!(v instanceof String)) continue;
                String s = (String) v;
                int nl = s.indexOf('\n');
                String pkg = nl > 0 ? s.substring(0, nl) : s;
                if (pkg.length() == 0) continue;
                out.put(pronounce(c).fold(k.substring(KEY_PICK.length())), pkg);
            }
        } catch (Throwable t) {
            Trail.add(c, "مش قادر يقرا الأسماء المتعلمة: " + t.getClass().getSimpleName());
        }
        return out;
    }
}
