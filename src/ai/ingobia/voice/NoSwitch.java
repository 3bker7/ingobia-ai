package ai.ingobia.voice;

/**
 * Something he asked to switch off that has no switch on this phone (main, 31 December).
 *
 * <p>The 816 rows that nobody here wrote carry a switch verb in front of nouns the phone has no switch for: «اطفي ال vpn»,
 * «اطفي ال cpu», «اطفي الكاميرا». The app asked «مفهمتش» on every one of them, and a question about a thing that does
 * not exist is a dead end he cannot get out of. main's rule: the answer is a refusal that names the missing thing -
 * «مابقدرش» and the reason - and a refusal with the name is RIGHT, not a question.
 *
 * <p>Two reasons, and they are not the same sentence. A part of the phone or a technical word («ال cpu», «ال dns») has no
 * switch at all; a program («الكاميرا», «التقويم») is not a switch either. Neither is guessed: a thing that does have a
 * screen the phone publishes is left to {@link Setting}, which opens it.
 *
 * <p>Only the turn-off verbs land here. «شغل الكاميرا» is the camera app he wants opened, and that is the app table's
 * business, not a refusal.
 */
public final class NoSwitch {

    /** Said for a part or a technical word: what it is, and that there is no switch for it. */
    public static final String HARD_LINE = "مابقدرش %s الـ %s — مفيش مفتاح ليه في التليفون";

    /** Said for a program: a program is opened and closed, it is not switched off. main's own wording, 31 December. */
    public static final String PROGRAM_LINE = "مابقدرش %s %s — ده تطبيق مش مفتاح";

    /** The verbs that ask for a switch to be turned off. «شغل» is not one of them: it opens. */
    static final String[] OFF = {"اطفي", "أطفي", "طفي", "اقفل", "أقفل", "قفل", "قفلي", "اطفيلي"};

    /** word, and the name to say back. Latin words are matched as whole words, so «ip» is not inside «ship». */
    public static final String[][] HARD = {
            {"vpn", "VPN"}, {"proxy", "البروكسي"}, {"dns", "DNS"}, {"ip", "IP"}, {"mac", "MAC"},
            {"router", "الراوتر"}, {"modem", "المودم"}, {"server", "السيرفر"}, {"cloud", "الكلاود"},
            {"usb", "USB"}, {"sd", "كارت الميموري"}, {"ram", "الرام"}, {"rom", "الروم"},
            {"cpu", "المعالج"}, {"gpu", "كارت الشاشة"}, {"power", "الباور"}, {"charging", "الشحن"},
            {"adapter", "الأدابتر"}, {"cable", "الكابل"}, {"charger", "الشاحن"},
            {"infrared", "الإنفراريد"}, {"sensor", "السنسور"}, {"retina", "الريتنا"},
            {"wireless", "الوايرلس"}, {"nfc", "NFC"}, {"fingerprint", "البصمة"}, {"iris", "قزحية العين"},
            {"voice", "الصوت"}, {"speech", "الكلام"}, {"recognition", "التعرف"},
            {"assistant", "المساعد"}, {"google", "جوجل"}, {"siri", "سيري"}, {"alexa", "أليكسا"},
            {"cortana", "كورتانا"}, {"bixby", "بي كسبي"}, {"drive", "الدرايف"}, {"disk", "الهارد"},
    };

    /** A program he asked to switch off: opened and closed, never switched. */
    public static final String[][] PROGRAM = {
            {"الكاميرا", "الكاميرا"}, {"الالعاب", "الألعاب"}, {"المسجل", "المسجل"},
            {"التسجيل الصوتي", "التسجيل الصوتي"}, {"الفاكس", "الفاكس"}, {"السكانر", "السكانر"},
            {"الفيديو", "الفيديو"}, {"الصوتيات", "الصوتيات"}, {"البودكاست", "البودكاست"},
            {"الكتب", "الكتب"}, {"الطقس", "الطقس"}, {"الملاحة", "الملاحة"}, {"الاتجاهات", "الاتجاهات"},
            {"الويب", "الويب"}, {"التقييم", "التقييم"}, {"التعليقات", "التعليقات"}, {"الدعم", "الدعم"},
            {"سلة المهملات", "سلة المهملات"}, {"التذكيرات", "التذكيرات"}, {"التقويم", "التقويم"},
    };

