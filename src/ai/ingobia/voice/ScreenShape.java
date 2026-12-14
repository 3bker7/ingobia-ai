package ai.ingobia.voice;

/**
 * Row 18, first piece: what kind of screen is in front of the app, from its structure alone.
 *
 * <p>He asked for this twice (11:12 and 11:16): the app should understand a screen it has never seen instead of
 * memorising it. Understanding starts with the one thing a person sees in half a second and a memorised id never
 * says: what kind of screen this is. A feed, one thing, a form, a composer, a dialog. Everything after that - what
 * a tap means, what to expect after it, where the way back is - follows from the kind.
 *
 * <p>The rules are the UI ones, not app names: a feed is a scroller with several rows that look alike and can be
 * tapped; a composer is a place to write plus something to send; a form asks for more than one field; a dialog is
 * a few things in the middle of the screen with an answer at the bottom; one thing is a large block of text with a
 * handful of actions. When none of them fits, the answer is UNKNOWN, and the app says it does not understand the
 * screen rather than guessing a kind.
 *
 * <p>No text is read to decide this: the skeleton carries a type marker where the words were, which is the point
 * of {@link Skel} - a screen can be understood without his messages travelling.
 */
public final class ScreenShape {

    private ScreenShape() { }

    public static final int UNKNOWN = 0;
    public static final int FEED = 1;       // a list of similar things, each one openable
    public static final int COMPOSER = 2;   // somewhere to write, and something to send it with
    public static final int FORM = 3;       // more than one field to fill
    public static final int DETAIL = 4;     // one thing, big, with a few actions
    public static final int DIALOG = 5;     // a few things in the middle, with an answer at the bottom

    /** What this screen is, from its structure. */
    public static int of(Skel s) {
        if (s == null || s.nodes.isEmpty()) return UNKNOWN;
        int editables = 0, clickables = 0, scrollers = 0, rows = 0;
        int bottomClickables = 0, middleNodes = 0;
        for (int i = 0; i < s.nodes.size(); i++) {
            Skel.Node n = s.nodes.get(i);
            if (n.editable) editables++;
            if (n.clickable) {
                clickables++;
                int row = cellRow(n.cell);
                if (row >= 7) bottomClickables++;
            }
            if (n.scrollable) scrollers++;
            if (n.clickable && !n.editable) rows++;
            int r = cellRow(n.cell);
            if (r >= 3 && r <= 7) middleNodes++;
        }
        // a form comes before a composer: two fields are a form, one field with a send is a composer
        if (editables >= 2) return FORM;
        // a composer: something to write in, and something to send with, at the bottom
        if (editables >= 1 && bottomClickables >= 1 && s.nodes.size() <= 12) return COMPOSER;
        // a feed: something scrolls, and there are several similar tappable things
        if (scrollers >= 1 && rows >= 4) return FEED;
        // a dialog: a handful of things, most of them in the middle, with an answer at the bottom
        if (s.nodes.size() <= 8 && middleNodes * 2 >= s.nodes.size() && bottomClickables >= 1) return DIALOG;
        // one thing: a big block with a few actions and nothing that scrolls like a list
        if (s.nodes.size() >= 3 && clickables <= 3 && scrollers == 0) return DETAIL;
        return UNKNOWN;
    }

    /** What a tap means on this kind of screen, in his words. Empty when the shape is not understood. */
    public static String tapMeans(int shape) {
        switch (shape) {
            case FEED: return "هفتح الحاجة اللي هدوس عليها";
            case COMPOSER: return "هدوس على زرار الإرسال";
            case FORM: return "هكمل الخانات";
            case DETAIL: return "هدوس على واحد من الأزرار اللي تحت";
            case DIALOG: return "هرد على السؤال";
            default: return "";
        }
    }

    /** The kind in one word, for the log. */
    public static String name(int shape) {
        switch (shape) {
            case FEED: return "FEED";
            case COMPOSER: return "COMPOSER";
            case FORM: return "FORM";
            case DETAIL: return "DETAIL";
            case DIALOG: return "DIALOG";
            default: return "UNKNOWN";
        }
    }

    /** The row of a grid cell. {@link Skel#cell} writes "column,row", so the row is the second number. */
    private static int cellRow(String cell) {
        if (cell == null) return -1;
        int comma = cell.indexOf(',');
        if (comma < 0) return -1;
        try {
            return Integer.parseInt(cell.substring(comma + 1).trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
