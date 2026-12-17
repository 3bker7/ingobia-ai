package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;

/** Spoken app name -> launch intent. Arabic and Latin names both work. */
public final class AppIndex {

    public static class Hit {
        public final String label;
        public final Intent intent;
        public Hit(String l, Intent i) { label = l; intent = i; }
    }

    private static final String[][] KNOWN = {
        {"واتس", "com.whatsapp"}, {"واتساب", "com.whatsapp"}, {"وتساب", "com.whatsapp"},
        {"واتس اب", "com.whatsapp"}, {"whatsapp", "com.whatsapp"}, {"whats", "com.whatsapp"}, {"wa", "com.whatsapp"},
        {"فيسبوك", "com.facebook.katana"}, {"فيس", "com.facebook.katana"}, {"facebook", "com.facebook.katana"},
        {"فيسبوك لايت", "com.facebook.lite"}, {"فيس لايت", "com.facebook.lite"},
        {"facebook lite", "com.facebook.lite"},
        {"ماسنجر", "com.facebook.orca"}, {"مسنجر", "com.facebook.orca"}, {"messenger", "com.facebook.orca"},
        {"يوتيوب", "com.google.android.youtube"}, {"youtube", "com.google.android.youtube"},
        {"تليجرام", "org.telegram.messenger"}, {"تلجرام", "org.telegram.messenger"}, {"telegram", "org.telegram.messenger"},
        {"انستجرام", "com.instagram.android"}, {"انستقرام", "com.instagram.android"}, {"instagram", "com.instagram.android"},
        {"تيك توك", "com.zhiliaoapp.musically"}, {"تيكتوك", "com.zhiliaoapp.musically"}, {"tiktok", "com.zhiliaoapp.musically"},
        {"كروم", "com.android.chrome"}, {"chrome", "com.android.chrome"},
        {"جيميل", "com.google.android.gm"}, {"gmail", "com.google.android.gm"},
        {"خريطه", "com.google.android.apps.maps"}, {"خرايط", "com.google.android.apps.maps"}, {"maps", "com.google.android.apps.maps"},
        {"بلاي ستور", "com.android.vending"}, {"play store", "com.android.vending"},
        {"تويتر", "com.twitter.android"}, {"twitter", "com.twitter.android"}, {"x", "com.twitter.android"},
        {"سناب", "com.snapchat.android"}, {"snapchat", "com.snapchat.android"},
        {"نتفليكس", "com.netflix.mediaclient"}, {"netflix", "com.netflix.mediaclient"},
        {"زوم", "us.zoom.videomeetings"}, {"zoom", "us.zoom.videomeetings"},
        {"سبوتيفاي", "com.spotify.music"}, {"spotify", "com.spotify.music"},
        {"كاميرا", "__CAMERA__"}, {"كاميره", "__CAMERA__"}, {"camera", "__CAMERA__"},
        {"الاعدادات", "__SETTINGS__"}, {"اعدادات", "__SETTINGS__"}, {"settings", "__SETTINGS__"},
        {"المعرض", "__GALLERY__"}, {"جاليري", "__GALLERY__"}, {"الصور", "__GALLERY__"}, {"gallery", "__GALLERY__"}, {"photos", "__GALLERY__"},
        {"الرسايل", "__SMS__"}, {"رسايل", "__SMS__"}, {"messages", "__SMS__"}, {"sms", "__SMS__"},
        {"التليفون", "__DIALER__"}, {"الهاتف", "__DIALER__"}, {"phone", "__DIALER__"}, {"dialer", "__DIALER__"},
        {"المنبه", "__ALARM__"}, {"alarm", "__ALARM__"}, {"clock", "__ALARM__"},
        {"الحاسبه", "__CALC__"}, {"calculator", "__CALC__"},
        {"الموسيقي", "__MUSIC__"}, {"الاغاني", "__MUSIC__"}, {"music", "__MUSIC__"}
    };

    private static java.util.List<ApplicationInfo> appCache;
    private static long appCacheAt;
    /** The list of apps goes stale: something installed or removed is picked up within this. */
    private static final long CACHE_MS = 5 * 60 * 1000L;
    private static final java.util.HashMap<String, Hit> HITS = new java.util.HashMap<String, Hit>();

    /** Builds the app list before it is needed, so the first «افتح …» is not the slow one. */
    public static void warm(final Context c) {
        if (fresh()) return;
        new Thread(new Runnable() {
            public void run() { apps(c); }
        }).start();
    }

    private static boolean fresh() {
        return appCache != null && System.currentTimeMillis() - appCacheAt < CACHE_MS;
    }

