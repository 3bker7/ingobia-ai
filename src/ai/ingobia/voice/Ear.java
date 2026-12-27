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


    public static final String WHISPER = "whisper", GOOGLE = "google", MISSING = "missing", GOOGLE_OFF = "google-off";

    /**
     * What will really listen, from the engine he chose and what is on the phone.
     *
     * <p>main, 27 December, after Ahmed pressed the mic on a phone with no pack: «متحوّلش على جوجل غير لو هو بنفسه
     * فعّل خيار جوجل». Before this, a phone with no pack quietly opened Google's recogniser and Google answered by
     * asking him to download its Arabic pack - a download he never asked for, from a screen that was supposed to be
     * this app. So the phone's recogniser is now only ever reached when he chose it himself; a missing pack is a
     * missing pack, said on the screen with the way to fetch it, not a quiet switch to someone else's ear.
     */
    public static String plan(String chosen, boolean voskReady, boolean whisperReady, boolean googleChosen) {
        String pick = chosen == null ? "" : chosen.trim();
        if (GOOGLE.equals(pick)) return googleChosen ? GOOGLE : GOOGLE_OFF;
        if (WHISPER.equals(pick)) return whisperReady ? WHISPER : MISSING;
        if (pick.length() == 0 || LOCAL.equals(pick) || VOSK_NAME.equals(pick)) {
            if (voskReady) return LOCAL;
            if (whisperReady) return WHISPER;
            return MISSING;
        }
        return MISSING;
    }

    /** The engine name the settings screen writes for the downloaded model. */
    public static final String VOSK_NAME = "vosk";

    /** What the screen says for a plan, before anything opens the microphone. */
    public static String screen(String plan) {
        if (MISSING.equals(plan)) return "حزمة العربي مش موجودة — نزّلها من جوّه التطبيق (ادخل جوا)";
        if (GOOGLE.equals(plan)) return "هسمع بجوجل — ولو جوجل طلب حزمة العربي، نزّلها من إعدادات أندرويد";
        if (GOOGLE_OFF.equals(plan)) return "جوجل مش موجود على التليفون — نزّل حزمة العربي من جوّه التطبيق";
        return "";
    }


    /** The two ways he can be heard, in his words, not the code's. */
    // ONE NAME (main, 27 December): what he hears while it listens must be the same words he reads in the settings.
    public static final String MODE_PACK = "بحزمة — من غير نت";
    public static final String MODE_PHONE = "من غير تحميل — سماعة التليفون";

    /**
     * The line the screen shows for a mode, including what is missing and where to go.
     *
     * <p>Ahmed, 27 December: «ضيف خيارين فيه ناس مش بتحب تحميلات» - one mode with a one-time download that works
     * without internet and is the more accurate, and one with no download at all that uses the phone's own
     * recogniser and needs internet. The app says which one is running, and never moves between them on its own.
     */
    public static String modeLine(String engine, boolean packReady, boolean phoneHasOne) {
        if (EnginePick.GOOGLE.equals(engine)) {
            if (phoneHasOne) return MODE_PHONE + " — محتاج نت، وصوتك بيطلع لجوجل";
            return "مفيش سماعة على التليفون — نزّل حزمة العربي من جوّه التطبيق";
        }
        if (packReady) return MODE_PACK + " — شغال على التليفون";
        if (phoneHasOne) return "الحزمة مش نازلة — تقدر تنزّلها، أو تسمع بسماعة التليفون من غير تحميل";
        return "مفيش حزمة ومفيش سماعة — نزّل حزمة العربي من جوّه التطبيق";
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
