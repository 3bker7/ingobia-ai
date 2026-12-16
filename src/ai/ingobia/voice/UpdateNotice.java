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
    public static String upToDate(String mineName) {
        String n = mineName == null || mineName.trim().length() == 0 ? "" : mineName.trim();
        return "عندك أحدث نسخة" + (n.length() > 0 ? ": " + n : "");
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

    /** The one line he hears when the update did not finish, with the reason the app already knows. */
    public static String failed(String why) {
        String w = why == null || why.trim().length() == 0 ? "مالقيتش السبب" : why.trim();
        return "التحديث ماحصلش: " + w;
    }

    /** True when a check is due, so a running app asks again without asking every second. */
    public static boolean due(long lastCheckMs, long nowMs) {
        if (lastCheckMs <= 0) return true;
        return nowMs - lastCheckMs >= EVERY_MS;
    }
}
