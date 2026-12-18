package ai.ingobia.voice;

/**
 * «كل يوم»، «كل أسبوع»، «كل شهر»، «كل ساعة»: a reminder that comes back.
 *
 * <p>Owner's list, 18 December: «فكرني كل شهر بالقسط» set one reminder and stopped. Then the first version of this class
 * turned «كل أسبوع» into every day and «كل يومين» into every day - a weekly reminder ringing seven times, each ring arming
 * the next (owner's review, 18 December). A rule is a unit and a count, not a label: `H:2` is every two hours, `W:1` is
 * every week.
 */
public final class Every {

    private Every() { }

    /** The unit letters: hours, days, weeks, months. */
    static final String UNITS = "HDWM";

    /** The rule in the sentence, as unit:count («H:1»، «D:2»، «W:1»، «M:1»)، or "" when it repeats nothing. */
    public static String parse(String said) {
        if (said == null) return "";
        String t = said.replace("أ", "ا").replace("إ", "ا").replace("ٱ", "ا").trim();
        if (has(t, "كل ساعتين") || has(t, "كل ساعتان")) return "H:2";
        if (has(t, "كل ساعة") || has(t, "كل ساعه") || has(t, "كل ساعات")) return "H:1";
        if (has(t, "كل يومين")) return "D:2";
        if (has(t, "كل يوم") || has(t, "يومي") || has(t, "يوميا")) return "D:1";
        if (has(t, "كل اسبوعين")) return "W:2";
        if (has(t, "كل اسبوع") || has(t, "اسبوعي") || has(t, "اسبوعيا")) return "W:1";
        if (has(t, "كل شهرين")) return "M:2";
        if (has(t, "كل شهر") || has(t, "شهري") || has(t, "شهريا")) return "M:1";
        return "";
    }

    static boolean has(String s, String w) { return s.contains(w); }

    /**
     * The next time this reminder should fire, counted from the moment it was **due**, not the moment it rang.
     *
     * <p>A phone asleep at nine rings at eleven; counting from eleven moves the whole series later every time (owner's
     * review, 18 December). Counted from the due moment, a delayed ring lands back on the schedule.
     *
     * <p>Calendar arithmetic, not milliseconds: a day is not always 24 hours (daylight saving) and a month is not 30
     * days. An hour is an hour.
     */
    public static long next(long dueAt, String rule) {
        if (rule == null || rule.length() < 3) return dueAt;
        char unit = rule.charAt(0);
        int count;
        try { count = Integer.parseInt(rule.substring(2)); } catch (Throwable t) { return dueAt; }
        if (count < 1) count = 1;
        if (unit == 'H') return dueAt + count * 60L * 60L * 1000L;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(dueAt);
        if (unit == 'D') c.add(java.util.Calendar.DAY_OF_MONTH, count);
        else if (unit == 'W') c.add(java.util.Calendar.WEEK_OF_YEAR, count);
        else if (unit == 'M') c.add(java.util.Calendar.MONTH, count);
        else return dueAt;
        return c.getTimeInMillis();
    }

    /** What he hears when it is set, so a repeat is never a surprise: «كل أسبوع» is said back to him. */
    public static String spoken(String rule) {
        if (rule == null || rule.length() < 3) return "";
        char unit = rule.charAt(0);
        int count;
        try { count = Integer.parseInt(rule.substring(2)); } catch (Throwable t) { return ""; }
        String one, two;
        if (unit == 'H') { one = "كل ساعة"; two = "كل ساعتين"; }
        else if (unit == 'D') { one = "كل يوم"; two = "كل يومين"; }
        else if (unit == 'W') { one = "كل أسبوع"; two = "كل أسبوعين"; }
        else if (unit == 'M') { one = "كل شهر"; two = "كل شهرين"; }
        else return "";
        return count == 1 ? one : (count == 2 ? two : "كل " + count + " " + one.substring(3));
    }
}
