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

    /**
     * NO FIXED SPAN: a month and a year are calendar quantities, and a function that answers them with a number is a trap
     * (main, 24 December). Six months is 180 days in some years and 185 in others; anyone who takes a number from here
     * and feels answered is the same mistake that rang «بعد ٣ شهور» at three in the morning. Only {@link #at} can answer
     * these, because only it knows the day it starts from.
     */
    public static final long CALENDAR = Long.MIN_VALUE;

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
        // «إلا» takes from the unit, and the number layer has already written it as a fraction: the minus is read from
        // the sentence itself, because the normalised form keeps the number and loses the sign
        boolean minus = said.contains("إلا") || said.contains("الا") || said.contains("-0");
        String s = NameSlot.norm(Normalize.of(said)).replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
                .replace("ى", "ي").replace("ة", "ه").trim();
        String[] w = s.split("\\s+");
        for (int i = 0; i < w.length; i++) {
            int root = rootOf(w[i]);
            if (root < 0) continue;
            double n = countBefore(w, i);
            // the number layer writes the half and the quarter as numbers, before the unit («بعد 0.5 ساعه») or after
            // it («بعد ساعه 0.5»، «بعد ساعه -0.25»). All three are the same unit and the same sum.
            if (i + 1 < w.length) {
                double fr = fraction(w[i + 1]);
                n += minus ? -Math.abs(fr) : fr;
            }
            // the words before the number layer turns them into a fraction: «إلا ربع»، «إلا نص» after the unit
            if (i + 2 < w.length && (w[i + 1].equals("الا") || w[i + 1].equals("إلا"))) {
                String q = w[i + 2];
                n -= q.equals("ربع") ? 0.25 : q.equals("نص") ? 0.5 : q.equals("تلت") ? 1.0 / 3.0 : 0;
            }
            if (n < 0) continue;
            // a stated zero is a length of zero, and it is not the same as no length at all (-1)
            if (n == 0) return 0;
            // a month and a year have no fixed span: they are calendar quantities, and at() is the only reader that can
            // answer them, because it knows the day it starts from
            if (root >= 4) return CALENDAR;
            return Math.round(n * UNIT_MS[root]);
        }
        return -1;
    }


    /**
     * The instant the sentence points at, counting months and years on the calendar (main, 24 December).
     *
     * <p>A month is a calendar month on the same day, and a day the next month does not have is clamped to that month's
     * last day: 31 January plus a month is 28 February, not 3 March. A year is a calendar year, so 29 February 2028
     * plus a year is 28 February 2029. The clock hour is kept as an hour, not as a difference in minutes, so a length
     * that crosses the twice-yearly time change still rings at the hour he said. Minutes and hours are a fixed
     * difference, a day and a week are calendar days.
     */
    public static long at(long now, String said) {
        if (said == null) return -1;
        boolean minus = said.contains("إلا") || said.contains("الا") || said.contains("-0");
        String s = NameSlot.norm(Normalize.of(said)).replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
                .replace("ى", "ي").replace("ة", "ه").trim();
        String[] w = s.split("\\s+");
        for (int i = 0; i < w.length; i++) {
            int root = rootOf(w[i]);
            if (root < 0) continue;
            double count = countBefore(w, i);
            double frac = 0;
            if (i + 1 < w.length) frac = fraction(w[i + 1]);
            if (minus) frac = -Math.abs(frac);
            if (i + 2 < w.length && (w[i + 1].equals("الا") || w[i + 1].equals("إلا"))) {
                String q = w[i + 2];
                frac -= q.equals("ربع") ? 0.25 : q.equals("نص") ? 0.5 : q.equals("تلت") ? 1.0 / 3.0 : 0;
            }
            if (count + frac <= 0) continue;
            return add(now, root, (int) Math.floor(count), frac);
        }
        return -1;
    }

    /** The length added to an instant, with the calendar units counted on the calendar. */
    static long add(long now, int root, int whole, double frac) {
        // minutes and hours are a fixed difference, and so is the fraction of them
        if (root == 0) return now + Math.round((whole + frac) * UNIT_MS[0]);
        if (root == 1) return now + Math.round((whole + frac) * UNIT_MS[1]);
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(now);
        if (root == 2) c.add(java.util.Calendar.DAY_OF_MONTH, whole);
        else if (root == 3) c.add(java.util.Calendar.DAY_OF_MONTH, whole * 7);
        else if (root == 4) c.add(java.util.Calendar.MONTH, whole);
        else c.add(java.util.Calendar.YEAR, whole);
        // the fraction is counted in the same calendar it came from: a quarter of a year is three months, so
        // «سنة إلا ربع» is nine months on the same day and not 274 days; half a month is fifteen days
        if (frac != 0) {
            if (root == 5) c.add(java.util.Calendar.MONTH, (int) Math.round(frac * 12));
            else c.add(java.util.Calendar.DAY_OF_MONTH,
                    (int) Math.round(frac * (root == 2 ? 1 : root == 3 ? 7 : 30)));
        }
        return c.getTimeInMillis();
    }

    /** A fraction a word carries: «0.5»، «-0.25»، «ونص»، «وربع»، «إلا ربع»، or 0. */
    static double fraction(String word) {
        if (word == null) return 0;
        String t = word.replace("+", "");
        try { return Double.parseDouble(t); } catch (Exception ignored) { }
        if (t.equals("ونص") || t.equals("ونصف")) return 0.5;
        if (t.equals("وربع")) return 0.25;
        if (t.equals("وتلت")) return 1.0 / 3.0;
        return 0;
    }

    /** The count in front of the unit: a digit, a spoken number, a fraction, or a dual that carries its own two. */
    static double countBefore(String[] w, int at) {
        String word = w[at];
        // A COUNT IN FRONT IS THE COUNT, and a word's ending never overrides it (found 24 December, sweeping the unit
        // shapes: «بعد ٥ سنين» came back as two years). «سنين» ends like a dual and is the plural of «سنة», so the
        // ending said two over the number he said. The ending is only read when there is no number to read instead.
        if (at > 0) {
            String before = w[at - 1];
            if (before.equals("نص") || before.equals("نصف")) return 0.5;
            if (before.equals("ربع")) return 0.25;
            String d = Numbers.digits(before);
            try {
                double f = Double.parseDouble(d);
                // A ZERO IS A COUNT (2 January): «بعد صفر دقايق» was read as a bare unit - one minute - because a
                // zero was refused here and the word fell through to "«ساعة» alone is one hour". A count he said is
                // the count, zero included; what the caller does with a zero is the caller's question.
                if (f >= 0 && f <= 400) return f;
            } catch (Exception ignored) { }
        }
        if (word.endsWith("ين") || word.endsWith("ان")) return 2;   // a dual carries its own two
        return 1;                                                    // «ساعة» alone is one hour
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

}
