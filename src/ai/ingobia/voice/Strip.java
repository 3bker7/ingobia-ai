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
    public static final class Candidate {
        public final String phrase;
        public final String label;
        public final String what;
        Candidate(String phrase, String label, String what) {
            this.phrase = phrase; this.label = label; this.what = what;
        }
    }

    public static final Candidate[] CANDIDATES = {
            new Candidate("اعمل منبه الساعة ٧", "منبه ٧", "يظبط منبه الساعة سبعة"),
            new Candidate("نبهني الساعة ٦ الصبح", "منبه ٦ الصبح", "يظبط منبه ستة الصبح"),
            new Candidate("فكرني بعد ساعة", "بعد ساعة", "يفكرك بعد ساعة"),
            new Candidate("فكرني اشتري اللبن", "اللبن", "يفكرك تجيب اللبن"),
            new Candidate("احسب ٢٠ في ٣", "حاسبة", "يحسب عشرين في تلاتة"),
            new Candidate("الوقت كام", "الوقت", "يقولك الساعة كام"),
            new Candidate("افتح يوتيوب", "يوتيوب", "يفتح يوتيوب"),
            new Candidate("شغل سورة البقرة", "سورة البقرة", "يشغل سورة البقرة"),
            new Candidate("دور في يوتيوب على قرآن", "بحث يوتيوب", "يدور في يوتيوب على قرآن"),
            new Candidate("ابعت رسالة لمحمود", "رسالة لمحمود", "يفتح رسالة لمحمود"),
            new Candidate("افتح الكاميرا", "الكاميرا", "يفتح الكاميرا"),
            new Candidate("شغل الكشاف", "الكشاف", "يشغّل الكشاف (النور)"),
            new Candidate("اقفل الكشاف", "اقفل الكشاف", "يقفل الكشاف (النور)"),
            new Candidate("سجل مصاريفي", "مصاريفي", "يفتح شاشة المصاريف"),
            new Candidate("قولي مصاريف النهاردة", "مصاريف النهاردة", "يقولك صرفت كام النهاردة"),
            new Candidate("افتح الفيسبوك", "فيسبوك", "يفتح فيسبوك"),
            new Candidate("افتح الواتساب", "واتساب", "يفتح واتساب"),
    };

    public static final Item[] ITEMS = build();

    /**
     * His three first, then the seventeen he approved on 14 December, in the order he was given them. Built from
     * one list so a phrase cannot be on the strip twice and the offering list and the strip cannot drift apart.
     */
    static Item[] build() {
        java.util.List<Item> out = new java.util.ArrayList<Item>();
        out.add(new Item("انشر بوست ع الفيسبوك", "بوست فيسبوك"));
        out.add(new Item("اعمل منبه الساعه", "منبه"));
        out.add(new Item("مهمه ابقا فكرني بيها", "فكرني"));
        for (int i = 0; i < CANDIDATES.length; i++) out.add(new Item(CANDIDATES[i].phrase, CANDIDATES[i].label));
        return out.toArray(new Item[0]);
    }

    /** How many are on the strip: his three and everything he approved. */
    public static final int COUNT = ITEMS.length;


    /**
     * «وغيرهم»: the commands he has not named yet, offered to him as a list he says yes and no to.
     *
     * <p>He said «وغيرهم» after naming three, so the rest are his to choose and not mine to guess. Every one of
     * these was checked through the same path a spoken sentence takes before it was written here, and
     * `test/StripTest` checks them again on every run: a candidate that does nothing is a candidate that would
     * put a dead button in his hand.
     *
     * <p>`what` is what he is told the button does, in the words he would use, so the list can be read to him
     * without a single technical word in it.
     */

    /**
     * The strip's contents once he has said yes to some of them: his three first, always, then what he approved
     * in the order he approved it. A phrase he did not approve is not on the strip, and a phrase already there
     * is not added twice.
     */
    public static Item[] withApproved(String[] approved) {
        java.util.List<Item> out = new java.util.ArrayList<Item>();
        for (int i = 0; i < 3; i++) out.add(ITEMS[i]);
        if (approved != null) {
            for (int i = 0; i < approved.length; i++) {
                String phrase = approved[i] == null ? "" : approved[i].trim();
                if (phrase.length() == 0) continue;
                Candidate c = candidate(phrase);
                if (c == null) continue;              // only what he was offered can be added
                boolean there = false;
                for (int j = 0; j < out.size(); j++) if (out.get(j).phrase.equals(c.phrase)) there = true;
                if (!there) out.add(new Item(c.phrase, c.label));
            }
        }
        return out.toArray(new Item[0]);
    }

    /** The candidate with this phrase, or null when it is not one he was offered. */
    public static Candidate candidate(String phrase) {
        for (int i = 0; i < CANDIDATES.length; i++) {
            if (CANDIDATES[i].phrase.equals(phrase)) return CANDIDATES[i];
        }
        return null;
    }

    /** Where the approved phrases are kept, one per line. */
    public static final String KEY_APPROVED = "strip_approved";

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
