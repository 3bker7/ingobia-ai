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
    private static final java.util.HashMap<String, Hit> HITS = new java.util.HashMap<String, Hit>();

    /** Builds the app list before it is needed, so the first «افتح …» is not the slow one. */
    public static void warm(final Context c) {
        if (appCache != null) return;
        new Thread(new Runnable() {
            public void run() {
                try { appCache = c.getPackageManager().getInstalledApplications(0); } catch (Throwable ignored) { }
            }
        }).start();
    }

    public static Hit resolve(Context c, String name) {
        if (name == null) return null;
        String q = ArabicText.normText(name).trim();
        if (q.length() == 0) return null;
        if (HITS.containsKey(q)) return HITS.get(q);
        String bare = (q.startsWith("ال") && q.length() > 3) ? q.substring(2) : q;

        for (int i = 0; i < KNOWN.length; i++) {
            String key = KNOWN[i][0];
            if (key.equals(q) || key.equals(bare) || ArabicText.near(key, bare)) {
                Hit h = build(c, KNOWN[i][1], name);
                if (h != null) { HITS.put(q, h); return h; }
            }
        }
        try {
            PackageManager pm = c.getPackageManager();
            java.util.List<ApplicationInfo> apps = appCache;
            if (apps == null) {
                apps = pm.getInstalledApplications(0);
                appCache = apps;
            }
            for (ApplicationInfo ai : apps) {
                String label = ArabicText.normText(String.valueOf(pm.getApplicationLabel(ai)));
                if (label.equals(q) || label.equals(bare) || ArabicText.near(label, bare)) {
                    Intent i = pm.getLaunchIntentForPackage(ai.packageName);
                    if (i != null) {
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        Hit hit = new Hit(String.valueOf(pm.getApplicationLabel(ai)), i);
                        HITS.put(q, hit);
                        return hit;
                    }
                }
            }
        } catch (Throwable ignored) { }
        return null;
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
                } catch (Throwable ignored) { }
            }
        } catch (Throwable t) {
            return null;
        }
        if (i == null) return null;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return new Hit(label, i);
    }
}
