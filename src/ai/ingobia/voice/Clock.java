package ai.ingobia.voice;

/**
 * «نبهني ٧ الصبح»، «مؤقت ١٠ دقايق»، «فكرني بعد ساعة بـ…» — what to set, and the sentence that reads it
 * back so he hears the concrete time rather than the words he said. Pure; the Android calls are thin.
 */
public final class Clock {

    private Clock() { }

    public static final class Alarm {
        public final long at;
        public final String say;
        Alarm(long at, String say) { this.at = at; this.say = say; }
    }

    public static final class Timer {
        public final long ms;
        public final long firesAt;
        public final String what;   // for a reminder, the text to show
        public final String say;
        Timer(long ms, long firesAt, String what, String say) {
            this.ms = ms; this.firesAt = firesAt; this.what = what; this.say = say;
        }
    }

    /** «نبهني ٧ الصبح» — or a refusal when the hour was never said. */
    public static Alarm alarm(String said, long now) {
        When.Out w = When.resolve(said, now);
        if (!w.ok()) return new Alarm(0, w.why);
        return new Alarm(w.at, "المنبه اتظبط على " + When.readBack(w.at, said));
    }

    /** «مؤقت ١٠ دقايق» — minutes, or hours, read straight off the sentence. */
    public static Timer timer(String said, long now) {
        long ms = duration(said);
        if (ms <= 0) return new Timer(0, 0, "", "قوللي المدة — مثلاً «مؤقت ١٠ دقايق»");
        long at = now + ms;
        return new Timer(ms, at, "", "المؤقت على " + human(ms) + " — هيرن " + When.readBack(at, said));
    }

    /** «فكرني بعد ساعة بـ«كلم الدكتور»» — the duration and what he wants to be reminded of. */
    public static Timer reminder(String said, long now) {
        long ms = duration(said);
        if (ms <= 0) {
            // a reminder at a clock time or at an event, not only after a stretch of time: «نبهني ٧ الصبح»
            // and «فكرني لما أرجع البيت» were answered with a question because only a duration was read
            // (measured on the held-out slice, 15 December)
            When.Out w = When.resolve(said, now);
            if (w.ok() && w.at > now) {
                String what = text(said);
                if (what.length() == 0) what = rest(said);
                String say = "هفكرك " + w.said;
                if (what.length() > 0) say = say + " بـ«" + what + "»";
                return new Timer(w.at - now, w.at, what, say);
            }
            return new Timer(0, 0, "", "قوللي بعد قد إيه — مثلاً «فكرني بعد ساعة»");
        }
        String what = text(said);
        if (what.length() == 0) what = rest(said);
        long at = now + ms;
        String say = "هفكرك " + When.readBack(at, said);
        if (what.length() > 0) say = say + " بـ«" + what + "»";
        return new Timer(ms, at, what, say);
    }

