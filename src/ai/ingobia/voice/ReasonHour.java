package ai.ingobia.voice;

/**
 * The hour a reason implies, when he said a reason and no time.
 *
 * <p>Main's table, 31 December: «نوم / أنام / أنام بدري → ١٠ بالليل، دوا / حبوب / فيتامين / حقنة → ٨ الصبح، فطار → ٨
 * الصبح، غدا → ٢ الضهر، عشا → ٨ بالليل، تمرين / جيم / مشي → ٦ بالليل. أي سبب تاني → ٨ الصبح زي ما هو.» And the three
 * rules that came with it: the table is a suggestion, not a decision - the question has to read as a suggestion and his
 * answer changes the time; a reason that is not in the table gets no invented hour, eight in the morning is the only
 * default; and the table lives in one place, with a test that every line of it comes out right in both families (the
 * alarm and the reminder).
 *
 * <p>Word identity, never a substring: a word that merely contains a table word is not that word - «النملة» is not
 * «نوم», and the table is asked word by word. What the bare form does fold is the way the word is written: a trailing
 * ه or ة is dropped, so «النومه» and «النوم» are one word and the sentence is ten at night, and «حقنة» and «حقنه» are
 * one word too. This comment used to say «نومة» is not the reason while bare() folded it, so the code and the comment
 * disagreed and nothing measured which was meant (found 2 January 2027 by mutation M10, which removes the fold and
 * survived the suite; test/ReasonFormTest.java now pins the fold in both families). The fold is the behaviour: in
 * Egyptian Arabic «نومة» is also a nap, so ten at night is the bedtime reading of a word that can mean either, and
 * that reading is what the app gives - written here as a limit, not as a settled question.
 */
public final class ReasonHour {

    private ReasonHour() { }

    /** The words and the hour they mean, in main's order. One table, and nothing else in this tree carries an hour. */
    public static final String[][] TABLE = {
            // «بدري» is not a line of this table: on its own it is not a reason, it is his word for an hour he has in
            // mind and has not said, and the alarm already answers it with «بدري يعني الساعة كام؟» - a rule older than
            // this table and tested. «أنام بدري» still lands on ten at night through «انام». (main, 31 December: a
            // table line that disagrees with an older tested rule is corrected, not the rule.)
            {"نوم", "22"}, {"النوم", "22"}, {"انام", "22"}, {"أنام", "22"},
            {"دوا", "8"}, {"الدوا", "8"}, {"حبوب", "8"}, {"الحبوب", "8"}, {"فيتامين", "8"}, {"فيتامينات", "8"},
            {"حقنة", "8"}, {"حقنه", "8"},
            {"فطار", "8"}, {"الفطار", "8"}, {"فطور", "8"}, {"الفطور", "8"},
            {"غدا", "14"}, {"الغدا", "14"}, {"غداء", "14"}, {"الغداء", "14"},
            // main, 31 December: «العشا» is nine at night in Egypt, and the app's own reading of the word wins over the
            // table's first draft - the same word must not give two times depending on the sentence («نبهني العشا» and
            // «حط تنبيه العشا» are the same time). A table line that disagrees with an older tested rule is corrected,
            // not the rule.
            {"عشا", "21"}, {"العشا", "21"}, {"عشاء", "21"}, {"العشاء", "21"},
            {"تمرين", "18"}, {"التمرين", "18"}, {"جيم", "18"}, {"الجيم", "18"}, {"مشي", "18"}, {"المشي", "18"},
    };

    /** The only default: eight in the morning, for a reason that is not in the table. */
    public static final int DEFAULT = 8;

    /**
     * Whether a reason in the table is actually in the sentence (main, 31 December): the default hour belongs to a
     * reason the table knows, or to a day he named - not to every reminder. «فكرني أبعت للمدير الرسالة» has no reason
     * in the table, so it asks; «حط منبه للدوا» has one, so it is set at eight.
     */
    public static boolean known(String said) {
        String[] w = said == null ? new String[0] : NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        for (int i = 0; i < w.length; i++) {
            if (w[i].length() == 0) continue;
            String bare = bare(w[i]);
            for (int j = 0; j < TABLE.length; j++) {
                String t = NameSlot.norm(Normalize.of(TABLE[j][0]));
                if (w[i].equals(t) || bare.equals(bare(t))) return true;
            }
        }
        return false;
    }

    /** The hour the reason implies, or {@link #DEFAULT} when it is not in the table. */
    public static int hour(String said) {
        String[] w = Volume.words(said);
        if (w.length == 0) return DEFAULT;
        for (int i = 0; i < w.length; i++) {
            String bare = bare(w[i]);
            for (int j = 0; j < TABLE.length; j++) {
                String t = NameSlot.norm(Normalize.of(TABLE[j][0]));
                if (w[i].equals(t) || bare.equals(bare(t))) return Integer.parseInt(TABLE[j][1]);
            }
        }
        return DEFAULT;
    }

    /**
     * The word without the preposition and article people actually put in front of it (main, 31 December: the table
     * worked on the bare form and not on the way people talk - «حط منبه للنوم» and «فكرني بالغدا» fell back to eight in
     * the morning while «نبهني على النوم» worked). «للنوم» و«بالنوم» و«كالتمرين» و«فالغدا» و«النوم» و«نوم» are the same
     * word, and the table is asked once, on the bare form.
     */
    static String bare(String w) {
        String s = w == null ? "" : w;
        // «عال» is the same preposition said the Egyptian way (main, 31 December: «نبهني عالغدا» offered eight in the
        // morning while «بالغدا» offered two in the afternoon)
        String[] fronts = {"لل", "بال", "كال", "فال", "عال", "ال", "ل", "ب"};
        boolean cut = true;
        while (cut) {
            cut = false;
            for (int i = 0; i < fronts.length; i++) {
                String f = NameSlot.norm(Normalize.of(fronts[i]));
                if (s.length() > f.length() + 1 && s.startsWith(f)) {
                    s = s.substring(f.length());
                    cut = true;
                    break;
                }
            }
        }
        if (s.length() > 2 && (s.endsWith("ه") || s.endsWith("ة"))) s = s.substring(0, s.length() - 1);
        return s;
    }

    /** The hour in the words he says it with: «٨ الصبح»، «٢ الضهر»، «٦ بالليل»، «١٠ بالليل». */
    public static String spoken(int hour) {
        String digits = Calc.toArabicDigits(String.valueOf(hour > 12 ? hour - 12 : hour));
        if (hour < 12) return digits + " الصبح";
        if (hour < 17) return digits + " الضهر";
        return digits + " بالليل";
    }
}
