package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What the first screen shows, in one place a test can read without a phone.
 *
 * <p>The design's rule (Ahmed, 16 December): the microphone, «ادخل» and «عالم إنجوبيا», and the one line that
 * teaches him he can call the app by name. Nothing else. «جرّب حركة» is a test button, not a place, so it lives
 * inside «ادخل» and never here.
 */
public final class HomePlan {

    public static final String TITLE = "إنجوبيا";
    public static final String MIC = "اضغط واتكلم";
    public static final String CALL = "أو قول يا إنجوبيا";
    public static final String ENTER = "ادخل";
    public static final String WORLD = "عالم إنجوبيا";
    public static final String PACK_LINE = "نزّل الصوت من «ادخل» — مرة واحدة بس";
    public static final String TRY_IT = "جرّب حركة";

    /** The seventh thing on the home screen: the only way anyone knows what works on his phone (no emulator here). */
    public static final String CHECK = "اتأكد إن كل حاجة شغالة";

    /**
     * The status line: the one line that tells him what to do next, so it is the biggest of the small print.
     *
     * <p>Main's item 17, 19 December: it was 15sp grey under three buttons, and it is the only thing on the screen
     * that says «نزّل الصوت» or «المايك» or «النت».
     */
    public static final int STATUS_SP = 20;
    public static final int STATUS_INK = 0xFF141414;

    /** What the microphone button says about itself while it is listening. */
    public static final String MIC_STOP = "وقف السماع";

    /** The voice is not on the phone yet, and the line says where it comes from. */
    public static final String PACK_MISSING = "محتاج تنزّل الصوت من «ادخل»";

    /** The voice is on the phone and will not load. A different sentence, because it needs a different fix. */
    public static final String PACK_BROKEN = "الحزمة فيها مشكلة";

    /**
     * What the home screen says when something went wrong, short enough to be a line.
     *
     * <p>Ahmed's screen review, 19 December, item 5: the first press of the microphone said «الحزمة فيها مشكلة» when
     * the truth was that the voice had never been downloaded. A man told his voice pack is broken goes looking for a
     * fault; a man told to download it presses «ادخل» and downloads it. So missing and broken are two sentences, and
     * missing is checked first - it is the state a new phone is in.
     */
    public static String shortLine(String m) {
        if (m == null || m.trim().length() == 0) return "البرنامج ماردّش — دوس تاني";
        String t = m.trim();
        if (t.contains("مش موجودة") || t.contains("ننزّل") || t.contains("مش نازلة") || t.contains("نزّل")) {
            return PACK_MISSING;
        }
        if (t.contains("الحزمة")) return PACK_BROKEN;
        if (t.contains("المكتبة") || t.contains("الموديل")) return "السماع مش شغال على التليفون ده";
        if (t.contains("المايك") || t.contains("ميكروفون")) return t.length() > 24 ? "مش لاقي المايك" : t;
        if (t.contains("سامع")) return "مش سامعك";
        if (t.contains("استنى")) return "استنى";
        if (t.contains("نت")) return "محتاج نت";
        return t.length() > 24 ? t.substring(0, 24) : t;
    }

    /** The three faces the design is drawn in, and they ship inside the app so they look the same everywhere. */
    public static final String FONT_REGULAR = "fonts/NotoSansArabic-Regular.ttf";
    public static final String FONT_MEDIUM = "fonts/NotoSansArabic-SemiBold.ttf";
    public static final String FONT_BOLD = "fonts/NotoSansArabic-Bold.ttf";

    private HomePlan() {
    }

    /** The screen from the top down. The pack line is not part of the design: it shows only while the voice is missing. */
    public static List<String> parts(boolean packInstalled) {
        List<String> p = new ArrayList<String>();
        p.add(TITLE);
        p.add(MIC);
        p.add(CALL);
        p.add(ENTER);
        p.add(WORLD);
        if (!packInstalled) p.add(PACK_LINE);
        return p;
    }

    /**
     * The name the microphone button gives a screen reader.
     *
     * <p>Ahmed's screen review, 19 December, item 11: the biggest button in the app had no name for TalkBack, so the
     * one man who cannot see it is the one who cannot find it. The name says what the button does right now, because a
     * button that says «اضغط واتكلم» while it is listening is a button that lies.
     */
    public static String micDescription(boolean listening) {
        return listening ? MIC_STOP : MIC;
    }

    /** Never on this screen. */
    public static boolean showsTryIt() {
        return false;
    }

    /** The line that teaches him the name he can call. Empty would mean the design lost it. */
    public static String callLine() {
        return CALL;
    }

    /** The same line with the name he chose in «إعدادات الكلام والذكاء». */
    public static String callLine(String name) {
        String n = clean(name);
        return n.length() == 0 ? CALL : "أو قول يا " + n;
    }

    static String clean(String s) {
        if (s == null) return "";
        String t = s.trim();
        while (t.indexOf("  ") >= 0) t = t.replace("  ", " ");
        return t;
    }
}
