package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * «ادخل»: the four cards of the design, described once so the screen and a test read the same thing.
 *
 * <p>Every card says what is true now and gives him one press to do something about it: which ear is listening
 * and a way to switch it, which version is on the phone and a way to get the new one, what was heard last and a
 * way to see it, and whether the app is in order and a way into everything he can change.
 */
public final class EnterPlan {

    public static final String TITLE = "ادخل";

    /**
     * The smallest a button on this screen may be, and the smallest its words may be.
     *
     * <p>Ahmed's screen review, 19 December, item 7: the back arrow was 46dp and the buttons were 15-18sp inside
     * rows 36-40dp high, under the 48dp floor. A thumb that misses a button is the same as a button that is not
     * there.
     */
    public static final int MIN_TOUCH_DP = 48;
    public static final int MIN_WORDS_SP = 18;

    /** The way back says a word, not a bare arrow: an arrow on its own is a puzzle, not a door. */
    public static final String BACK = "رجوع";
    public static final String CAP_EAR = "السماع";
    public static final String CAP_UPDATE = "التحديث";
    public static final String CAP_LAST = "اللي سمعته آخر مرة";
    public static final String CAP_CHECK = "فحص التطبيق";

    public static final String ACT_EAR = "بدّل السماعة";
    public static final String ACT_UPDATE = "حدّث";
    public static final String ACT_LAST = "وريني";
    public static final String ACT_CHECK = "تفاصيل ›";

    public static final String ALL_FINE = "كل حاجة تمام";
    public static final String PACK_MISSING = "محتاج الصوت — من الكارت اللي فوق";
    public static final String NOTHING_HEARD = "لسه ماسمعتش حاجة";
    public static final String PACK_BUTTON = "نزّل الصوت";
    public static final String PACK_DONE = "الحزمة نازلة ✓";

    private EnterPlan() {
    }

    public static final class Card {
        public final String cap;
        public final String value;
        public final String action;
        public final boolean strong;   // a filled black pill, or a quiet arrow

        Card(String cap, String value, String action, boolean strong) {
            this.cap = cap; this.value = value; this.action = action; this.strong = strong;
        }
    }

    /** The size on the button's line, in the megabytes the download really is. */
    public static String packSize(long bytes) {
        if (bytes <= 0) return "";
        // one decimal, the same figure the rest of the app says, so two screens cannot quote two sizes
        long tenths = Math.round(bytes / (1024.0 * 1024.0) * 10);
        return (tenths / 10) + "." + (tenths % 10) + " ميجا · مرة واحدة · محتاج إنترنت";
    }

    /** The button, or nothing when the voice is already on the phone: a button that does nothing is a lie. */
    public static String packButton(boolean packReady) {
        return packReady ? "" : PACK_BUTTON;
    }

    /** The line under the card: where the voice stands, in his words. */
    public static String packLine(boolean packReady) {
        return packReady ? PACK_DONE : PACK_MISSING;
    }

    /**
     * The elder screen's way in, said as the line he reads at the bottom of this screen.
     *
     * <p>Owner's review of every screen, 19 December: the elder screen was dead - it is closed to other apps, and the
     * only thing that started it was a door nothing in the app called. It is reached from inside the app now, and the
     * four cards above it are untouched: a fifth card would be a menu he did not ask for.
     */
    public static final String ELDER_LINE = "إنجوبيا بسيطة — شاشة كبيرة وزرار واحد";

    /** What the four cards show right now. */
    public static final class State {
        public String engine = EnginePick.VOSK;
        public String version = "";
        public String lastHeard = "";
        public boolean packReady = true;
    }

    public static List<Card> cards(State s) {
        if (s == null) s = new State();
        List<Card> c = new ArrayList<Card>();
        c.add(new Card(CAP_EAR, AiSettingsPlan.engineWords(s.engine), ACT_EAR, true));
        c.add(new Card(CAP_UPDATE, s.version.length() == 0 ? "" : "الإصدار " + s.version, ACT_UPDATE, true));
        String last = s.lastHeard == null ? "" : s.lastHeard.trim();
        c.add(new Card(CAP_LAST, last.length() == 0 ? NOTHING_HEARD : last, ACT_LAST, true));
        c.add(new Card(CAP_CHECK, s.packReady ? ALL_FINE : PACK_MISSING, ACT_CHECK, false));
        return c;
    }
}
