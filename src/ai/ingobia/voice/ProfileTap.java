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

    /** The connectors that put a place inside an app: «الملف الشخصي جوه فيسبوك», «الصفحة الشخصية في انستجرام». */
    static final String[] IN = {"جوه", "داخل", "في", "بتاع", "على"};

    /**
     * «الملف الشخصي جوه فيسبوك» as {app, place}: the place comes first, then the app it is inside.
     *
     * <p>Returns null when the sentence is not that shape, so nothing else changes for every other app name.
     */
    public static String[] split(String said) {
        if (said == null) return null;
        String t = said.trim().replaceAll("\\s+", " ");
        if (t.length() == 0) return null;
        String[] words = t.split(" ");
        // the longest profile wording first: «الصفحة الشخصية» is two words, «حسابي» one
        for (int take = Math.min(3, words.length - 1); take >= 1; take--) {
            StringBuilder head = new StringBuilder();
            for (int i = 0; i < take; i++) { if (i > 0) head.append(' '); head.append(words[i]); }
            if (!ProfileTarget.is(head.toString())) continue;
            if (words.length <= take + 1) return null;               // the place and nothing else
            String connector = words[take];
            boolean inside = false;
            for (int i = 0; i < IN.length; i++) if (IN[i].equals(connector)) inside = true;
            if (!inside) return null;
            StringBuilder app = new StringBuilder();
            for (int i = take + 1; i < words.length; i++) { if (app.length() > 0) app.append(' '); app.append(words[i]); }
            String a = app.toString().trim();
            return a.length() == 0 ? null : new String[]{a, ProfileTarget.NAME};
        }
        return null;
    }

    /**
     * A plan that opens an app and then asks for the profile is one visit: the second step is folded into the
     * first as its destination, so the runner opens the app once and presses the profile in it.
     */
    public static java.util.List<Action> merge(java.util.List<Action> steps) {
        if (steps == null || steps.size() < 2) return steps;
        java.util.List<Action> out = new java.util.ArrayList<Action>();
        for (int i = 0; i < steps.size(); i++) {
            Action a = steps.get(i);
            if (a != null && Action.OPEN.equals(a.verb) && ProfileTarget.is(a.target)
                    && !out.isEmpty() && Action.OPEN.equals(out.get(out.size() - 1).verb)
                    && !ProfileTarget.is(out.get(out.size() - 1).target)) {
                Action before = out.remove(out.size() - 1);
                java.util.List<String> args = new java.util.ArrayList<String>();
                args.add(Dest.PROFILE);
                out.add(new Action(Action.OPEN, before.target, args));
                continue;
            }
            out.add(a);
        }
        return out;
    }

    /** The step line for an open that carries the profile with it. */
    public static String lineFor(String appName, Action a) {
        if (a != null && Dest.PROFILE.equals(a.arg(0))) return line(appName);
        return "";
    }

    /** What he hears when the profile was reached, and the count the walk brought with it. */
    public static String reached(String appName, String walkSaid) {
        String w = walkSaid == null ? "" : walkSaid.trim();
        String base = "فتحت " + ProfileTarget.NAME + " في " + (appName == null ? "البرنامج" : appName.trim());
        return w.length() == 0 ? base : base + " — " + w;
    }

    /** What he hears when it could not be pressed: the place, the app, and the reason - never silence. */
    public static String stopped(String appName, String why) {
        String w = why == null || why.trim().length() == 0 ? "مالقيتوش على الشاشة" : why.trim();
        return "وقفت عند " + ProfileTarget.NAME + " في " + (appName == null ? "البرنامج" : appName.trim())
                + " — " + w;
    }

    /** Without the reading service nothing can be pressed, and that is said rather than tried blind. */
    public static String needService() {
        return "محتاج إذن الوصول عشان أدوس جوه البرنامج — افتح إنجوبيا وشغّله";
    }

    /** The chat list, in the words he uses for it. */
    static final String[] CHAT_WORDS = {"المحادثات", "محادثات", "الشات", "شات", "الرسائل", "رسائل",
            "الدردشة", "دردشة", "chats", "chat", "messages"};

    /** Which place inside the app these words name, or "" when they name none of them. */
    public static String destOf(String words) {
        if (words == null) return "";
        if (ProfileTarget.is(words)) return Dest.PROFILE;
        String t = NameSlot.norm(Normalize.of(words)).trim();
        for (int i = 0; i < CHAT_WORDS.length; i++) {
            if (t.equals(NameSlot.norm(Normalize.of(CHAT_WORDS[i])))) return Dest.CHAT;
        }
        return "";
    }

    /**
     * The same split as {@link #split}, but answering which place: {app, dest}. Null when the sentence is not
     * «place inside app», so every other app name behaves exactly as before.
     */
    public static String[] splitDest(String said) {
        if (said == null) return null;
        String t = said.trim().replaceAll("\\s+", " ");
        if (t.length() == 0) return null;
        String[] words = t.split(" ");
        for (int take = Math.min(3, words.length - 1); take >= 1; take--) {
            StringBuilder head = new StringBuilder();
            for (int i = 0; i < take; i++) { if (i > 0) head.append(' '); head.append(words[i]); }
            String dest = destOf(head.toString());
            if (dest.length() == 0) continue;
            if (words.length <= take + 1) return null;
            String connector = words[take];
            boolean inside = false;
            for (int i = 0; i < IN.length; i++) if (IN[i].equals(connector)) inside = true;
            if (!inside) return null;
            StringBuilder app = new StringBuilder();
            for (int i = take + 1; i < words.length; i++) { if (app.length() > 0) app.append(' '); app.append(words[i]); }
            String a = app.toString().trim();
            return a.length() == 0 ? null : new String[]{a, dest};
        }
        return null;
    }

    /** The line before it happens: which place, in which app. */
    public static String planLine(String dest, String appName) {
        return "هيفتح " + Dest.name(dest) + " في " + (appName == null ? "البرنامج" : appName.trim());
    }

    /** What he hears when any place inside an app was reached. */
    public static String reachedFor(String dest, String appName, String walkSaid) {
        String place = Dest.name(dest);
        String w = walkSaid == null ? "" : walkSaid.trim();
        String base = "فتحت " + place + " في " + (appName == null ? "البرنامج" : appName.trim());
        return w.length() == 0 ? base : base + " — " + w;
    }

    /** What he hears when the place could not be pressed. */
    public static String stoppedFor(String dest, String appName, String why) {
        String place = Dest.name(dest);
        String w = why == null || why.trim().length() == 0 ? "مالقيتوش على الشاشة" : why.trim();
        return "وقفت عند " + place + " في " + (appName == null ? "البرنامج" : appName.trim()) + " — " + w;
    }
}
