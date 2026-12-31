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
 * <p>Word identity, never a substring: «نوم» is the reason, «نومة» is not.
 */
public final class ReasonHour {

    private ReasonHour() { }

    /** The words and the hour they mean, in main's order. One table, and nothing else in this tree carries an hour. */
    public static final String[][] TABLE = {
            {"نوم", "22"}, {"النوم", "22"}, {"انام", "22"}, {"أنام", "22"}, {"بدري", "22"}, {"بدرى", "22"},
            {"دوا", "8"}, {"الدوا", "8"}, {"حبوب", "8"}, {"الحبوب", "8"}, {"فيتامين", "8"}, {"فيتامينات", "8"},
            {"حقنة", "8"}, {"حقنه", "8"},
            {"فطار", "8"}, {"الفطار", "8"}, {"فطور", "8"}, {"الفطور", "8"},
            {"غدا", "14"}, {"الغدا", "14"}, {"غداء", "14"}, {"الغداء", "14"},
            {"عشا", "20"}, {"العشا", "20"}, {"عشاء", "20"}, {"العشاء", "20"},
            {"تمرين", "18"}, {"التمرين", "18"}, {"جيم", "18"}, {"الجيم", "18"}, {"مشي", "18"}, {"المشي", "18"},
    };

    /** The only default: eight in the morning, for a reason that is not in the table. */
    public static final int DEFAULT = 8;

    /** The hour the reason implies, or {@link #DEFAULT} when it is not in the table. */
    public static int hour(String said) {
        String[] w = Volume.words(said);
        if (w.length == 0) return DEFAULT;
        for (int i = 0; i < w.length; i++) {
            String bare = w[i].startsWith("ال") && w[i].length() > 3 ? w[i].substring(2) : w[i];
            for (int j = 0; j < TABLE.length; j++) {
                String t = NameSlot.norm(Normalize.of(TABLE[j][0]));
                if (w[i].equals(t) || bare.equals(t)) return Integer.parseInt(TABLE[j][1]);
            }
        }
        return DEFAULT;
    }

    /** The hour in the words he says it with: «٨ الصبح»، «٢ الضهر»، «٦ بالليل»، «١٠ بالليل». */
    public static String spoken(int hour) {
        String digits = Calc.toArabicDigits(String.valueOf(hour > 12 ? hour - 12 : hour));
        if (hour < 12) return digits + " الصبح";
        if (hour < 17) return digits + " الضهر";
        return digits + " بالليل";
    }
}
