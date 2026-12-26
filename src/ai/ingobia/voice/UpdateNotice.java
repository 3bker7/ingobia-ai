package ai.ingobia.voice;

/**
 * What the app says about its own update, in his words.
 *
 * <p>Ahmed, 16 December: an update that exists and is not said out loud is an update he never gets, and an app
 * that says «بيحدّث» without checking is lying to him. So every sentence here has one fact behind it: the version
 * on the phone, the version on the site, or the version the phone says it is running after an install.
 */
public final class UpdateNotice {

    private UpdateNotice() { }

    /** How often a running app asks again. Long enough not to be noise, short enough not to miss a release. */
    public static final long EVERY_MS = 6L * 60L * 60L * 1000L;

    /** The line on the update card when there is something newer: the version and the one button under it. */
    public static String banner(String newestName, int newestCode) {
        String n = newestName == null || newestName.trim().length() == 0 ? "" : newestName.trim();
        String v = n.length() > 0 ? n : String.valueOf(newestCode);
        return "فيه تحديث جديد: " + v + " — دوس الزرار اللي تحت";
    }

    /** Nothing newer: said plainly, so «مفيش تحديث» is never silence. */
    /**
     * «عندك أحدث نسخة.» — and the number is NOT repeated here (main, 23 December: one version visible anywhere).
     *
     * <p>The update card already prints «الإصدار 8.109 (441)» one line above this, so saying «عندك أحدث نسخة: 8.109»
     * put the same version on the same card twice - which is what he saw and complained about. The number belongs
     * in one place; this line says the state.
     */
    public static String upToDate(String mineName) {
        return "عندك أحدث نسخة.";
    }

    /** No network is not a failure of the app: it says so and keeps working. */
    public static String noNet() {
        return "مفيش نت دلوقتي — التحديث محتاج نت، والبرنامج شغال من غيره";
    }

    /**
     * After an install: the phone's own version against the version that was downloaded.
     *
     * <p>Empty when they match, because there is nothing to report and he does not need a sentence. A mismatch is
     * said with both numbers, since «حدّثت» that did not happen is exactly the sentence he cannot check himself.
     */
    public static String afterInstall(int target, String targetName, int running, String runningName) {
        if (target <= 0) return "";
        if (running >= target) return "";
        String want = targetName == null || targetName.trim().length() == 0 ? String.valueOf(target) : targetName.trim();
        String got = runningName == null || runningName.trim().length() == 0 ? String.valueOf(running) : runningName.trim();
        return "نزّلت " + want + " بس اللي شغال دلوقتي " + got + " — التحديث ماحصلش، جرّب تاني";
    }

    /**
     * Which way the update comes and how much of his data it costs, said before anything is downloaded: the small
     * patch when the site published one for the version on his phone, the whole file when it did not - and the first
     * update from an old version has no patch, so the card says the whole file out loud instead of promising a small
     * one that does not exist (Ahmed, 20 December).
     */
    public static String how(int installedCode, int patchFromCode, boolean patchListed, long patchSize, long apkSize) {
        String whole = apkSize > 0 ? "الملف الكامل " + megabytes(apkSize) : "الملف الكامل";
        if (!patchListed) return "مفيش رقعة منشورة — هينزل " + whole;
        if (installedCode <= 0) return "هينزل " + whole;
        if (patchFromCode != installedCode) {
            // the patch on the site is made from another version: the whole file is the only way, and it is said
            return "مفيش رقعة لنسختك — هينزل " + whole;
        }
        return patchSize > 0 ? "تحديث صغير " + kilobytes(patchSize) : "تحديث صغير";
    }

    /** Bytes as the words he reads: «١٤ ميجا» or «٦٨٥ كيلو». */
    public static String megabytes(long bytes) {
        if (bytes <= 0) return "";
        if (bytes >= 1024L * 1024L) return digits(bytes / (1024L * 1024L)) + " ميجا";
        return kilobytes(bytes);
    }

    public static String kilobytes(long bytes) {
        if (bytes <= 0) return "";
        return digits(bytes / 1024L) + " كيلو";
    }

    /** A count in his own digits. */
    static String digits(long n) {
        String s = String.valueOf(n);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('\u0660' + (c - '0')) : c);
        }
        return b.toString();
    }

    /** The one line he hears when the update did not finish, with the reason the app already knows. */
    public static String failed(String why) {
        String w = why == null || why.trim().length() == 0 ? "مالقيتش السبب" : why.trim();
        return "التحديث ماحصلش: " + w;
    }

    /**
     * A download that arrived damaged, in his words, and the one retry before the browser.
     *
     * <p>main, 27 December: «إعادة محاولة واحدة على الأقل قبل الرسالة النهائية» - «الملف اللي نزل مش سليم، هجرّب تاني»
     * and then, if the second attempt also fails, «مش قادر أنزّل التحديث دلوقتي — جرّب من المتصفح». The button stays
     * «جرّب تاني» in both, because a man on a metered Egyptian connection should not be told to download fifteen
     * megabytes by hand after the first failure.
     */
    public static final String RETRY_AGAIN = "الملف اللي نزل مش سليم، هجرّب تاني";
    public static final String RETRY_GIVE_UP = "مش قادر أنزّل التحديث دلوقتي — جرّب من المتصفح";
    public static final String RETRY_BUTTON = "جرّب تاني";

    /**
     * The same address with the time in it, so a cache cannot answer with yesterday's copy.
     *
     * <p>main, 27 December: «كاش-باستر على المانيفست ورابط الـAPK — وقت التحميل نفسه في الرابط». Measured today: four
     * different releases downloaded from the site in one burst came back as the same bytes, so the CDN can serve a
     * stale file to a request that already asked for no caching. The stamp is what the CDN cannot argue with.
     */
    public static String stamped(String url, long nowMs) {
        if (url == null) return "";
        String u = url.trim();
        if (u.length() == 0) return "";
        return u + (u.indexOf('?') >= 0 ? "&" : "?") + "x=" + nowMs;
    }

    /** One automatic retry: the first failure retries, the second one stops and says where else to go. */
    public static boolean retryAfter(int failures) {
        return failures <= 1;
    }

    /** What he reads after this many failed attempts. */
    public static String attempt(int failures) {
        return retryAfter(failures) ? RETRY_AGAIN : RETRY_GIVE_UP;
    }

    /** True when a check is due, so a running app asks again without asking every second. */
    public static boolean due(long lastCheckMs, long nowMs) {
        if (lastCheckMs <= 0) return true;
        return nowMs - lastCheckMs >= EVERY_MS;
    }
}
