package ai.ingobia.voice;

/**
 * «كل يوم»، «كل شهر»، «كل ساعة»: a reminder that comes back.
 *
 * <p>Owner's list, 18 December: «فكرني كل شهر بالقسط» set one reminder and stopped. An app built around instalments that
 * forgets the second month is worse than one that never promised. The rule is kept with the reminder and the next one is
 * armed when this one fires - so the phone can be asleep, restarted, or offline and the reminder still comes.
 */
public final class Every {

    private Every() { }

    public static final String DAY = "DAY";
    public static final String MONTH = "MONTH";
    public static final String HOUR = "HOUR";

    /** The rule in the sentence, or "" when it repeats nothing. */
    public static String parse(String said) {
        if (said == null) return "";
        String t = said.replace("أ", "ا").replace("إ", "ا").replace("ٱ", "ا").trim();
        if (t.contains("كل ساعة") || t.contains("كل ساعه") || t.contains("كل ساعتين")) return HOUR;
        if (t.contains("كل شهر") || t.contains("شهري") || t.contains("كل شهرين")) return MONTH;
        if (t.contains("كل يوم") || t.contains("يومي") || t.contains("كل يومين")) return DAY;
        if (t.contains("كل اسبوع") || t.contains("اسبوعي")) return DAY;
        return "";
    }

    /**
     * The next time this reminder should fire, counted from the moment it just fired.
     *
     * <p>Calendar arithmetic, not milliseconds: a day is not always 24 hours (daylight saving) and a month is not 30
     * days. An hour is an hour.
     */
    public static long next(long firedAt, String rule) {
        if (HOUR.equals(rule)) return firedAt + 60L * 60L * 1000L;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(firedAt);
        if (MONTH.equals(rule)) c.add(java.util.Calendar.MONTH, 1);
        else if (DAY.equals(rule)) c.add(java.util.Calendar.DAY_OF_MONTH, 1);
        else return firedAt;
        return c.getTimeInMillis();
    }

    /** What he hears when it is set, so a repeat is never a surprise: «كل يوم» is said back to him. */
    public static String spoken(String rule) {
        if (HOUR.equals(rule)) return "كل ساعة";
        if (MONTH.equals(rule)) return "كل شهر";
        if (DAY.equals(rule)) return "كل يوم";
        return "";
    }
}
