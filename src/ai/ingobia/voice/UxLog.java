package ai.ingobia.voice;

/**
 * The user-experience line: one JSON object per utterance, masked before it is written, and the file's own
 * header so that a file found on a phone explains itself.
 *
 * The consent sentence and the field list below are the approved wording, verbatim. This class does not decide
 * whether to collect: the switch does, and turning it off stops collection immediately.
 *
 * The rule that matters: a field that cannot be masked with confidence is DROPPED, and the line says which
 * fields were dropped. A line that quietly carried a name would be worse than a missing field.
 */
public final class UxLog {

    /** What he reads before he turns it on. Approved 12 Dec. */
    public static final String CONSENT =
            "لو شغّلت التسجيل، البرنامج هيكتب في ملف على تليفونك: الأمر اللي قلته بعد ما نشيل الأسماء والأرقام، "
            + "والبرنامج اللي اتفتح، واللي حصل بعده، والوقت. الملف بيفضل على تليفونك ومايتبعتش لحد لوحده. "
            + "تقدر تشوفه وتمسحه في أي وقت، وتقدر تقفل التسجيل من هنا في أي لحظة.";

    /** The fields, in the plain words he reads in the app. */
    public static final String[] FIELDS = {
            "نوع السمع: محرك التليفون ولا المحرك اللي جوه البرنامج",
            "المسار: قواعد ولا موديل",
            "الأمر اللي اتفهم",
            "أول اختيار وتاني اختيار والدرجة",
            "إذا سألك تعيد ولا لأ وليه",
            "اللي حصل بعدها: تم ولا لأ",
            "الوقت اللي خده",
            "سخونة التليفون",
            "إصدار البرنامج والموديل والقاموس",
            "قالها تاني في أقل من عشر ثواني",
    };

    /**
     * The device, in the words that decide the capture path: Android version and API level, the maker and the
     * model, and whether this API level has AccessibilityService.takeScreenshot at all. The capture route is a
     * consent dialog below API 30 and nothing above it, so the file has to say which side of that line the
     * phone is on rather than us assuming it.
     */
    public static String deviceFacts(String release, int sdk, String maker, String model, boolean screenshot) {
        return "Android " + safe(release) + " (API " + sdk + ") · " + safe(maker) + " " + safe(model)
                + " · takeScreenshot: " + (screenshot ? "yes" : "no");
    }

    /** The first line of every file: what it is, what it does not contain, and what produced it. */
    public static String header(String appVersion, String modelVersion, String lexiconVersion) {
        return header(appVersion, modelVersion, lexiconVersion, "");
    }

    public static String header(String appVersion, String modelVersion, String lexiconVersion, String device) {
        return "# Ingobia AI user-experience log"
                + " | what: one masked line per spoken command"
                + " | not in it: names, phone numbers, message bodies, screen text"
                + " | fields that could not be masked are dropped and named in the line"
                + " | app " + safe(appVersion) + " model " + safe(modelVersion) + " lexicon " + safe(lexiconVersion)
                + (device == null || device.trim().length() == 0 ? "" : " | device " + device.trim())
                + " | made on the phone, never uploaded by the app";
    }

    /**
     * One line. Every free-text value goes through LogMask; a value that still looks like it carries a name or
     * a number is dropped and named. The booleans and numbers are what the decision needed, and nothing else.
     */
    public static String line(String engine, String path, String intent, String[] names, String top1, double p1,
                              String top2, double p2, boolean askedAgain, String askedWhy,
                              String outcome, long ms, String thermal, String versions, boolean saidAgain) {
        StringBuilder dropped = new StringBuilder();
        String in = maskUtterance(intent, names);
        String why = keep(askedWhy, "asked_why", dropped);
        String out = keep(outcome, "outcome", dropped);
        StringBuilder b = new StringBuilder("{");
        b.append("\"engine\":").append(q(safe(engine)));
        b.append(",\"path\":").append(q(safe(path)));
        b.append(",\"intent\":").append(q(in));
        b.append(",\"top1\":").append(q(safe(top1)));
        b.append(",\"p1\":").append(round(p1));
        b.append(",\"top2\":").append(q(safe(top2)));
        b.append(",\"p2\":").append(round(p2));
        b.append(",\"asked\":").append(askedAgain);
        b.append(",\"asked_why\":").append(q(why));
        b.append(",\"outcome\":").append(q(out));
        b.append(",\"ms\":").append(ms);
        b.append(",\"thermal\":").append(q(safe(thermal)));
        b.append(",\"versions\":").append(q(safe(versions)));
        b.append(",\"said_again\":").append(saidAgain);
        if (dropped.length() > 0) b.append(",\"dropped\":[").append(dropped).append("]");
        b.append("}");
        return b.toString();
    }

