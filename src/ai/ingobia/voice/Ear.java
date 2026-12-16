package ai.ingobia.voice;

/**
 * Which ear hears him, and what he is told about it.
 *
 * <p>Ahmed's rule, 16 December: the downloaded pack is the ear; the phone's own recogniser (Google's) is a second
 * option beside it, never the base. If it can work offline on this phone it is used offline, and if it needs the
 * network he is told before he uses it, because then his voice leaves the phone. Nothing here is a model that
 * understands or writes words: it is a recogniser, which he allowed.
 */
public final class Ear {

    private Ear() { }

    public static final String LOCAL = "local", PHONE = "phone", NONE = "none";

    /** The pack if it is ready; otherwise the phone's recogniser if this phone has one; otherwise nothing. */
    public static String pick(boolean packReady, boolean phoneHasOne) {
        if (packReady) return LOCAL;
        if (phoneHasOne) return PHONE;
        return NONE;
    }

    /**
     * What he hears about the ear in use, before it is used. The pack says nothing: it is the app as he knows it.
     * The phone's recogniser says which one it is and whether his voice leaves the phone.
     */
    public static String said(String engine, boolean onDevice) {
        if (LOCAL.equals(engine)) return "";
        if (PHONE.equals(engine)) {
            if (onDevice) return "هسمع بسماعة التليفون، وهي شغالة على التليفون من غير نت";
            return "هسمع بسماعة التليفون، ودي محتاجة نت — يعني صوتك بيطلع لجوجل. لو مش عايز، نزّل حزمة إنجوبيا";
        }
        return "مفيش سماعة جاهزة: حزمة إنجوبيا مش نازلة، والتليفون ده مفيهوش سماعة تانية";
    }

    /** The name of the ear on his screen, short. */
    public static String name(String engine) {
        if (LOCAL.equals(engine)) return "حزمة إنجوبيا";
        if (PHONE.equals(engine)) return "سماعة التليفون";
        return "مفيش";
    }

    /** True when choosing this ear sends his voice off the phone, so the choice must be his and said out loud. */
    public static boolean leavesPhone(String engine, boolean onDevice) {
        return PHONE.equals(engine) && !onDevice;
    }
}
