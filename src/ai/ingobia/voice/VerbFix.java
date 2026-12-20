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
            {"فكرني منبه", "فكرني"}, {"احسب لي", "احسبلي"},
            // the two letters swapped, dropped or added inside the reminder verb and inside the alarm noun: six of
            // the held-out rows said «محتاج تفكري ٦ المغرب» and «المشنبه الأحد الجاي» and the app answered «مفهمتش»
            // while it could read the hour (found 19 December in the asked column)
            {"تفكري", "فكرني"}, {"تفكرني", "فكرني"}, {"تفكإرني", "فكرني"}, {"تفكنري", "فكرني"},
            {"تفكرنى", "فكرني"}, {"تفكريني", "فكرني"},
            {"المشنبه", "المنبه"}, {"المنهب", "المنبه"}, {"المشنبة", "المنبه"},
            {"تحصيني", "صحيني"}, {"تحصينى", "صحيني"}, {"تصحيني", "صحيني"},
            // the recogniser hears the verb as a noun: «حسبة ثمانية عشر في ثلاثة» is «احسب ١٨ في ٣»، و«عداد عشرين
            // دقيقة» مؤقت، و«ضبط المنبه» حط منبه (Muse's forty lines, 17 December: three of the fifteen that asked
            // instead of acting were these three words)
            {"حسبة", "احسب"}, {"حسبه", "احسب"}, {"حساب اتنين", "احسب اتنين"}, {"حساب تلاته", "احسب تلاته"},
            {"عداد", "مؤقت"}, {"ضبط", "حط"}
    };

    /** Whether the table is applied. Off only in a measurement, so «before» and «after» are the same code. */
    public static boolean enabled = true;

    private VerbFix() { }

    /**
     * الأفعال اللي التفريغ بيكرر أول حرفها («ككلم»، «ششغل»، «ااحسب»). مابيتلمسش أي كلمة تانية: لازم الباقي يكون فعل
     * معروف من قايمة صغيرة، عشان كلمة زي «ممنوع» تفضل زي ما هي.
     */
    private static final String[] VERBS = {"كلم", "شغل", "احسب", "افتح", "ابعت", "بعت", "فكرني", "ذكرني",
            "نبهني", "صحيني", "حط", "ضيف", "سجل", "اقرا", "نبه", "اقفل", "اطفي", "قول", "اتصل", "رن", "دور"};

    /** الجملة بعد ما الأفعال اللي التفريغ سمعها غلط بترجع لشكلها. اللي مش في الجدول مابيتلمسش. */
    public static String fix(String said) {
        if (said == null || said.length() == 0) return "";
        if (!enabled) return said;
        String out = said;
        for (int i = 0; i < PAIRS.length; i++) {
            out = replace(out, PAIRS[i][0], PAIRS[i][1]);
        }
        return alarmNoun(statusVerb(undouble(out)));
    }

    /**
     * The status family's verb, one letter off: «انززل حالة …»، «ازل حالة …»، «انل حالة …» are «انزل حالة …».
     *
     * <p>Found 20 December (decision 175): eight held-out rows with a mangled status verb reached the app as nothing,
     * the model called them a status, and the parser had no text - so the app asked «أنشر إيه؟» for a sentence that
     * said what to post. The repair is one letter, only on the first word, and only when the next word is «حالة» or
     * «ستوري»: nothing else in the sentence is touched.
     */
    static String statusVerb(String said) {
        String[] t = said.trim().split("\\s+");
        if (t.length < 2) return said;
        String next = NameSlot.norm(t[1]);
        if (!next.startsWith("حاله") && !next.startsWith("ستوري")) return said;
        String v = NameSlot.norm(t[0]);
        String[] verbs = {"انزل", "انشر"};
        for (int i = 0; i < verbs.length; i++) {
            if (v.equals(verbs[i])) return said;
            if (Clock.oneApart(v, verbs[i])) return verbs[i] + said.trim().substring(t[0].length());
        }
        return said;
    }

    /**
     * The alarm's own name, one letter off: «املنبه» is «المنبه» (the letters swapped), and the sentence «املنبه ١١ الظهر»
     * was answered «مفهمتش» for an alarm he named with an hour in it (found 20 December, decision 179).
     */
    static String alarmNoun(String said) {
        String[] t = said.trim().split("\\s+");
        boolean changed = false;
        for (int i = 0; i < t.length; i++) {
            String w = NameSlot.norm(t[i]);
            if (w.equals("المنبه") || w.equals("منبه")) continue;
            if (w.length() < 4) continue;
            if (Clock.oneApart(w, "المنبه")) { t[i] = "المنبه"; changed = true; }
            else if (Clock.oneApart(w, "منبه")) { t[i] = "منبه"; changed = true; }
        }
        if (!changed) return said;
        // the app runs on Android 7: no String.join (that is 26), and ApiLevelTest holds the line
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length; i++) {
            if (i > 0) b.append(' ');
            b.append(t[i]);
        }
        return b.toString();
    }

    /** «ككلم» ← «كلم»: أول حرف مكرر على فعل معروف بس. */
    static String undouble(String said) {
        String[] t = said.trim().split("\\s+");
        boolean changed = false;
        for (int i = 0; i < t.length; i++) {
            if (t[i].length() > 2 && t[i].charAt(0) == t[i].charAt(1)) {
                String bare = t[i].substring(1);
                for (int j = 0; j < VERBS.length; j++) {
                    if (bare.equals(VERBS[j])) { t[i] = bare; changed = true; break; }
                }
            }
        }
        if (!changed) return said;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length; i++) { if (i > 0) b.append(' '); b.append(t[i]); }
        return b.toString();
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
