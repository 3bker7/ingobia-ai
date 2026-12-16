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

    /** Never on this screen. */
    public static boolean showsTryIt() {
        return false;
    }

    /** The line that teaches him the name he can call. Empty would mean the design lost it. */
    public static String callLine() {
        return CALL;
    }

    /** The same line with the name he chose in «إعدادات AI». */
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
