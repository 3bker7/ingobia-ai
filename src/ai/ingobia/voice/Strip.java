package ai.ingobia.voice;

/**
 * The strip of his everyday commands: what is on it, what each one says, and where it sits.
 *
 * <p>He asked for it by name on 14 December: «وغيرهم» said inside a draggable strip in the app, not a menu in
 * the conversation list, with big targets and the label read out. This class is the part that can be decided
 * without a screen: which commands are on the strip, in what order, what each one is called out loud, and where
 * the strip may sit so it never covers the microphone or runs off the screen.
 *
 * <p>One rule shapes the list: a button that does nothing is worse than a button that is missing, so every item
 * on the strip is a sentence the app can already act on. `test/StripTest` holds that line by running each one
 * through the same path speech takes.
 */
public final class Strip {

    /** One button: the words it runs, and the words he hears it called. */
    public static final class Item {
        public final String phrase;     // what is run when he taps it, exactly as if he said it
        public final String label;      // what is read out and written on the button
        Item(String phrase, String label) { this.phrase = phrase; this.label = label; }
    }

    /**
     * His list, the four he named first and then the ones he uses every day. Order is his order: the two he
     * asked for by name («انشر بوست ع الفيسبوك» and the alarm) are at the front where his thumb lands first.
     */
    public static final Item[] ITEMS = {
            new Item("انشر بوست ع الفيسبوك", "بوست فيسبوك"),
            new Item("اعمل منبه الساعه", "منبه"),
            new Item("مهمه ابقا فكرني بيها", "فكرني"),
            new Item("كلم محمود", "كلم محمود"),
            new Item("افتح واتساب", "واتساب"),
            new Item("شغل القرآن", "القرآن"),
            new Item("اقرا الشاشة", "اقرا الشاشة"),
    };

    /** Where the strip's saved position lives, so it comes back where he left it. */
    public static final String KEY_Y = "strip_y";
    public static final String KEY_SEEN = "strip_seen";

    private Strip() { }

    /**
     * Where the strip may sit. It is dragged up and down only, and it stops at the top and at the bottom of the
     * screen rather than half off it: a strip he cannot see is a strip he cannot use, and a strip over the
     * microphone button is the one thing that must never happen, so the bottom stop leaves the microphone's
     * height free.
     */
    public static int place(int wanted, int screenH, int stripH, int micH) {
        int lowest = screenH - stripH - micH;
        if (lowest < 0) lowest = 0;
        if (wanted < 0) return 0;
        return Math.min(wanted, lowest);
    }

    /** What he hears when the strip appears: its name and the first button, so the strip is never silent. */
    public static String said() {
        return "شريط الأوامر — اسحبه فوق أو تحت، وأول زرار " + ITEMS[0].label;
    }

    /** The label for an index, for the log and for reading out. */
    public static String label(int i) {
        return i < 0 || i >= ITEMS.length ? "" : ITEMS[i].label;
    }
}