    /** The duration in a sentence: «١٠ دقايق»، «ساعتين»، «نص ساعة»، «بعد ٣ ساعات». */
    public static long duration(String said) {
        String s = " " + NameSlot.norm(said) + " ";
        if (s.contains(" نص ساعه ") || s.contains(" نص ساعة ")) return 30L * 60 * 1000;
        if (s.contains(" ربع ساعه ") || s.contains(" ربع ساعة ")) return 15L * 60 * 1000;
        if (s.contains(" ساعتين ")) return 2L * 60 * 60 * 1000;
        // the pairs he says without a number: «بعد يومين», «بعد أسبوعين»
        if (s.contains(" يومين ")) return 2 * 24L * 60 * 60 * 1000;
        if (s.contains(" بعد يوم ") || s.endsWith(" بعد يوم")) return 24L * 60 * 60 * 1000;
        if (s.contains(" بعد اسبوع ") || s.contains(" بعد أسبوع ")) return 7 * 24L * 60 * 60 * 1000;
        if (s.contains(" اسبوعين ") || s.contains(" أسبوعين ")) return 14 * 24L * 60 * 60 * 1000;
        long n = -1;
        String[] tok = s.trim().split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            long v = count(tok[i]);
            if (v > 0) {
                n = v;
                // the unit is the word after the number
                String unit = i + 1 < tok.length ? tok[i + 1] : "";
                // «دقايق» and the mangled «دقاييق» are the same unit: the corrector picks the plural and the
                // doubling is how the recogniser writes it, so the stem decides and not the whole word
                // «دقيقة»، «دقايق»، «دقييقة»، «دقاييق»: the recogniser doubles a letter and the corrector picks the
                // plural, so the stem decides and not the whole word
                if (unit.contains("دقي") || unit.contains("دقا")) return n * 60L * 1000;
                if (unit.contains("ثاني") || unit.contains("ثواني")) return n * 1000L;
                if (unit.contains("ساع") || unit.contains("ساعت")) return n * 60L * 60 * 1000;
                if (unit.contains("يوم") || unit.contains("ايام") || unit.contains("أيام")) return n * 24L * 60 * 60 * 1000;
                if (unit.contains("اسبوع") || unit.contains("أسبوع")) return n * 7 * 24L * 60 * 60 * 1000;
            }
            if (tok[i].contains("ساعه") || tok[i].contains("ساعة")) return 60L * 60 * 1000;
        }
        return -1;
    }

    /**
     * The number as he says it: digits or the word. «بعد تلات ساعات» had no duration at all because only digits
     * were read, so the app asked «بعد قد إيه» for a time he had already given (the 590, 15 December: 34 of the
     * alarm rows and 34 of the reminder rows were asked like that).
     */
    static long count(String w) {
        String d = When.latinDigits(w);
        if (d.length() > 0) {
            try { return Long.parseLong(d); } catch (Throwable ignored) { return -1; }
        }
        String[] words = {"واحد", "اتنين", "تنين", "تلات", "تلاته", "تلاتة", "ثلاثه", "ثلاثة", "اربع", "اربعه",
            "أربع", "أربعة", "خمس", "خمسه", "خمسة", "ست", "سته", "ستة", "سبع", "سبعه", "سبعة", "تمان", "تمانيه",
            "تمانية", "تسع", "تسعه", "تسعة", "عشر", "عشره", "عشرة"};
        long[] values = {1, 2, 2, 3, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 6, 6, 6, 7, 7, 7, 8, 8, 8, 9, 9, 9, 10, 10, 10};
        for (int i = 0; i < words.length; i++) {
            if (w.equals(NameSlot.norm(Normalize.of(words[i])))) return values[i];
        }
        return -1;
    }

    /**
     * What he wants to be reminded of when he does not say «بـ»: «نبهني بعد نص ساعة طأفي النار» carries a request
     * inside the frame, and it was dropped without a word - the reminder was set and the action inside it was lost.
     * Anything after the time is the content, and it is named back to him before anything is set (his evaluation
     * of the Muse file, 15 December).
     */
    static String rest(String said) {
        if (said == null) return "";
        String n = NameSlot.norm(said).trim();
        if (n.length() == 0) return "";
        String[] t = n.split("\\s+");
        int last = -1;
        for (int i = 0; i < t.length; i++) {
            if (isTimeWord(t[i]) || count(t[i]) > 0) last = i;
        }
        if (last < 0 || last >= t.length - 1) return "";
        StringBuilder b = new StringBuilder();
        for (int i = last + 1; i < t.length; i++) { if (b.length() > 0) b.append(' '); b.append(t[i]); }
        return b.toString().trim();
    }

    static boolean isTimeWord(String w) {
        String[] words = {"ساعه", "ساعتين", "ساعات", "دقيقه", "دقايق", "دقيقتين", "نص", "ربع", "يوم", "يومين",
            "ايام", "اسبوع", "اسبوعين", "الصبح", "الظهر", "العصر", "المغرب", "العشا", "الفجر", "بكره", "النهارده",
            "دلوقتي", "حالا", "بعد", "بعدين"};
        for (int i = 0; i < words.length; i++) if (w.equals(NameSlot.norm(Normalize.of(words[i])))) return true;
        return false;
    }

    /** The words after «بـ» or «عن», which is what he wants to be reminded of. */
    public static String text(String said) {
        String s = said == null ? "" : said;
        int i = s.lastIndexOf(" بـ");
        if (i < 0) i = s.lastIndexOf(" عن ");
        if (i < 0) return "";
        String t = s.substring(i + 2).trim();
        t = t.replaceAll("^[\"«»]+|[\"«»]+$", "").trim();
        return t;
    }

    /** «١٠ دقايق»، «ساعتين»، «٣ ساعات» — how the duration is said back. */
    public static String human(long ms) {
        long min = Math.round(ms / 60000.0);
        if (min < 60) return Calc.toArabicDigits(String.valueOf(min)) + " دقايق";
        if (min == 60) return "ساعة";
        if (min == 120) return "ساعتين";
        if (min % 60 == 0) return Calc.toArabicDigits(String.valueOf(min / 60)) + " ساعات";
        return Calc.toArabicDigits(String.valueOf(min)) + " دقيقة";
    }
}
