package ai.ingobia.voice;

/**
 * Which brain reads the transcript: his phone, or the online model.
 *
 * The local engine always turns the audio into text. After that this decides who understands the text.
 * The cloud is used only when he switched it on, a key is saved, and there is internet. Anything else is
 * local, and that is a normal answer, not a failure. A cloud call that fails or runs past the timeout
 * falls back to the local parse of the same text, so a command is never dropped because a server was slow.
 */
public final class Route {

    /** Long enough for a small model on a phone connection, short enough that the local answer still helps. */
    public static final int CLOUD_TIMEOUT_MS = 6000;

    /**
     * Said when he turns the online path on, and it has to be true: the words he speaks leave the phone. The
     * switch is off on a fresh install, so this is the sentence that turns a silent network fallback into a
     * choice he made on purpose.
     */
    public static final String ON_SAID = "الطريق الأونلاين مفتوح — جملتك هتطلع من التليفون للسيرفر. اقفله في أي وقت.";
    public static final String OFF_SAID = "الطريق الأونلاين مقفول — كل حاجة على التليفون";

    public static final String LOCAL = "local";
    public static final String CLOUD = "cloud";

    private Route() { }

    /** "cloud" or "local", from the three facts that decide it. No Android, so it can be tested. */
    public static String pick(boolean switchedOn, boolean keySaved, boolean online) {
        if (!switchedOn) return LOCAL;
        if (!keySaved) return LOCAL;
        if (!online) return LOCAL;
        return CLOUD;
    }

    /**
     * Whether a question he asked may go to the internet.
     *
     * The BUILD DECISION, 12 December: online is fine when nothing harms him, and nothing leaves the phone
     * without the app saying so and a way to stop it. So the lookup has its own switch, on by default
     * because he asked for «دور على …», and off the moment he turns it off.
     */
    public static boolean lookupAllowed(boolean switchedOn) {
        return switchedOn;
    }

    /** Said when a question arrives and the internet lookup is switched off, so silence is never the answer. */
    public static final String LOOKUP_OFF_SAID = "البحث على النت مقفول — افتحه من الإعدادات لو عايزني أدور";

    /** Said before a question leaves the phone, so he always sees that it did. */
    public static final String LOOKUP_GOING = "بدور على النت…";

    /** What the screen says about who understood him. Local is stated plainly, never as a shortfall. */
    public static String line(String path, String providerName) {
        if (CLOUD.equals(path)) {
            return "فهمت بالموديل" + (providerName == null || providerName.length() == 0 ? "" : " (" + providerName + ")");
        }
        return "فهمت محلي";
    }

    /** True while the cloud call still has time left. The budget is checked here, not trusted to a socket. */
    public static boolean withinBudget(long startedAt, long now) {
        return now - startedAt < CLOUD_TIMEOUT_MS;
    }

    /** Said only when the cloud was tried and did not answer in time or at all. */
    public static String fellBack(int ms) {
        return "الموديل اتأخر (" + ms + " مللي) — فهمت محلي";
    }

    /** The routing call's own record: which path, how long it took, and whether it fell back. */
    public static void record(String path, int ms, boolean fellBack) {
        Diagnostics.add("route", path, "", ms, fellBack ? "fallback" : "ok",
                (fellBack ? "رجعت للمحلي" : "مشي على " + path) + " — " + ms + " مللي");
    }
}
