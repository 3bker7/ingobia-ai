package ai.ingobia.voice;

/**
 * The font size he chooses for the whole app, and the words the control uses.
 *
 * <p>Ahmed's screen review, 19 December, item 12: there was no way to change the size of the words inside the app -
 * the phone's own setting changes every app, and a man who needs bigger words should not have to make the rest of his
 * phone bigger to get them. Three sizes, one press to move between them, and the choice is kept.
 *
 * <p>The numbers are the app's own font scale, the same idea as the phone's: 1.0 is the design as drawn.
 */
public final class FontPlan {

    /** The three sizes, in order. Nothing finer: a man who needs bigger words wants the next one, not a slider. */
    public static final float[] SCALES = {1.0f, 1.15f, 1.3f};

    /** What each size is called, in his words. */
    public static final String[] LABELS = {"عادي", "كبير", "أكبر"};

    /** The line the control shows: what it is now, and what a press does. */
    public static final String HEAD = "حجم الخط";

    private FontPlan() { }

    /** The step that is stored, kept inside the three that exist. Anything else is the design size. */
    public static int step(int stored) {
        if (stored < 0 || stored >= SCALES.length) return 0;
        return stored;
    }

    /** The scale for a stored step. */
    public static float scale(int stored) {
        return SCALES[step(stored)];
    }

    /** What the stored step is called. */
    public static String label(int stored) {
        return LABELS[step(stored)];
    }

    /** The next step, wrapping: the last press goes back to the design size rather than stopping dead. */
    public static int next(int stored) {
        return (step(stored) + 1) % SCALES.length;
    }

    /** The line under the name: what the next press will do. */
    public static String pressLine(int stored) {
        return "دوس تكبّر — دلوقتي " + label(stored);
    }
}
