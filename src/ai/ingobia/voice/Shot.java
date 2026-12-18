package ai.ingobia.voice;

/**
 * «خد لقطة شاشة»: the screen, saved as a picture (owner's fifth list, 19 December).
 *
 * <p>The words are read here, off the phone, and the taking is done by the accessibility service that is already running
 * (Android 11 and up: {@code AccessibilityService.takeScreenshot}). The three answers are all honest: the picture is
 * taken, or the phone's version cannot do it, or the access permission is not on - and the app says which.
 */
public final class Shot {

    public static final String TAKING = "باخد اللقطة";
    public static final String DONE = "خدت اللقطة وحفظتها في الصور";
    public static final String FAILED = "مقدرتش آخد اللقطة";
    public static final String OLD = "نسخة أندرويد دي مش بتسمح بلقطة من غير ما تمسك الشاشة";
    public static final String NO_ACCESS = "محتاج إذن الوصول عشان آخد لقطة — من إعدادات التسهيل";

    private Shot() { }

    /** True when the sentence asks for the screen as a picture. Whole words only. */
    public static boolean asks(String said) {
        if (said == null) return false;
        String t = " " + NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", " ") + " ";
        t = t.replaceAll("\\s+", " ");
        // the words arrive with the article taken off by the normaliser, so «الشاشة» is «شاشه» here
        if (has(t, "سكرينشوت") || has(t, "screenshot")) return true;
        if (has(t, "سكرين") && has(t, "شوت")) return true;
        boolean shot = has(t, "لقطه") || has(t, "لقطة") || has(t, "صوره") || has(t, "صورة") || has(t, "صور");
        boolean screen = has(t, "شاشه") || has(t, "شاشة") || has(t, "الشاشه") || has(t, "الشاشة")
                || has(t, "سين") || has(t, "السين") || has(t, "screen");
        return shot && screen;
    }

    static boolean has(String spaced, String word) {
        return (" " + spaced.trim() + " ").indexOf(" " + word + " ") >= 0;
    }
}
