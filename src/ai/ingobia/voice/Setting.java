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
    // THE SCREENS THE PHONE PUBLISHES FOR THE THINGS A VOICE CANNOT SWITCH (31 December): the 107 «اطفي X» rows in the
    // foreign set were answered «مفهمتش» - a dead end - for things whose switch is one screen away. The app opens that
    // screen and says which one, and never claims the switch happened.
    public static final String ACCESSIBILITY = "accessibility";
    public static final String DISPLAY = "display";
    public static final String SOUND = "sound";
    public static final String LOCALE = "locale";
    public static final String DATE = "date";
    public static final String LOCATION = "location";
    public static final String ZEN = "zen";
    public static final String ACCOUNTS = "accounts";
    public static final String APPS = "apps";
    public static final String BATTERY = "battery";
    public static final String STORAGE = "storage";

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
        // a switch verb on something the phone keeps behind a screen: «اطفي قارئ الشاشة» is a screen, not a dead end
        boolean sw = has(t, "اطفي") || has(t, "طفي") || has(t, "أطفي") || has(t, "اقفل") || has(t, "قفل")
                || has(t, "شغل") || has(t, "ولع");
        if (!open && !sw) return "";
        // the radios are the capability path's business, and it already opens their panel: never claimed here
        if (has(t, "الواي") || has(t, "واي") || has(t, "فاي") || has(t, "البلوتوث") || has(t, "بلوتوث")
                || has(t, "البيانات") || has(t, "بيانات") || has(t, "الطيران") || has(t, "طيران")) return "";
        // inside an app is a section, not a setting: «افتح الإشعارات في الانستجرام»
        if (has(t, "في") || has(t, "جوه") || has(t, "داخل") || has(t, "على")) return "";
        if ((has(t, "الشحن") && (has(t, "السريع") || has(t, "سريع"))) || has(t, "fast")) return FAST_CHARGE;
        if (has(t, "الاشعارات") || has(t, "الإشعارات") || has(t, "اشعارات") || has(t, "إشعارات")) return NOTIFICATIONS;
        // the screens a voice can open but cannot press
        if (has(t, "قارئ") || has(t, "التكبير") || has(t, "التحدث")
                || has(t, "contrast") || has(t, "الوصول")) return ACCESSIBILITY;
        if (has(t, "الاضاءة") || has(t, "الإضاءة") || has(t, "اضاءة") || has(t, "الخط") || has(t, "الثيم")
                || has(t, "العرض") || has(t, "الخلفية") || has(t, "السطوع")
                // the Latin words for the same screens, read from the 816 (31 December): «قفل ال_rotation» is the
                // auto-rotate switch, and it lives on the display screen the phone publishes
                || has(t, "rotation")) return DISPLAY;
        if (has(t, "النغمة") || has(t, "نغمة") || has(t, "الاهتزاز") || has(t, "اهتزاز") || has(t, "الرنة")) return SOUND;
        if (has(t, "اللغة") || has(t, "لغة")) return LOCALE;
        // «افتح الساعة» is the clock app he wants opened, not the date screen (the gate caught it: one row went to
        // SETTING and it was wrong)
        if (has(t, "الوقت") || has(t, "التوقيت") || has(t, "التاريخ") || has(t, "المنطقة")) return DATE;
        if (has(t, "الموقع") || has(t, "موقع")) return LOCATION;
        // «افتح الألعاب» is a program he wants opened, not a mode: the games word is a mode only with «وضع» in front
        // of it, and the program table keeps the rest
        if (has(t, "الازعاج") || has(t, "الإزعاج") || has(t, "ازعاج") || has(t, "النمط")
                || (has(t, "وضع") && (has(t, "الالعاب") || has(t, "الألعاب")))) return ZEN;
        if (has(t, "المزامنة") || has(t, "مزامنة") || has(t, "النسخ") || has(t, "الحسابات") || has(t, "الاستعادة")
                || has(t, "الخصوصية") || has(t, "الامان") || has(t, "الأمان") || has(t, "البصمة") || has(t, "القفل")) return ACCOUNTS;
        // «افتح التطبيقات» is the app drawer, not this screen (the gate's own set caught it: two rows went from OPEN to
        // SETTING and the gate called them wrong, 31 December). The apps word stays out of this key.
        if (has(t, "النظام") || has(t, "المعلومات") || has(t, "المشاركة") || has(t, "المسح")) return APPS;
        if (has(t, "البطارية") || has(t, "بطارية") || has(t, "battery")) return BATTERY;
        if (has(t, "التخزين") || has(t, "تخزين") || has(t, "الذاكرة") || has(t, "ذاكرة") || has(t, "التنزيلات")
                || has(t, "storage")) return STORAGE;
        return "";
    }

    static boolean has(String spaced, String word) {
        // the word is normalised the same way the sentence is (31 December): «الإضاءة» and «الاضاءة» are one word, and
        // the list carried the written form while the sentence had been normalised, so five screens never matched
        String w = NameSlot.norm(Normalize.of(word));
        return (" " + spaced.trim() + " ").indexOf(" " + w + " ") >= 0;
    }
}