    /**
     * The utterance, kept, with the names and the numbers replaced and the shape left intact:
     * «ابعت رسالة لمحمود بكرة الساعة ٧» becomes «ابعت رسالة لـ[اسم] بكرة الساعة [رقم]».
     *
     * This is the field that makes his real speech a test set, so it is never dropped. What is removed is the
     * identity, not the sentence: a contact or app name becomes [اسم] or [برنامج], any run of three or more
     * digits becomes [رقم], and a token that is neither is kept as it is. Message bodies and screen text never
     * reach this method at all.
     */
    public static String maskUtterance(String said, String[] names) {
        if (said == null) return "";
        String[] tok = said.trim().split("\\s+");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < tok.length; i++) {
            String t = tok[i];
            String out;
            if (digitsIn(t) >= 3) out = "[رقم]";
            else if (isName(t, names)) out = "[اسم]";
            else out = t;
            if (b.length() > 0) b.append(' ');
            b.append(out);
        }
        return b.toString();
    }

    /** True when the token is one of the known names, with or without a glued preposition. */
    static boolean isName(String token, String[] names) {
        if (names == null || names.length == 0) return false;
        String t = NameSlot.norm(Normalize.of(token)).trim();
        if (t.length() == 0) return false;
        String bare = t;
        char c = t.charAt(0);
        if (t.length() > 1 && (c == '\u0644' || c == '\u0628' || c == '\u0648' || c == '\u0641' || c == '\u0643')) bare = t.substring(1);
        for (int i = 0; i < names.length; i++) {
            String n = NameSlot.norm(Normalize.of(names[i] == null ? "" : names[i])).trim();
            if (n.length() < 2) continue;
            if (t.equals(n) || bare.equals(n)) return true;
        }
        return false;
    }

    static int digitsIn(String s) {
        int d = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '0' && c <= '9') || (c >= '\u0660' && c <= '\u0669')) d++;
        }
        return d;
    }

    /** A free-text value, masked; "" and named as dropped when masking cannot make it safe. */
    static String keep(String raw, String field, StringBuilder dropped) {
        if (raw == null || raw.trim().length() == 0) return "";
        String masked = LogMask.mask(raw.trim());
        if (masked == null || looksUnsafe(masked) || hasArabic(masked)) {
            if (dropped.length() > 0) dropped.append(',');
            dropped.append(q(field));
            return "";
        }
        return masked;
    }

    /**
     * What "cannot be masked with confidence" looks like: a run of digits, a line break, or a value long enough
     * to be a sentence rather than a label.
     */
    static boolean looksUnsafe(String s) {
        int digits = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') digits++;
            if (c >= '\u0660' && c <= '\u0669') digits++;
        }
        if (digits >= 4) return true;
        if (s.indexOf('\n') >= 0) return true;
        return s.length() > 60;
    }

    static boolean hasArabic(String s) {
        for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c >= 0x0600 && c <= 0x06FF) return true; }
        return false;
    }

    static String round(double v) { return String.valueOf(Math.round(v * 1000.0) / 1000.0); }

    static String safe(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < 40; i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') { b.append(' '); continue; }
            if (c < 0x20) { b.append(' '); continue; }
            b.append(c);
        }
        return b.toString().trim();
    }

    static String q(String s) { return "\"" + s + "\""; }

    private UxLog() { }
}
