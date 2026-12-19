package ai.ingobia.voice;

/**
 * «اقفل الشاشة»: the same thing the power button does (owner's decision, 19 December, through the parent).
 *
 * <p>The line that separates this from what the app refuses: changing a lock setting - the PIN, the fingerprint, the
 * time before the screen locks - stays forbidden (`SettingsSafe.REFUSED`). Locking the screen now changes no setting and
 * takes no secret; it is the power button said out loud.
 *
 * <p>The words are narrow on purpose: «اقفل الشاشة»، «اقفل التليفون»، «اقفل الجهاز»، «اقفل الموبايل». A bare «اقفل» is
 * not here - it is also how he closes an app or cancels a reminder.
 */
public final class LockNow {

    /** Said once, the first time, when the permission is not on. The app never asks for it by itself. */
    public static final String NEEDS_ADMIN =
            "محتاج إذن مدير الجهاز من إيدك مرة واحدة — من إعدادات التليفون: الأمان، مديري الجهاز، وفعّل إنجوبيا";

    /**
     * Said next to the permission, in the same breath (owner's order, 19 December): it is optional, it is taken back from
     * the same screen, and it has to be taken back before the app can be uninstalled. A permission that quietly keeps a
     * man from removing an app he does not want is the worst first-use experience there is.
     */
    public static final String ADMIN_NOTE =
            "الإذن ده اختياري — بيتلغي من نفس الشاشة (مديري الجهاز) في أي وقت، ولازم يتلغي قبل ما تشيل التطبيق";
    public static final String LOCKED = "قفلت الشاشة";
    public static final String CANNOT = "مش قادر أقفل، محتاج إذن من إعدادات التليفون";
    /** A lock setting was asked for: refused, and named. */
    public static final String NOT_SETTINGS = "البصمة ورمز القفل ومهلة القفل مش من شغلي — دول إعدادات بتاعتك";

    private LockNow() { }

    /** True when the sentence asks the screen to be locked now. */
    public static boolean asks(String said) {
        if (said == null) return false;
        String t = " " + NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", " ") + " ";
        t = t.replaceAll("\\s+", " ");
        boolean shut = has(t, "اقفل") || has(t, "أقفل") || has(t, "اقفلى") || has(t, "قفل");
        boolean screen = has(t, "الشاشه") || has(t, "الشاشة") || has(t, "التليفون") || has(t, "الجهاز")
                || has(t, "الموبايل") || has(t, "التلفون") || has(t, "الموبايلي");
        return shut && screen;
    }

    /** True when the sentence is about a lock setting, which is refused by name. */
    public static boolean touchesSettings(String said) {
        String t = " " + NameSlot.norm(Normalize.of(said)) + " ";
        t = t.replaceAll("\\s+", " ");
        return has(t, "البصمه") || has(t, "البصمة") || has(t, "بصمه") || has(t, "بصمة")
                || has(t, "بالبصمه") || has(t, "بالبصمة") || has(t, "بالوجه")
                || has(t, "الرمز") || has(t, "رمز") || has(t, "pin") || has(t, "كلمه") || has(t, "كلمة")
                || has(t, "مهله") || has(t, "مهلة");
    }

    static boolean has(String spaced, String word) {
        return (" " + spaced.trim() + " ").indexOf(" " + word + " ") >= 0;
    }
}