    private static java.util.List<ApplicationInfo> apps(Context c) {
        if (fresh()) return appCache;
        try {
            appCache = c.getPackageManager().getInstalledApplications(0);
            appCacheAt = System.currentTimeMillis();
            HITS.clear();   // a hit may point at an app that is gone, and a new one may now match
        } catch (Throwable t) {
            if (appCache == null) appCache = new java.util.ArrayList<ApplicationInfo>();
        }
        return appCache;
    }

    /**
     * Short names are not guessed at: two letters apart on a four-letter name is a different app.
     * A long name may be a prefix of what is installed, or one or two letters off.
     */
    /** The package the table gives this name, or "". The table itself lives in AppTable, which is pure. */
    public static String knownPkg(String name) {
        return AppTable.pkgFor(name);
    }

    public static boolean matches(String name, String said) {
        if (name == null || said == null) return false;
        String a = ArabicText.normText(name).trim();
        String b = ArabicText.normText(said).trim();
        if (a.length() == 0 || b.length() == 0) return false;
        if (a.equals(b)) return true;
        if (b.length() < 3) return false;                      // «نت» or «ف» is not an app
        if (a.startsWith(b) && a.length() - b.length() <= 3) return true;   // «فيس» -> «فيسبوك»
        if (a.startsWith(b + " ")) return true;                             // «الآلة» -> «الآلة الحاسبة»
        if (b.length() < 4) return false;                      // one letter off a short name is another app
        // «الحساب» is not «الحاسبة» and «التلاجات» is not «التلاجة»: a word that is the name with a grammatical
        // ending after it is a different word, and opening it is a guess (17 December)
        if (KnownApps.endsOn(a, b) || KnownApps.endsOn(b, a)
                || KnownApps.pluralEnding(a, b) || KnownApps.pluralEnding(b, a)) return false;
        return ArabicText.near(a, b);
    }

    /** Forgets a name he said was wrong, so the dictionary stops opening it. */
    public static void forget(Context c, String spoken) {
        try {
            // the app list is what he opens by name: a save that failed silently leaves him with a stale map
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .remove(KEY_PICK + Apps.pronounce(c).fold(spoken)).commit();
        } catch (Throwable ignored) {
            Diagnostics.add("apps", "قايمة البرامج ماتحفظتش", "", 0, "failed", ignored.getClass().getSimpleName());
        }
    }

    /** Every learned name, so «ادخل جوا» can clear them all. */
    public static int forgetAll(Context c) {
        int n = 0;
        try {
            android.content.SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            android.content.SharedPreferences.Editor e = p.edit();
            for (String k : p.getAll().keySet()) {
                if (k != null && k.startsWith(KEY_PICK)) { e.remove(k); n++; }
            }
            e.commit();
        } catch (Throwable ignored) {
            Diagnostics.add("apps", "قايمة البرامج ماتحفظتش", "", 0, "failed", ignored.getClass().getSimpleName());
        }
        return n;
    }

    /** What the owner picked for a spoken name last time: opening apps is not a safety decision. */
    private static final String PREFS = "ingobia";
    private static final String KEY_PICK = "app_pick_";

