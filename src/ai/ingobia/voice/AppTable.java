package ai.ingobia.voice;

/**
 * The apps he names, and the packages they are. Pure: no phone needed, so the names are tested like any other rule.
 */
public final class AppTable {

    private AppTable() {
    }

    /** The package this name means, or "" when the table does not know it. */
    public static String pkgFor(String name) {
        if (name == null) return "";
        String n = NameSlot.norm(Normalize.of(name)).trim();
        if (n.length() == 0) return "";
        for (int i = 0; i < KNOWN.length; i++) {
            if (n.equals(NameSlot.norm(Normalize.of(KNOWN[i][0])))) return KNOWN[i][1];
        }
        return "";
    }

    static final String[][] KNOWN = {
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
}