    private NoSwitch() { }

    /** Whether he asked for a switch to be turned off at all. */
    public static boolean asksOff(String said) {
        String t = spaced(said);
        if (t.length() == 0) return false;
        for (int i = 0; i < OFF.length; i++) if (has(t, OFF[i])) return true;
        return false;
    }

    /** The name to say back, or "" when this is not one of them. */
    public static String name(String said) {
        if (!asksOff(said)) return "";
        String t = spaced(said);
        for (int i = 0; i < HARD.length; i++) if (matches(t, HARD[i][0])) return HARD[i][1];
        // «اطفي وضع الالعاب» is a mode, and the phone has a screen for it: the mode word in front makes it Setting's
        // business, not a program to refuse (the gate's own run caught this row: it went SETTING and my first table
        // called it a refusal, which would have counted a right answer wrong)
        if (has(t, "وضع")) return "";
        for (int i = 0; i < PROGRAM.length; i++) if (matches(t, PROGRAM[i][0])) return PROGRAM[i][1];
        return "";
    }

    /** Whether the name is a program, so the sentence says a program is not a switch. */
    public static boolean program(String said, String name) {
        for (int i = 0; i < PROGRAM.length; i++) if (PROGRAM[i][1].equals(name)) return true;
        return false;
    }

    /** The line he hears: a refusal, and the thing that is missing named inside it. */
    public static String line(String said, String name) {
        if (name == null || name.length() == 0) return "";
        // the verb he said, said back: «قفل التسجيل الصوتي» is answered «مابقدرش أقفل التسجيل الصوتي» (main, 31 December)
        String verb = closes(said) ? "أقفل" : "أطفي";
        return program(said, name) ? String.format(PROGRAM_LINE, verb, name) : String.format(HARD_LINE, verb, name);
    }

    /** Whether he said the closing verb rather than the switching-off one. */
    static boolean closes(String said) {
        String t = spaced(said);
        return has(t, "قفل") || has(t, "اقفل") || has(t, "أقفل") || has(t, "قفلي");
    }

    /** The whole answer for a sentence, or "" when it is not one of these. */
    public static String answer(String said) {
        String n = name(said);
        return n.length() == 0 ? "" : line(said, n);
    }

    static String spaced(String said) {
        if (said == null) return "";
        String t = NameSlot.norm(Normalize.of(said));
        t = t.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        t = t.replaceAll("\\s+", " ").toLowerCase();
        // THE LAST LETTER OF AN ARABIC WORD IS NOT WHAT NAMES IT (31 December): the app's own verb fixing turns
        // «التسجيل الصوتي» into «التسجيل الصوت» before the parser reads it, so «قفل التسجيل الصوتي» reached this table
        // as a word it did not know and asked «مفهمتش» - the app's own reading, and a row the set expects refused.
        // Both sides lose the same last letter, so the name is still the name.
        String[] w = t.split(" ");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            if (i > 0) b.append(' ');
            b.append(stem(w[i]));
        }
        return b.toString();
    }

    /** An Arabic word without the letter the verb fixing shaved off; a Latin word is left exactly as it is. */
    static String stem(String w) {
        if (w.length() < 4) return w;
        for (int i = 0; i < w.length(); i++) if (w.charAt(i) >= 'a' && w.charAt(i) <= 'z') return w;
        char last = w.charAt(w.length() - 1);
        return last == 'ي' || last == 'ة' || last == 'ه' ? w.substring(0, w.length() - 1) : w;
    }

    static boolean has(String spaced, String word) {
        return (" " + spaced + " ").indexOf(" " + spaced(word) + " ") >= 0;
    }

    /** A Latin word is a whole token; an Arabic name may be two words. */
    static boolean matches(String spaced, String word) {
        String w = spaced(word);
        if (w.length() == 0) return false;
        return has(spaced, w);
    }
}
