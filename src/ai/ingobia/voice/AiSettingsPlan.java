package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * «إعدادات الكلام والذكاء», the six rows of the design, described once so the screen and a test read the same thing.
 *
 * <p>Every row says what it really is. A row whose switch the app honours is a switch; a row the app cannot
 * change yet is a status that shows what happens today, because a control that does nothing is a lie he will
 * find out about later (his rule: no control that changes nothing).
 */
public final class AiSettingsPlan {

    public static final int CHIP = 0;     // a few named values, one at a time
    public static final int TOGGLE = 1;   // on or off, and the app obeys it
    public static final int STATUS = 2;   // the truth today; not a control until the app can honour a change

    public static final class Row {
        public final String id;
        public final String label;
        public final int kind;
        public final String value;

        Row(String id, String label, int kind, String value) {
            this.id = id; this.label = label; this.kind = kind; this.value = value;
        }
    }

    /** What the screen shows right now. */
    public static final class State {
        public String name = "إنجوبيا";
        public String engine = EnginePick.VOSK;
        public boolean learn = true;
        public boolean speak = true;
        public int permissionsGranted = 0;
        public int permissionsAll = 0;
        /** The last request in one sentence, from GiveUpStore; the screen shows it as it is. */
        public String lastTurn = "";
    }

    public static final String R_NAME = "name";
    public static final String R_EAR = "ear";
    public static final String R_LEARN = "learn";
    public static final String R_ASK = "ask";
    public static final String R_SPEAK = "speak";
    public static final String R_ALONE = "alone";
    public static final String R_LAST = "last";
    public static final String R_MODE_PACK = "mode_pack";
    public static final String R_MODE_PHONE = "mode_phone";

    private AiSettingsPlan() {
    }

    public static String engineWords(String engine) {
        // his words, not the code's (main, 27 December): one mode with a download that works without internet, and
        // one with no download that uses the phone's own recogniser and needs internet.
        if (EnginePick.GOOGLE.equals(engine)) return Ear.MODE_PHONE;
        if (EnginePick.WHISPER.equals(engine)) return "السماع التاني — من غير نت";
        return Ear.MODE_PACK;
    }

    public static List<Row> rows(State s) {
        if (s == null) s = new State();
        List<Row> r = new ArrayList<Row>();
        r.add(new Row(R_NAME, "اسم النداء", CHIP, "يا " + s.name));
        // main, 27 December: the two ways to be heard are shown side by side, with the one running marked, because
        // a person who does not know a second one exists will never press a chip to find out.
        boolean pack = EnginePick.VOSK.equals(s.engine);
        r.add(new Row(R_MODE_PACK, "بحزمة — من غير نت", CHIP, pack ? "شغال ✓" : "دوس عشان تحوّل"));
        r.add(new Row(R_MODE_PHONE, Ear.MODE_PHONE, CHIP, pack ? "دوس عشان تحوّل" : "شغال ✓"));
        r.add(new Row(R_LEARN, "يتعلم من كلامي", TOGGLE, s.learn ? "شغال" : "مقفول"));
        // the app asks before anything that sends, publishes or calls, and there is no setting that turns that
        // off: he said so himself (16 December). So this row shows the truth instead of offering a switch.
        r.add(new Row(R_ASK, "يسألني قبل ما ينفذ", STATUS, "دايمًا"));
        r.add(new Row(R_SPEAK, "يتكلم بصوت", TOGGLE, s.speak ? "شغال" : "مقفول"));
        r.add(new Row(R_ALONE, "المسموح له لوحده", STATUS, s.permissionsGranted + " من " + s.permissionsAll + " إذن"));
        // «آخر مرة» left this list (main, 27 December): it is not a setting and it read like one among seven rows.
        // The screen draws it as its own card above the list, under the title «آخر مرة».
        return r;
    }

    /** What the ask row means, said aloud when he presses it. */
    public static final String ASK_MEANING = "دايمًا بسأل قبل البعت والنشر والاتصال، ومفيش زرار يقفل السؤال ده";

    /** The next value when he taps a chip row; null when the row is not a chip. */
    public static String nextEngine(String engine) {
        if (EnginePick.GOOGLE.equals(engine)) return EnginePick.VOSK;
        if (EnginePick.VOSK.equals(engine)) return EnginePick.GOOGLE;
        return EnginePick.VOSK;
    }

    /** The name as he says it, cleaned: one line, no spaces around it, never empty. */
    public static String cleanName(String said) {
        if (said == null) return "";
        String t = said.trim().replace('\n', ' ').replace('\r', ' ');
        while (t.indexOf("  ") >= 0) t = t.replace("  ", " ");
        if (t.startsWith("يا ")) t = t.substring(3).trim();
        if (t.length() > 20) t = t.substring(0, 20).trim();
        return t;
    }
}
