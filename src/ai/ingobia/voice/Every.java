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
    static final String UNITS = "HDWMN";

    /** The rule in the sentence, as unit:count («H:1»، «D:2»، «W:1»، «M:1»)، or "" when it repeats nothing. */
    public static String parse(String said) {
        if (said == null) return "";
        String t = said.replace("أ", "ا").replace("إ", "ا").replace("ٱ", "ا").trim();
        // «كل نص ساعة» and «كل ربع ساعة» are a repeat too: the model had hours, days, weeks and months, and a
        // half-hour repeat became one reminder (the gap left open on 20 December, closed here)
        if (has(t, "كل نص ساعه") || has(t, "كل نص ساعة")) return "N:30";
        if (has(t, "كل ربع ساعه") || has(t, "كل ربع ساعة")) return "N:15";
        // A LENGTH IS NOT A REPEAT. «فكرني بعد ٣ ساعات» set a reminder that rang every three hours, because the count
        // was read without the word that makes it repeat (found 24 December). The word «كل» (or a word that already
        // carries the repeat: يومي، أسبوعي، شهري) is what turns a count into a rule.
        boolean repeatWord = hasWord(t, "كل") || has(t, "يومي") || has(t, "يوميا") || has(t, "اسبوعي")
                || has(t, "اسبوعيا") || has(t, "شهري") || has(t, "شهريا");
        if (!repeatWord) return "";
        int mins = minutesIn(t);
        if (mins > 0) return "N:" + mins;
        // «كل» + A COUNT + A UNIT IS A RULE, WHATEVER THE UNIT (main, 24 December: a rule that works on any word is the
        // fix, a list of phrases is a chase). The unit is read from the same root the length reader owns, so «كل ٣ ايام»،
        // «كل ٦ شهور»، «كل سنة» and «كل اسبوعين» are rules - and none of them falls through to the clock and rings at
        // three in the morning, which is what «كل ٣ ايام» and «كل ٦ شهور» did (measured 24 December).
        if (has(t, "كل ساعتين") || has(t, "كل ساعتان")) return "H:2";
        if (has(t, "كل ساعة") || has(t, "كل ساعه") || has(t, "كل ساعات")) return "H:1";
        // a day named after «كل» is every week on that day: «كل جمعة» and «كل يوم الاتنين» were read as one reminder
        // (or as every day) and the repeat was lost without a word (found 20 December, sweeping the repeat forms)
        // the word «كل» has to be there: a day named without it is a single reminder, and «ذكرني السبت الصبح» became
        // a weekly one for a moment (the suite caught it, 20 December)
        if (hasWord(t, "كل") && weekdayIn(t) >= 0) return "W:1";
        // and only after the day is read: «كل يوم الاتنين» is every Monday, not every day - the count reader would have
        // taken «يوم» for the unit and made it a daily rule (the suite caught it, 24 December)
        String counted = countedRule(t);
        if (counted.length() > 0) return counted;

        // «كل ٣ ساعات» is every three hours, and it was a single reminder
        int hours = hoursIn(t);
        if (hours > 0) return "H:" + hours;
        if (has(t, "كل يومين")) return "D:2";
        if (has(t, "كل يوم") || has(t, "يومي") || has(t, "يوميا")) return "D:1";
        if (has(t, "كل اسبوعين")) return "W:2";
        if (has(t, "كل اسبوع") || has(t, "اسبوعي") || has(t, "اسبوعيا")) return "W:1";
        if (has(t, "كل شهرين")) return "M:2";
        if (has(t, "كل شهر") || has(t, "شهري") || has(t, "شهريا")) return "M:1";
        return "";
    }

    /**
     * The rule in «كل» + a count + a unit, whatever the unit is, or "".
     *
     * <p>The unit comes from {@link Length}'s root reader, so a shape nobody wrote into a list here is still read: the
     * sentence carries the count in front of the unit («كل ٣ ايام») or the unit carries its own two («كل اسبوعين»).
     */
    static String countedRule(String t) {
        String[] w = NameSlot.norm(t).split("\\s+");
        for (int i = 0; i < w.length; i++) {
            if (!w[i].equals("كل") || i + 1 >= w.length) continue;
            int root = Length.rootOf(w[i + 1]);
            if (root >= 0) return rule(root, Length.countBefore(w, i + 1));
            if (i + 2 < w.length) {
                int later = Length.rootOf(w[i + 2]);
                if (later >= 0) return rule(later, Length.countBefore(w, i + 2));
            }
        }
        return "";
    }

    /** A root and a count as the rule the rest of the app reads. */
    static String rule(int root, double n) {
        int count = (int) Math.round(n);
        if (count < 1) count = 1;
        if (root == 0) return "N:" + (count * 60);
        if (root == 1) return "H:" + count;
        if (root == 2) return "D:" + count;
        if (root == 3) return "W:" + count;
        if (root == 4) return "M:" + count;
        return "Y:" + count;
    }

    /** A count in his own digits, for the sentence he hears. */
    static String arabic(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('\u0660' + (c - '0')) : c);
        }
        return b.toString();
    }

    static boolean has(String s, String w) { return s.contains(w); }

    /** The word on its own, never a part of one. */
    static boolean hasWord(String s, String w) {
        String[] t = s.trim().split("\\s+");
        for (int i = 0; i < t.length; i++) if (t[i].equals(w)) return true;
        return false;
    }

    /** The seven days as he says them, long and short. */
    static final String[] WEEK = {"الحد", "الاحد", "الاتنين", "الاثنين", "التلات", "الثلاثاء",
            "الاربع", "الاربعاء", "الخميس", "الجمعه", "الجمعة", "السبت"};

    /**
     * The day of the week named in the sentence, or -1. Whole words only, never a part of one.
     *
     * <p>«كل جمعة» has no «ال» on the day, and «كل حد» is «everyone», not every Sunday: a day without the article is
     * only a day when «كل» or «يوم» is the word before it.
     */
    static int weekdayIn(String t) {
        String[] w = NameSlot.norm(t).split("\\s+");
        for (int i = 0; i < w.length; i++) {
            for (int k = 0; k < WEEK.length; k++) {
                String day = NameSlot.norm(WEEK[k]);
                if (w[i].equals(day)) return k;
                if (i > 0 && (w[i - 1].equals("كل") || w[i - 1].equals("يوم"))
                        && day.startsWith("ال") && w[i].equals(day.substring(2))) return k;
            }
        }
        return -1;
    }

    /** «كل ١٠ دقايق»: a count with the minutes word after it, or 0. */
    static int minutesIn(String t) {
        String[] w = t.split("\\s+");
        for (int i = 0; i + 1 < w.length; i++) {
            String unit = w[i + 1];
            if (!unit.equals("دقايق") && !unit.equals("دقيقه") && !unit.equals("دقيقة")) continue;
            String d = digits(w[i]);
            if (d.length() == 0) continue;
            try {
                int v = Integer.parseInt(d);
                if (v >= 1 && v <= 59) return v;
            } catch (Exception ignored) { }
        }
        return 0;
    }

    /** «كل ٣ ساعات»: a count with the hours word after it, or 0. */
    static int hoursIn(String t) {
        String[] w = t.split("\\s+");
        for (int i = 0; i + 1 < w.length; i++) {
            if (!w[i + 1].equals("ساعات") && !w[i + 1].equals("ساعه") && !w[i + 1].equals("ساعة")) continue;
            String d = digits(w[i]);
            if (d.length() == 0) continue;
            try {
                int v = Integer.parseInt(d);
                if (v >= 1 && v <= 24) return v;
            } catch (Exception ignored) { }
        }
        return 0;
    }

    /** Arabic-Indic or Latin digits in the word, or "" when it is not a number. */
    static String digits(String w) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
            else if (c >= '0' && c <= '9') b.append(c);
            else if (b.length() > 0) return "";
        }
        return b.toString();
    }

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
        java.util.Calendar c0 = java.util.Calendar.getInstance();
        c0.setTimeInMillis(dueAt);
        return next(dueAt, rule, c0.get(java.util.Calendar.DAY_OF_MONTH));
    }

    /**
     * The same, with the day he named kept: the anchor.
     *
     * <p>FOUND 25 December, sweeping the repeat axis: a monthly reminder on the 31st drifted for ever after the first
     * short month - 31 January, 28 February, then 28 March, 28 April - because each fire was counted from the last one,
     * and the day the short month clamped to became the new day. A monthly instalment on the 31st then arrives three
     * days early every month, and nothing says so. The anchor is the day he said, and every fire is counted from it:
     * 31 January, 28 February, 31 March, 30 April, 31 May - back to his day as soon as the month allows.
     *
     * <p>The day is clamped to the month's last day when the month is short, which is the calendar rule of 22 December.
     */
    public static long next(long dueAt, String rule, int anchorDay) {
        if (rule == null || rule.length() < 3) return dueAt;
        char unit = rule.charAt(0);
        int count;
        try { count = Integer.parseInt(rule.substring(2)); } catch (Throwable t) { return dueAt; }
        if (count < 1) count = 1;
        if (unit == 'N') return dueAt + count * 60L * 1000L;
        if (unit == 'H') return dueAt + count * 60L * 60L * 1000L;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(dueAt);
        if (unit == 'D') c.add(java.util.Calendar.DAY_OF_MONTH, count);
        else if (unit == 'W') c.add(java.util.Calendar.WEEK_OF_YEAR, count);
        else if (unit == 'M' || unit == 'Y') {
            int day = anchorDay > 0 ? anchorDay : c.get(java.util.Calendar.DAY_OF_MONTH);
            c.set(java.util.Calendar.DAY_OF_MONTH, 1);
            c.add(unit == 'M' ? java.util.Calendar.MONTH : java.util.Calendar.YEAR, count);
            c.set(java.util.Calendar.DAY_OF_MONTH, Math.min(day, c.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)));
        }
        else return dueAt;
        return c.getTimeInMillis();
    }

    /** The day as it is said back, in the same order WEEK lists its spellings. */
    static final String[] DAY_SAID = {"الأحد", "الأحد", "الاتنين", "الاتنين", "التلات", "التلات",
            "الأربع", "الأربع", "الخميس", "الجمعة", "الجمعة", "السبت"};

    /**
     * The repeat as he hears it, with the day he named.
     *
     * <p>«فكرني كل خميس» was set for Thursday and said back as «كل أسبوع» - the day was read and then dropped from the
     * one line that tells him what he set (found 24 December). A day belongs to a weekly rule: «كل يوم الاتنين» is
     * every Monday and says so; «كل يوم» says «كل يوم».
     */
    public static String spoken(String rule, String said) {
        String base = spoken(rule);
        // a monthly reminder says the day he named, and the date it will actually ring, so a short month cannot move it
        // without a word: «كل شهر يوم ٣١ — الجاي ٢٨ فبراير» (main, 25 December)
        if (base.length() > 0 && said != null && rule != null && rule.startsWith("M:")) {
            int day = When.dayOfMonthNumber(NameSlot.norm(said).trim().split("\\s+"), When.dayOfMonthIndex(NameSlot.norm(said).trim().split("\\s+")));
            if (day > 0 && day != When.LAST) return base + " يوم " + arabic(String.valueOf(day));
            if (day == When.LAST) return base + " آخر الشهر";
        }
        if (base.length() == 0 || said == null || rule == null || !rule.startsWith("W:")) return base;
        int day = weekdayIn(said);
        if (day < 0 || day >= DAY_SAID.length) return base;
        return base + " يوم " + DAY_SAID[day];
    }

    /** What he hears when it is set, so a repeat is never a surprise: «كل أسبوع» is said back to him. */
    public static String spoken(String rule) {
        if (rule == null || rule.length() < 3) return "";
        char unit = rule.charAt(0);
        int count;
        try { count = Integer.parseInt(rule.substring(2)); } catch (Throwable t) { return ""; }
        String one, two;
        if (unit == 'N') {
            if (count == 30) return "كل نص ساعة";
            if (count == 15) return "كل ربع ساعة";
            return "كل " + arabic(String.valueOf(count)) + " دقيقة";
        }
        if (unit == 'H') { one = "كل ساعة"; two = "كل ساعتين"; }
        else if (unit == 'D') { one = "كل يوم"; two = "كل يومين"; }
        else if (unit == 'W') { one = "كل أسبوع"; two = "كل أسبوعين"; }
        else if (unit == 'M') { one = "كل شهر"; two = "كل شهرين"; }
        else if (unit == 'Y') { one = "كل سنة"; two = "كل سنتين"; }
        else return "";
        // the plural he would say, per unit: «كل ٣ أيام» is Arabic and «كل 3 يوم» is a number with a word after it
        if (count == 1) return one;
        if (count == 2) return two;
        String many;
        if (unit == 'H') many = "ساعات";
        else if (unit == 'D') many = "أيام";
        else if (unit == 'W') many = "أسابيع";
        else if (unit == 'M') many = "شهور";
        else many = "سنين";
        return "كل " + arabic(String.valueOf(count)) + " " + many;
    }
}
