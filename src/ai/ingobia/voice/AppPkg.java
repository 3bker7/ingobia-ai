package ai.ingobia.voice;

/**
 * The program a spoken name opens, and the one table of names the phone reads.
 *
 * <p>Main, 26 December: the release gate found «يوتيوب ميت» answering «مش لاقيها». The mirror resolved names from the
 * shipped registry (`assets/apps.tsv`, eighty-four names) and the phone resolved them from a fifteen-name hand list,
 * so a name he says, that the app ships, could not be opened: a mirror that lies and a name the app does not know.
 * There is one resolver now, and it asks three tables in order:
 *
 * <ol>
 *   <li>the hand table in {@link AppTable}, whose packages were read off real phones;</li>
 *   <li>this class's own list, which is the one the launcher reads («تويتر» and «بلاي ستور» live here);</li>
 *   <li>the shipped registry, which has ninety names to the hand table's fifteen.</li>
 * </ol>
 *
 * <p>Pure, so the answer is measured on a computer without a device - and so the app and the measurement ask the
 * same function instead of two.
 */
public final class AppPkg {

    /** The launcher's own names: what a spoken name becomes, including the system screens this app opens itself. */
    public static final String[][] LAUNCHER = {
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

    /**
     * WHERE THE SHIPPED SEED HAS THE WRONG PACKAGE (main, 26 December: «البذرة بتقول com.telegram.messenger وده غلط…
     * ده مش خلاف نِظَري، ده أمر من أوامر أحمد بيقع»). The seed is generated data and one of its rows carries a
     * package no phone answers; the hand tables carry the one that does. Correcting it here rather than in the seed
     * keeps the frozen corpus frozen - the generator picks names by package, so editing the seed moves heldout.tsv -
     * and every reader of the registry gets the right answer, not only this resolver.
     *
     * <p>Every disagreement between the seed and the hand tables is listed here; AppTableNamesTest recomputes the
     * list from the two tables and fails if one is missing, so this cannot quietly go stale.
     *
     * <p>Columns: the name | the package the seed has | the package a phone answers | why.
     */
    public static final String[][] SEED_FIX = {
        {"تليجرام", "com.telegram.messenger", "org.telegram.messenger",
            "Telegram's own package is org.telegram.messenger; com.telegram.messenger is a guess no phone answers"},
    };

    /** The package the seed should have given this name: the correction when it has one, otherwise the seed's own. */
    public static String corrected(String name, String seedPkg) {
        String n = name == null ? "" : name.trim();
        for (int i = 0; i < SEED_FIX.length; i++) {
            if (n.equals(SEED_FIX[i][0]) && seedPkg != null && seedPkg.equals(SEED_FIX[i][1])) return SEED_FIX[i][2];
        }
        return seedPkg == null ? "" : seedPkg;
    }

    /**
     * What he hears when the program he named is not on the phone (main, 26 December): «مش لاقي برنامج اسمه «وي» على
     * التليفون» - the name he said, the place it is missing from, and that it is missing. One line, one place, pure,
     * so the two paths that can fail to open a program cannot say two different things and the guard can read it.
     */
    public static String notFound(String name) {
        String n = name == null ? "" : name.trim();
        if (n.length() == 0) return "مش لاقي البرنامج ده على التليفون";
        return "مش لاقي برنامج اسمه «" + n + "» على التليفون";
    }

    private AppPkg() { }

    /** The package this name opens, or "" when no table knows it. */
    public static String of(String name) {
        if (name == null) return "";
        String p = AppTable.pkgFor(name);
        if (p != null && p.length() > 0) return p;
        String n = NameSlot.norm(Normalize.of(name)).trim();
        if (n.length() > 0) {
            for (int i = 0; i < LAUNCHER.length; i++) {
                if (n.equals(NameSlot.norm(Normalize.of(LAUNCHER[i][0])).trim())) return LAUNCHER[i][1];
            }
        }
        String fromList = KnownApps.pkg(name);
        return fromList == null ? "" : fromList;
    }
}
