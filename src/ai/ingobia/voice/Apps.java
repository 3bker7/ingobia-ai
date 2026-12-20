package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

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

    /** What the local engine is allowed to hear: his own commands and the apps in the dictionary. */
    public static java.util.List<String> grammarPhrases(Context c) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        String[] fixed = {"اتصل", "كلم", "رن على", "افتح", "شغل", "قفل", "انشر حالة", "ابعت رسالة",
                "ابعت واتس", "دور على", "ابحث عن", "مين كلمني", "المكالمات اللي مردتش عليها"};
        for (int i = 0; i < fixed.length; i++) out.add(fixed[i]);
        try {
            java.util.List<AppDictionary.App> apps = dictionary(c).apps();
            for (int i = 0; i < apps.size(); i++) {
                String name = apps.get(i).label();
                if (name == null || name.length() == 0) continue;
                out.add(name);
                out.add("افتح " + name);
                out.add("ادخل " + name);
            }
        } catch (Throwable t) {
            Trail.add(c, "جمل المحرك مش متاحة: " + t.getClass().getSimpleName());
        }
        if (RuntimeDictionary.hitCap(out)) {
            // the tail was cut: say it instead of dropping contacts in silence
            Trail.add(c, "قاموس المحرك وصل السقف (" + out.size() + ") — ناس زيادة مش هتتسمع");
            Diagnostics.add("engine", "vosk", "", 0, "cap", out.size() + " phrases");
        }
        return out;
    }

    /** Which engine the owner picked. Vosk unless he chose otherwise; never switches by itself. */
    public static String chosenEngine(Context c) {
        try {
            return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("engine", EnginePick.VOSK);
        } catch (Throwable t) {
            return EnginePick.VOSK;
        }
    }

    /**
     * True only when the local engine is the one that will really listen: he chose it AND its pack is
     * on the phone. The screen and the microphone both read this, so they cannot say different things.
     */
    public static boolean localEngineActive(Context c) {
        return EnginePick.VOSK.equals(chosenEngine(c)) && VoskPack.ready(c);
    }

    /** One-time cleanup of names learned by the old path before 5.3 (kept under a different key). */
    public static void cleanOldLearnedNames(Context c) {
        try {
            android.content.SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (p.getBoolean("learned_cleanup_53", false)) return;
            int n = 0;
            android.content.SharedPreferences.Editor e = p.edit();
            for (String k : p.getAll().keySet()) {
                if (k != null && k.startsWith(KEY_PICK)) { e.remove(k); n++; }
            }
            e.putBoolean("learned_cleanup_53", true).commit();
            Trail.add(c, "تنضيف مرة واحدة: اتمسح " + n + " اسم متعلم قديم");
            Diagnostics.add("apps", "cleanup", "", 0, n + " removed", "أسماء من 5.1");
        } catch (Throwable t) {
            Trail.add(c, "تنضيف الأسماء القديمة وقع: " + t.getClass().getSimpleName());
        }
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

    /**
     * The generated app-name table, loaded from the APK's own assets once and kept. It is a second opinion, not a
     * replacement: the dictionary decides first, and the catalogue only answers when the dictionary could not,
     * because a name he says may be one the dictionary never learned.
     */
    private static AppNames catalogue;

    /** Loads the app-name table now instead of on the first sentence that needs it, so the parser has it. */
    public static void prewarm(Context c) {
        catalogue(c);
    }

    private static synchronized AppNames catalogue(Context c) {
        if (catalogue != null) return catalogue;
        java.io.InputStream v = null, m = null;
        try {
            v = c.getAssets().open("apps.tsv");
            try { m = c.getAssets().open("app-ambiguous.tsv"); } catch (Throwable ignored) { }
            catalogue = AppNames.load(v, m);
            // the parser needs the same table: a bare app name with no verb in front of it is a request to open it
            CommandParser.setAppNames(catalogue);
            // and the entry rule needs it too. KnownApps is what says «a name he says on its own is the app» and what
            // finds a name the recogniser mangled by a letter; the tests loaded it and the app never did, so on the
            // phone `loaded()` was false and every one of those rules was dead while the mirror measured them working
            // (17 December). It reads the same table, from its own stream, once.
            java.io.InputStream k = null;
            try {
                if (!KnownApps.loaded()) {
                    k = c.getAssets().open("apps.tsv");
                    KnownApps.load(k);
                }
            } catch (Throwable t) {
                Trail.add(c, "جدول الأسماء اللي الباب بيقرا منه مش قادر يتقرا: " + t.getClass().getSimpleName());
            } finally {
                if (k != null) try { k.close(); } catch (Throwable ignored) { }
            }
            // the places inside an app, from the phone's own asset: `Sections.shipped()` reads a computer path, so on
            // the phone the table was empty and every section rule was dead (found 20 December, after a section fix
            // measured 896 of 1104 on the computer and could not have moved on the phone)
            java.io.InputStream sec = null;
            try {
                sec = c.getAssets().open("sections.tsv");
                Sections.load(sec);
                if (Sections.shipped().size() == 0) Trail.add(c, "جدول الأقسام فاضي — اتأكد من assets/sections.tsv");
            } catch (Throwable t) {
                Trail.add(c, "جدول الأقسام مش قادر يتقرا: " + t.getClass().getSimpleName());
            } finally {
                if (sec != null) try { sec.close(); } catch (Throwable ignored) { }
            }
            if (catalogue.size() == 0) Trail.add(c, "جدول أسماء البرامج فاضي — اتأكد من assets/apps.tsv");
        } catch (Throwable t) {
            Trail.add(c, "جدول أسماء البرامج مش قادر يتقرا: " + t.getClass().getSimpleName());
            catalogue = AppNames.empty();
        } finally {
            if (v != null) try { v.close(); } catch (Throwable ignored) { }
            if (m != null) try { m.close(); } catch (Throwable ignored) { }
        }
        return catalogue;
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

    /**
     * Who does this job on this phone, right now.
     *
     * A browser is whoever answers an https page; a file manager is whoever answers a documents request. Asking
     * the phone is the only answer that survives a phone without Chrome, and it is preferred over any table row,
     * because the table can only name the apps somebody wrote down.
     */
    static String rolePackage(Context c, int role) {
        if (c == null || role == RoleWords.NONE) return "";
        try {
            PackageManager pm = c.getPackageManager();
            Intent i;
            if (role == RoleWords.BROWSER) {
                // a real address, not a placeholder: this intent only asks which app takes a web link, but a
                // destination that does not exist has no business being in the app at all
                i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://3bker7.github.io/ingobia-ai/"));
                i.addCategory(Intent.CATEGORY_BROWSABLE);
            } else if (role == RoleWords.FILES) {
                i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
            } else {
                return "";
            }
            ResolveInfo r = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (r == null || r.activityInfo == null) return "";
            String pkg = r.activityInfo.packageName;
            return installedAndLaunchable(c, pkg) ? pkg : "";
        } catch (Throwable t) {
            return "";
        }
    }

    /** Installed and has something to launch: a row that names a package is not proof that it is on this phone. */
    static boolean installedAndLaunchable(Context c, String pkg) {
        if (c == null || pkg == null || pkg.length() == 0) return false;
        try {
            PackageManager pm = c.getPackageManager();
            pm.getPackageInfo(pkg, 0);
            return pm.getLaunchIntentForPackage(pkg) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    /** The ladder, plus the one line that says what he said, what it understood and what it chose. */
    public static AppDictionary.Answer resolve(Context c, String said) {
        long t0 = System.currentTimeMillis();
        /* a job word is answered by the phone before any table is consulted: «المتصفح» is not an app name */
        int role = RoleWords.role(said);
        if (role != RoleWords.NONE) {
            String pkg = rolePackage(c, role);
            if (pkg.length() > 0) {
                String label = pkg;
                try { label = String.valueOf(c.getPackageManager().getApplicationLabel(
                        c.getPackageManager().getApplicationInfo(pkg, 0))); } catch (Throwable ignored) { }
                AppDictionary.Answer byRole = new AppDictionary.Answer(AppDictionary.OPEN, pkg, label,
                        new ArrayList<AppDictionary.Installed>(),
                        "بالوظيفة: «" + said + "» → " + label + " (" + pkg + ")");
                Trail.add(c, byRole.line);
                return byRole;
            }
            Trail.add(c, "مفيش تطبيق على الجهاز بيعمل «" + said + "»");
        }
        AppDictionary.Answer an;
        try {
            an = dictionary(c).match(said, installed(c), learned(c));
        } catch (Throwable t) {
            Diagnostics.add("apps", "dictionary", said == null ? "" : said,
                    System.currentTimeMillis() - t0, "error", t.getClass().getSimpleName());
            Trail.add(c, "قاموس البرامج وقع: " + t.getClass().getSimpleName());
            return null;
        }
        if (an == null || an.kind != AppDictionary.OPEN) {
            AppDictionary.Answer viaCatalogue = fromCatalogue(c, said);
            if (viaCatalogue != null) an = viaCatalogue;
        }
        long ms = System.currentTimeMillis() - t0;
        String decision = an.kind == AppDictionary.OPEN ? "open"
                : an.kind == AppDictionary.CHOOSE ? "choose" : "none";
        Diagnostics.add("apps", "dictionary", said == null ? "" : said, ms, decision, an.line);
        Trail.add(c, an.line);
        return an;
    }

    /**
     * What the generated name table says, when the dictionary could not. Two rules: the app has to be installed,
     * and identity is the package name, never the label, because an installed app can call itself anything.
     */
    private static AppDictionary.Answer fromCatalogue(Context c, String said) {
        try {
            AppNames.Answer a = catalogue(c).find(said);
            if (a == null || !a.found() || a.app.pkg.length() == 0) return null;
            if (!isInstalled(c, a.app.pkg)) {
                Trail.add(c, "الجدول قال " + a.app.pkg + " بس مش متثبت على الجهاز");
                return null;
            }
            return new AppDictionary.Answer(AppDictionary.OPEN, a.app.pkg, a.app.name(),
                    new ArrayList<AppDictionary.Installed>(),
                    "الجدول: «" + said + "» → " + a.app.name() + " (" + a.app.pkg + ")");
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean isInstalled(Context c, String pkg) {
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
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
