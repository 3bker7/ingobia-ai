package ai.ingobia.voice;

/**
 * A setting, not an app (owner's fourth list, R41/R21, 19 December).
 *
 * <p>«افتح الشحن السريع» and «افتح الإشعارات» are not app names, and the app used to go looking for an app with that
 * name. They are settings, and they are answered as settings: the phone's own screen opens, or the app says the phone
 * does not have that setting.
 *
 * <p>The exception that keeps the 34 held-out rows intact: «افتح الإشعارات في الانستجرام» is the notification settings
 * <em>inside</em> an app - a section, not this phone's settings - and it is left to the section reading.
 */
public final class Setting {

    public static final String FAST_CHARGE = "fastcharge";
    public static final String NOTIFICATIONS = "notifications";

    /** Said when the phone has no such setting. Never silence, never a made-up screen. */
    public static final String NOT_FOUND = "مش لاقي الإعداد ده على التليفون ده";

    private Setting() { }

    /**
     * The setting this sentence opens, or "" when it is not a setting. A name inside an app («في الانستجرام») is not
     * this rule's business.
     */
    public static String of(String said) {
        if (said == null) return "";
        String t = " " + NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", " ") + " ";
        t = t.replaceAll("\\s+", " ");
        boolean open = has(t, "افتح") || has(t, "فتح") || has(t, "روح") || has(t, "وديني") || has(t, "وريني")
                || has(t, "هات") || has(t, "شوف") || has(t, "open");
        if (!open) return "";
        // inside an app is a section, not a setting: «افتح الإشعارات في الانستجرام»
        if (has(t, "في") || has(t, "جوه") || has(t, "داخل") || has(t, "على")) return "";
        if ((has(t, "الشحن") && (has(t, "السريع") || has(t, "سريع"))) || has(t, "fast")) return FAST_CHARGE;
        if (has(t, "الاشعارات") || has(t, "الإشعارات") || has(t, "اشعارات") || has(t, "إشعارات")) return NOTIFICATIONS;
        return "";
    }

    static boolean has(String spaced, String word) {
        return (" " + spaced.trim() + " ").indexOf(" " + word + " ") >= 0;
    }
}