    public static void remember(Context c, String spoken, String pkg, String label) {
        try {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_PICK + Apps.pronounce(c).fold(spoken), pkg + "\n" + label).commit();
        } catch (Throwable ignored) {
            Diagnostics.add("apps", "قايمة البرامج ماتحفظتش", "", 0, "failed", ignored.getClass().getSimpleName());
        }
    }

    private static Hit remembered(Context c, String spoken) {
        try {
            String v = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY_PICK + Apps.pronounce(c).fold(spoken), null);
            if (v == null) return null;
            int nl = v.indexOf('\n');
            if (nl <= 0) return null;
            String pkg = v.substring(0, nl);
            String label = v.substring(nl + 1);
            Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return null;      // uninstalled since: fall back to the normal lookup
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return new Hit(label, i);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Every installed app whose name fits, best first. */
    public static java.util.List<Hit> rank(Context c, String name) {
        java.util.List<Hit> out = new java.util.ArrayList<Hit>();
        if (name == null) return out;
        String q = ArabicText.normText(name).trim();
        if (q.length() == 0) return out;
        String bare = (q.startsWith("ال") && q.length() > 3) ? q.substring(2) : q;
        java.util.LinkedHashMap<String, Hit> seen = new java.util.LinkedHashMap<String, Hit>();
        for (int i = 0; i < KNOWN.length; i++) {
            if (matches(KNOWN[i][0], q) || matches(KNOWN[i][0], bare)) {
                Hit h = build(c, KNOWN[i][1], name);
                if (h != null) seen.put(KNOWN[i][1], h);
            }
        }
        try {
            PackageManager pm = c.getPackageManager();
            for (ApplicationInfo ai : apps(c)) {
                String label = String.valueOf(pm.getApplicationLabel(ai));
                if (matches(label, q) || matches(label, bare)) {
                    Intent i = pm.getLaunchIntentForPackage(ai.packageName);
                    if (i != null) {
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        seen.put(ai.packageName, new Hit(label, i));
                    }
                }
            }
        } catch (Throwable ignored) {
            Diagnostics.add("apps", "قايمة البرامج ماتحفظتش", "", 0, "failed", ignored.getClass().getSimpleName());
        }
        out.addAll(seen.values());
        return out;
    }

    public static Hit resolve(Context c, String name) {
        return resolve(c, name, true);
    }

    private static Hit resolve(Context c, String name, boolean mayLookAgain) {
        if (name == null) return null;
        String q = ArabicText.normText(name).trim();
        if (q.length() == 0) return null;
        Hit saved = remembered(c, name);
        if (saved != null) { HITS.put(q, saved); return saved; }
        if (HITS.containsKey(q)) return HITS.get(q);
        String bare = (q.startsWith("ال") && q.length() > 3) ? q.substring(2) : q;

        for (int i = 0; i < KNOWN.length; i++) {
            String key = KNOWN[i][0];
            if (matches(key, q) || matches(key, bare)) {
                Hit h = build(c, KNOWN[i][1], name);
                if (h != null) { HITS.put(q, h); return h; }
            }
        }
        try {
            PackageManager pm = c.getPackageManager();
            java.util.List<ApplicationInfo> apps = apps(c);
            for (ApplicationInfo ai : apps) {
                String label = String.valueOf(pm.getApplicationLabel(ai));
                if (matches(label, q) || matches(label, bare)) {
                    Intent i = pm.getLaunchIntentForPackage(ai.packageName);
                    if (i != null) {
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        Hit hit = new Hit(label, i);
                        HITS.put(q, hit);
                        return hit;
                    }
                }
            }
        } catch (Throwable ignored) {
            Diagnostics.add("apps", "قايمة البرامج ماتحفظتش", "", 0, "failed", ignored.getClass().getSimpleName());
        }
        // the app may have just been installed: look at the phone once more before saying no
        if (mayLookAgain && System.currentTimeMillis() - appCacheAt > 20000L) {
            appCache = null;
            return resolve(c, name, false);
        }
        return null;
    }

    /** The dictionary resolves a name to a package or a built-in token; this turns it into a launch. */
    public static Hit hitFor(Context c, String key, String spoken) {
        if (key == null || key.length() == 0) return null;
        Hit h = build(c, key, spoken);
        if (h == null) return null;
        // never hand back a package this phone does not have: opening one fails with a system error and
        // looks like the app is broken, when the truth is simply that the app is not installed
        if (installed(c, key)) return h;
        return null;
    }

    /** Whether that package is really on this phone. Capability tokens are ours, not packages. */
    public static boolean installed(Context c, String pkg) {
        if (pkg == null || pkg.length() == 0) return false;
        if (pkg.startsWith("__")) return true;
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static Hit build(Context c, String key, String spoken) {
        Intent i = null;
        String label = spoken;
        try {
            if (key.equals("__CAMERA__")) {
                i = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
                label = "الكاميرا";
            } else if (key.equals("__SETTINGS__")) {
                i = new Intent(Settings.ACTION_SETTINGS);
                label = "الإعدادات";
            } else if (key.equals("__DIALER__")) {
                i = new Intent(Intent.ACTION_DIAL);
                label = "التليفون";
            } else if (key.equals("__SMS__")) {
                i = new Intent(Intent.ACTION_MAIN);
                i.addCategory(Intent.CATEGORY_DEFAULT);
                i.setType("vnd.android-dir/mms-sms");
                label = "الرسائل";
            } else if (key.equals("__ALARM__")) {
                i = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
                label = "المنبه";
            } else if (key.equals("__GALLERY__")) {
                i = new Intent(Intent.ACTION_VIEW);
                i.setType("image/*");
                label = "الصور";
            } else if (key.equals("__CALC__")) {
                i = new Intent(Intent.ACTION_MAIN);
                i.addCategory("android.intent.category.APP_CALCULATOR");
                label = "الحاسبة";
            } else if (key.equals("__MUSIC__")) {
                i = new Intent(Intent.ACTION_MAIN);
                i.addCategory("android.intent.category.APP_MUSIC");
                label = "الموسيقى";
            } else {
                PackageManager pm = c.getPackageManager();
                i = pm.getLaunchIntentForPackage(key);
                if (i == null) return null;
                try {
                    label = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(key, 0)));
                } catch (Throwable ignored) {
            Diagnostics.add("apps", "قايمة البرامج ماتحفظتش", "", 0, "failed", ignored.getClass().getSimpleName());
        }
            }
        } catch (Throwable t) {
            return null;
        }
        if (i == null) return null;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return new Hit(label, i);
    }
}
