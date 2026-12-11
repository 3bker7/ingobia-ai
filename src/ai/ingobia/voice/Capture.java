package ai.ingobia.voice;

import java.util.List;

/**
 * One press, one screen read, one plain sentence back. The wording lives here so it is the same in the
 * toast, the notification and the log, and so it can be tested without a phone.
 *
 * This class never presses, never types and never opens anything: it turns what the accessibility tree
 * reports into a map entry, and that is all.
 */
public final class Capture {

    public static final String NOTHING = "مفيش حاجة أتعلمها هنا";
    public static final String THIN = "الشاشة دي مفيش فيها حاجة واضحة أتعلمها";
    public static final String NO_SCREEN = "مفيش شاشة قدامي — افتح البرنامج اللي عايزه الأول";

    private Capture() { }

    /** «اتعلمت الشاشة — ١٢ عنصر» or the plain sentence that says there was nothing to learn. */
    public static String answer(int nodes) {
        if (nodes <= 0) return NOTHING;
        return "اتعلمت الشاشة — " + Calc.toArabicDigits(String.valueOf(nodes)) + " عنصر";
    }

    /** The screen built from a capture, or null when the capture has nothing usable. */
    public static AppMap.Screen shot(String pkg, String title, List<MapBuild.Captured> nodes) {
        return MapBuild.screen(pkg, title, nodes);
    }
}
