package ai.ingobia.voice;

/**
 * Two numbers that decide which engine we keep: how long the phone's own recogniser took, and how long the
 * local model took, on this phone. One line in his log, because the decision belongs to his hardware and not
 * to an opinion.
 */
public final class Timing {

    private static long deviceMs = -1;
    private static long localMs = -1;

    private Timing() { }

    public static void device(long ms) { if (ms > 0) deviceMs = ms; }
    public static void local(long ms) { if (ms > 0) localMs = ms; }

    public static long deviceMs() { return deviceMs; }
    public static long localMs() { return localMs; }

    public static void reset() { deviceMs = -1; localMs = -1; }

    /**
     * The comparison in his words, or "" when one of the two has not run yet. The local engine is the one
     * that works without the internet, so being slower is a fact worth stating, not a failure to hide.
     */
    public static String line() {
        if (deviceMs <= 0 || localMs <= 0) return "";
        String faster = localMs < deviceMs ? "أسرع" : (localMs == deviceMs ? "زي" : "أبطأ");
        return "المقارنة: الموديل المحلي " + Calc.toArabicDigits("" + localMs) + " مللي و"
                + "سماع التليفون " + Calc.toArabicDigits("" + deviceMs) + " مللي — المحلي " + faster;
    }

    /** What the report carries: the two numbers, or the one that exists. */
    public static String code() {
        if (deviceMs <= 0 && localMs <= 0) return "";
        if (localMs <= 0) return "DEVICE" + deviceMs + "MS";
        if (deviceMs <= 0) return "LOCAL" + localMs + "MS";
        return "LOCAL" + localMs + "MS_DEVICE" + deviceMs + "MS";
    }
}
