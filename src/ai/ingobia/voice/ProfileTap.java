package ai.ingobia.voice;

/**
 * «افتح الملف الشخصي جوه فيسبوك»: which label to press inside which app, and what to say when there is nothing
 * to press yet.
 *
 * <p>Ahmed, 16 December: «افتح فيسبوك لايت وافتح الصفحة الشخصية» became two app names and the second one was
 * looked up as a program. The profile is a place inside the app that was just opened, and the label is the one
 * that app uses - «الملف الشخصي» for Facebook, Instagram and TikTok, «حسابي» for others.
 */
public final class ProfileTap {

    /** What the step is, in his words, before anything is pressed. */
    public static String line(String appName) {
        String app = appName == null || appName.trim().length() == 0 ? "البرنامج" : appName.trim();
        return "هيفتح " + ProfileTarget.NAME + " في " + app;
    }

    /** The label to look for on the screen, in the app's own words. */
    public static String label(String pkg) {
        String l = AppMap.term(pkg, ProfileTarget.NAME);
        return l == null || l.trim().length() == 0 ? ProfileTarget.NAME : l.trim();
    }

    /** True when this plan opens an app and then asks for the profile: the two are one visit, not two apps. */
    public static boolean followsOpen(java.util.List<Action> steps, int index) {
        if (steps == null || index <= 0 || index >= steps.size()) return false;
        Action before = steps.get(index - 1);
        Action here = steps.get(index);
        if (before == null || here == null) return false;
        return Action.OPEN.equals(before.verb) && Action.OPEN.equals(here.verb) && ProfileTarget.is(here.target);
    }

    /** The sentence when the app is not open yet, so nothing can be pressed. */
    public static String needApp() {
        return "افتح البرنامج الأول وبعدها أفتحلك " + ProfileTarget.NAME;
    }
}
