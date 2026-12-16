package ai.ingobia.voice;

/**
 * «الصفحة الشخصية» is a place inside an app, never the name of an app.
 *
 * <p>Ahmed, 16 December: «افتح فيسبوك لايت وافتح الصفحة الشخصية» was read as two apps, the second one heard as
 * «السلامة الشخصية», and the app went looking for a program with that name and found none. These words are
 * recognised here so nothing downstream treats them as a package name.
 */
public final class ProfileTarget {

    /** What he calls it, including the shape the recogniser hands over when it mishears it. */
    static final String[] WORDS = {"الصفحة الشخصية", "السلامة الشخصية", "صفحتي", "حسابي", "البروفايل",
            "بروفايلي", "الملف الشخصي", "ملفي الشخصي", "بروفايل", "profile", "my profile", "my account"};

    /** What each app shows it as, so a tap can look for the right label. */
    public static final String NAME = "الملف الشخصي";

    private ProfileTarget() {
    }

    /** True when the words name the profile place rather than a program. */
    public static boolean is(String target) {
        if (target == null) return false;
        String t = NameSlot.norm(Normalize.of(target)).trim();
        if (t.length() == 0) return false;
        for (int i = 0; i < WORDS.length; i++) {
            if (t.equals(NameSlot.norm(Normalize.of(WORDS[i])))) return true;
        }
        return false;
    }

    /** The sentence when it is used as an app name: it says what it is and what to say instead. */
    public static String sentence(String target) {
        String t = target == null ? "" : target.trim();
        return "«" + t + "» دي حتة جوه البرنامج مش برنامج — قول «افتح " + NAME + " جوه فيسبوك» أو «افتح " + NAME + "»";
    }
}
