package ai.ingobia.voice;

/**
 * A stretch of time, read from the root of the unit and not from one spelling of it (main, 24 December).
 *
 * <p>The defect that taught this: «بعد ٣ ايام» rang at three in the morning the next day, and «بعد ٣ اسابيع» was not a
 * length at all. Both are the same defect - a unit was recognised by its exact spelling, so any plural nobody had
 * written into a list fell through to the clock, and the count in front of it was read as an hour.
 *
 * <p>So the unit is matched by its root (دقيق، ساع، يوم، اسبوع، شهر، سنة) with every shape the dialect uses: singular,
 * dual, broken plural, sound plural, and the hamza and ya written any way. A count or a dual in front of a unit is a
 * length, and a number that is a length is never a clock.
 */
public final class Length {

    private Length() { }

    /** The roots, with what one of each is worth in milliseconds. */
    static final String[] ROOTS = {"دقيق", "ساع", "يوم", "اسبوع", "شهر", "سنه"};
    static final long[] UNIT_MS = {
        60L * 1000,               // a minute
        60L * 60 * 1000,          // an hour
        24L * 60 * 60 * 1000,     // a day
        7L * 24 * 60 * 60 * 1000, // a week
        30L * 24 * 60 * 60 * 1000,// a month
        365L * 24 * 60 * 60 * 1000// a year
    };

    /** The length in the sentence, or -1 when it carries none. */
    public static long of(String said) {
        if (said == null) return -1;
        String s = NameSlot.norm(Normalize.of(said)).replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
                .replace("ى", "ي").replace("ة", "ه").trim();
        String[] w = s.split("\\s+");
        for (int i = 0; i < w.length; i++) {
            int root = rootOf(w[i]);
            if (root < 0) continue;
            // «نص ساعة» and «ربع ساعة» carry no number: a half and a quarter of the unit he named
            if (i > 0 && (w[i - 1].equals("نص") || w[i - 1].equals("نصف"))) return UNIT_MS[root] / 2;
            if (i > 0 && w[i - 1].equals("ربع")) return UNIT_MS[root] / 4;
            long n = countBefore(w, i);
            if (n <= 0) continue;
            long ms = n * UNIT_MS[root];
            // «ساعة ونص»، «يوم ونص»: the half after the unit; «ساعتين وربع»: the quarter after it
            if (i + 1 < w.length && (w[i + 1].equals("ونص") || w[i + 1].equals("ونصف"))) ms += UNIT_MS[root] / 2;
            if (i + 1 < w.length && (w[i + 1].equals("وربع") || w[i + 1].equals("وربع ساعه"))) ms += UNIT_MS[root] / 4;
            // «ساعة إلا ربع»: the quarter taken away, and it is the same shape as «ونص» read the other way
            if (i + 2 < w.length && (w[i + 1].equals("الا") || w[i + 1].equals("إلا"))) {
                if (w[i + 2].equals("ربع")) ms -= UNIT_MS[root] / 4;
                else if (w[i + 2].equals("تلت")) ms -= UNIT_MS[root] / 3;
                else if (w[i + 2].equals("نص")) ms -= UNIT_MS[root] / 2;
            }
            return ms;
        }
        return -1;
    }

    /** Which root a word carries, or -1. Every shape of the word matches: دقايق، دقائق، ساعتين، أيام، أسابيع، شهور. */
    static int rootOf(String word) {
        if (word == null || word.length() < 3) return -1;
        for (int i = 0; i < ROOTS.length; i++) {
            if (word.startsWith(ROOTS[i])) return i;
            // «سنه» is written with a ha, «سنين» and «سنوات» carry the same root
            if (ROOTS[i].equals("سنه") && (word.startsWith("سنين") || word.startsWith("سنوات")
                    || word.startsWith("سنت"))) return i;
            // «ايام» loses the ي of «يوم»: the root is the two letters around it
            if (ROOTS[i].equals("يوم") && word.startsWith("ايام")) return i;
            if (ROOTS[i].equals("اسبوع") && word.startsWith("اسابيع")) return i;
            if (ROOTS[i].equals("شهر") && word.startsWith("شهور")) return i;
            if (ROOTS[i].equals("شهر") && word.startsWith("اشهر")) return i;
            if (ROOTS[i].equals("دقيق") && (word.startsWith("دقايق") || word.startsWith("دقائق"))) return i;
        }
        return -1;
    }

    /** The count in front of the unit: a digit, a spoken number, or a dual that carries its own two. */
    static long countBefore(String[] w, int at) {
        String word = w[at];
        // a dual is two by itself: ساعتين، يومين، اسبوعين، شهرين، سنتين
        if (word.endsWith("ين") || word.endsWith("ان")) return 2;
        // «نص ساعة» is half an hour and «ربع ساعة» a quarter, and they carry no number
        if (at > 0) {
            String before = w[at - 1];
            if (before.equals("نص") || before.equals("نصف")) return 0;      // handled as a half below
            if (before.equals("ربع")) return 0;
        }
        if (at == 0) return 1;                                              // «ساعة» alone is one hour
        String d = Numbers.digits(w[at - 1]);
        try {
            long n = Long.parseLong(d);
            if (n >= 1 && n <= 400) return n;
        } catch (Exception ignored) { }
        return 1;
    }
}
