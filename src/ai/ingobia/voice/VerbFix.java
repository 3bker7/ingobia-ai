package ai.ingobia.voice;

/**
 * جدول صغير للأفعال اللي التفريغ بيسمعها غلط، ومش مصحح عام.
 *
 * <p>المصحح العام بيصلّح لأشهر كلمة في القاموس، وده بيضر الأوامر: «سترمي» ← «ستوري». اللي بيكسر الأفعال حاجة تانية:
 * الكلمة بتتسمع كلمة تانية من نفس عيلة الأفعال، والمعنى بيضيع كله. الجدول ده **محدود** على أفعال الخمس عائلات بس،
 * واللي مش في الجدول مابيتلمسش.
 *
 * <p>المصدر: تقسيم البوت لفشل الصوت الحقيقي (١٦ ديسمبر) — ١٠ من ٣١ فشل كانوا الشكل ده.
 */
public final class VerbFix {

    /** اللي اتسمع ← اللي اتقال. الأطول الأول، عشان «حتى منبه» تتنضف قبل «منبه» لوحدها. */
    private static final String[][] PAIRS = {
            {"حتى منبه", "حط منبه"}, {"حتي منبه", "حط منبه"}, {"خطة منبه", "حط منبه"}, {"خطه منبه", "حط منبه"},
            {"حطة منبه", "حط منبه"}, {"حطه منبه", "حط منبه"},
            {"حتى ميعاد", "حط ميعاد"}, {"حتي ميعاد", "حط ميعاد"}, {"خطة ميعاد", "حط ميعاد"},
            {"حطم عادوا", "حط ميعاد"}, {"حطم معاد", "حط ميعاد"}, {"حطم ميعاد", "حط ميعاد"},
            {"ندهني", "نبهني"}, {"ندهنى", "نبهنى"}, {"نده لي", "نبهني"},
            {"صحيح اني", "صحيني"}, {"صحيحنى", "صحيني"}, {"صحيحني", "صحيني"},
            {"فكرني منبه", "فكرني"}, {"احسب لي", "احسبلي"}
    };

    private VerbFix() { }

    /** الجملة بعد ما الأفعال اللي التفريغ سمعها غلط بترجع لشكلها. اللي مش في الجدول مابيتلمسش. */
    public static String fix(String said) {
        if (said == null || said.length() == 0) return "";
        String out = said;
        for (int i = 0; i < PAIRS.length; i++) {
            out = replace(out, PAIRS[i][0], PAIRS[i][1]);
        }
        return out;
    }

    /** A whole-word replacement: «حتى» inside «حتى الآن» is the same word, but a substring of a longer word is not. */
    static String replace(String said, String heard, String meant) {
        String h = heard.trim();
        if (h.length() == 0 || said.indexOf(h) < 0) return said;
        StringBuilder b = new StringBuilder(said.length() + 8);
        int from = 0;
        while (true) {
            int at = said.indexOf(h, from);
            if (at < 0) { b.append(said.substring(from)); break; }
            int end = at + h.length();
            boolean leftOk = at == 0 || !isLetter(said.charAt(at - 1));
            boolean rightOk = end >= said.length() || !isLetter(said.charAt(end));
            if (leftOk && rightOk) {
                b.append(said, from, at).append(meant);
                from = end;
            } else {
                b.append(said, from, end);
                from = end;
            }
        }
        return b.toString();
    }

    static boolean isLetter(char c) {
        return (c >= 'ء' && c <= 'ي') || (c >= 'أ' && c <= 'ؤ') || (c >= 0x0660 && c <= 0x0669)
                || (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == 'ى' || c == 'ة';
    }

    /** The pairs, so a test can walk them instead of repeating them. */
    public static String[][] pairs() { return PAIRS; }
}
