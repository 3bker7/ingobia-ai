package ai.ingobia.voice;

/**
 * Which engine listens, decided in one place with the reason written down. There is no fallback:
 * if the engine the owner picked cannot run, the answer is "none" and the screen says why. Quietly
 * listening with a different engine is exactly how the app ended up on Google's 35-second path while
 * the screen said something else. Plain Java, tested off the device.
 */
public final class EnginePick {

    public static final String VOSK = "vosk";
    public static final String WHISPER = "whisper";
    public static final String GOOGLE = "google";

    /** The engine to use, or "" when none may run. */
    public final String name;
    /** Why, in plain words, for the log. */
    public final String reason;
    /** What the owner reads when nothing may run; "" when the pick is fine. */
    public final String screen;

    private EnginePick(String name, String reason, String screen) {
        this.name = name; this.reason = reason; this.screen = screen;
    }

    public boolean usable() { return name.length() > 0; }

    public static EnginePick decide(String chosen, boolean voskReady, String voskWhy,
                                    boolean whisperReady, String whisperWhy, boolean googleAllowed) {
        String pick = chosen == null ? "" : chosen.trim();
        if (pick.length() == 0 || VOSK.equals(pick)) {
            if (voskReady) return new EnginePick(VOSK, "الحزمة المحلية موجودة", "");
            return new EnginePick("", "فوسك مش جاهز: " + why(voskWhy), "محتاج ننزّل الحزمة");
        }
        if (WHISPER.equals(pick)) {
            if (whisperReady) return new EnginePick(WHISPER, "حزمة السماع التاني موجودة", "");
            return new EnginePick("", "السماع التاني مش جاهز: " + why(whisperWhy), "محتاج ننزّل الحزمة");
        }
        if (GOOGLE.equals(pick)) {
            if (googleAllowed) return new EnginePick(GOOGLE, "جوجل مسموح من الإعدادات", "");
            return new EnginePick("", "جوجل مقفول", "جوجل مقفول من الإعدادات");
        }
        return new EnginePick("", "اختيار مش معروف: " + pick, "اختار محرك من «ادخل جوا»");
    }

    private static String why(String s) { return s == null || s.trim().length() == 0 ? "من غير سبب" : s.trim(); }
}
