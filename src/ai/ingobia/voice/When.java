package ai.ingobia.voice;

import java.util.Calendar;

/**
 * Arabic relative dates and times resolved to one concrete moment, or a refusal when the sentence could
 * mean two things. Pure and deterministic: the caller passes "now", so every phrase can be tested.
 * This is the riskiest resolver in the app, so it refuses more than it guesses.
 */
public final class When {

    private When() { }

    /** What the sentence meant, or a refusal with the reason. */
    public static final class Out {
        public final long at;        // epoch millis, 0 when it refused
        public final String why;     // the reason for a refusal, "" when it resolved
        public final String said;    // the sentence to read back: «بكرة ٥ العصر — ١٢/١٢ ٥:٠٠ م»
        Out(long at, String why, String said) { this.at = at; this.why = why; this.said = said; }
        public boolean ok() { return why.length() == 0; }
    }

    static final String[] DAYS = {"الاحد", "الاثنين", "الثلاثاء", "الاربع", "الخميس", "الجمعه", "السبت"};

    /**
     * The same seven days in the short form he actually says: «يوم الحد» is Sunday. It was not read at all, so «منبه الحد
     * ٩» had no day in it and the app set it for today - a Saturday (Muse's fifth set, S48, 19 December). Same order as
     * DAYS, so the index means the same day.
     */
    private static final String[] DAYS_SHORT = {"الحد", "الاتنين", "التلات", "الاربع", "الخميس", "الجمعه", "السبت"};


    /** The words that say when: a day, a part of the day, or "now". Asked by the repair, which needs to know
     *  whether a corrected word is a time before it throws the correction away. */
    private static final String[] WHEN_WORDS = {"بكره", "بكرة", "النهارده", "النهاردة", "حالا", "دلوقتي",
            "الصبح", "الظهر", "الضهر", "العصر", "المغرب", "العشا", "بالليل", "الليل", "الفجر", "بعد", "الاسبوع",
            "الشهر", "الجمعه", "الجمعة"};

    /** Whether one word says when. */
    public static boolean timeWord(String w) {
        if (w == null || w.length() == 0) return false;
        String n = NameSlot.norm(Normalize.of(w)).trim();
        for (int i = 0; i < WHEN_WORDS.length; i++) if (n.equals(NameSlot.norm(Normalize.of(WHEN_WORDS[i])))) return true;
        for (int i = 0; i < DAYS.length; i++) if (n.equals(NameSlot.norm(Normalize.of(DAYS[i])))) return true;
        return false;
    }

    /** Hours as he says them, 12-hour clock. */
    private static int hourWord(String w) {
        String[] words = {"اتناشر", "واحد", "اتنين", "تلاته", "اربعه", "خمسه", "سته", "سبعه", "تمانيه", "تسعه", "عشره", "حداشر", "اتناشر"};
        for (int i = 1; i < words.length; i++) if (NameSlot.norm(words[i]).equals(w)) return i == 12 ? 12 : i;
        // the hour as he says it with the day part: «التالتة العصر» is three, «السادسة الصبح» is six (Muse's five
        // families, 16 December: the sentence had a time and no hour came out of it)
        String[] ord = {"", "الاولانيه", "التانيه", "التالته", "الرابعه", "الخامسه", "السادسه", "السابعه",
                "التامنه", "التاسعه", "العاشره", "الحداشر", "الاتناشر"};
        for (int i = 1; i < ord.length; i++) if (NameSlot.norm(ord[i]).equals(w)) return i;
        // the numbers the calculator already knows: «سبعه» و«تمانين» are hours here too, so the two tables cannot
        // disagree about what a number is (Muse's forty lines, 17 December: «نبهني الساعه سبعه العصير» asked
        // although the hour was in it)
        long spoken = Calc.spokenValue(w);
        if (spoken >= 1 && spoken <= 12) return (int) spoken;
        return -1;
    }

    /** The minutes a fraction of an hour means: 0.5 is thirty, 0.75 is forty five. */
    private static int minutesOf(double frac) {
        return (int) Math.round(frac * 60.0);
    }

    /**
     * An event with an hour people mean by it. Mo's cycle 05, 15 December: the hour is stated by name in the read-back
     * as a suggestion - «قبل ما تنام — حوالي ١١ بالليل. لو عايز وقت تاني قوللي» - never assumed in silence. An event
     * with no such hour («لما أرجع البيت») is a question, not a guess.
     */
    /** What the app asks when he names an event instead of a time. */
    private static final String[] ASK_EVENT = {"بتنام عادةً الساعة كام؟", "بتنام عادةً الساعة كام؟",
        "بتنام عادةً الساعة كام؟", "بتنام عادةً الساعة كام؟", "الفجر عندك كام؟"};

    private static final String[][] EVENTS = {
            {"قبل ما انام", "23", "قبل ما تنام"},
            {"قبل ما أنام", "23", "قبل ما تنام"},
            {"قبل النوم", "23", "قبل ما تنام"},
            {"وانا بنام", "23", "قبل ما تنام"},
            {"الفجر", "5", "الفجر"},
    };

    private static int event(String s) {
        for (int i = 0; i < EVENTS.length; i++) if (s.contains(EVENTS[i][0])) return i;
        return -1;
    }

    /**
     * The hour a part of the day implies when no hour is said: eight in the morning, twelve at noon, three in the
     * afternoon, six at dusk, nine at night. Public so a question can name the hour of the part he said instead of
     * putting «٨ الصبح» in his mouth when he said «بالليل» (parent, 20 December).
     */
    public static int dayPartHour(String said) {
        int p = partOfDay(NameSlot.norm(said));
        return p < 0 ? -1 : (p == 0 ? 8 : p == 1 ? 12 : p == 2 ? 15 : p == 3 ? 18 : 21);
    }

    /** «الصبح» «العصر» «بالليل» — which half of the day, and the hour it implies when no hour is said. */
    private static int partOfDay(String w) {
        if (w.contains("الصبح") || w.contains("صباح")) return 0;
        if (w.contains("الظهر") || w.contains("الضهر")) return 1;
        if (w.contains("العصر")) return 2;
        if (w.contains("المغرب")) return 3;
        // «المسا» is the evening he means, and it was not a word here at all: «نبهني الساعة ٧ المسا» asked «الصبح ولا
        // بالليل؟» (found 24 December, grading the hour axis). It sits with the night, the way he uses it
        // «المسا» has its own hour: main's mapping, 24 December - المسا = ٧، بالليل = ٩. He said the evening is the
        // hour people gather, not the six a dictionary gives, so the two are not one part
        if (w.contains("المسا") || w.contains("مسا")) return 5;
        // «الفجر» asks, and the reason is the season, not the old code: the dawn moves between four and half past five
        // in Egypt across the year, so any fixed hour is right for two months and wrong for ten (main, 24 December).
        // It is not read here on purpose - a part of the day whose hour moves is a question, never a guess. Solving it
        // properly means prayer times by governorate, which is its own item and not a fix
        if (w.contains("بالليل") || w.contains("الليل") || w.contains("بالعشا") || w.contains("العشا")) return 4;
        // «بليل» is how he says it, and it was read as the morning: «نبهني الساعة ٨ بليل» was set at 8:00 ص while
        // «بالليل» in the same sentence was 8:00 م (measured 21 December, the set written by somebody else). Word
        // identity, not a substring: «بليل» inside another word is not the night.
        for (String t : w.split("\\s+")) if (t.equals("بليل")) return 4;
        return -1;
    }

    /** The hour a sentence names, or -1 when it names none: «٧ الصبح» is 7, «بعد ساعة» is no hour at all. */
    /** True when the sentence names a day of the week: «السبت»، «الأحد الجاي». */
    public static boolean namesDay(String said) {
        String s = " " + NameSlot.norm(said) + " ";
        for (int i = 0; i < DAYS.length; i++) if (s.contains(" " + DAYS[i] + " ")) return true;
        // «الحد» is «الأحد» with a letter the recogniser dropped, and it is how he says it: the short forms were in
        // the table for reading a date but not for asking about the hour, so «عايز أصحى الحد الجاي» asked
        // «المنبه الساعة كام؟» with the day sitting in the sentence (measured 19 December)
        for (int i = 0; i < DAYS_SHORT.length; i++) if (s.contains(" " + DAYS_SHORT[i] + " ")) return true;
        // A WEEKDAY WITH NO ARTICLE IS STILL THE DAY HE NAMED (2 January): «نبهني جمعة الصبح» read as no day at all, so
        // the alarm answered «أصحيك بكره الساعة ٨ الصبح» - a Friday alarm on a Sunday, five days early, and it said
        // «بكره» as if that were what he said. Only the names that are not also ordinary numbers or words are read this
        // way: «جمعه»، «سبت»، «خميس»، «ثلاثاء». «حد»، «اتنين» and «اربع» are one, two and four.
        String[] bare = {"جمعه", "سبت", "خميس", "ثلاثاء"};
        for (int i = 0; i < bare.length; i++) if (s.contains(" " + bare[i] + " ")) return true;
        // and a day misspelt by one letter is still the day he named: «السسبت» is «السبت». Without this the alarm asked
        // «الصبح يعني الساعة كام؟» for a sentence that named its day (found 20 December, decision 178)
        return nearDayIndex(said) >= 0;
    }

    /** The day misspelt by one letter, as an index into DAYS, or -1. The same rule the reader uses. */
    static int nearDayIndex(String said) {
        String[] w = NameSlot.norm(said).trim().split("\\s+");
        for (int i = 0; i < w.length; i++) {
            if (w[i].length() < 4) continue;
            for (int d = 0; d < DAYS.length; d++) {
                if (Clock.oneApart(w[i], DAYS[d])) return d;
            }
        }
        return -1;
    }

    /** The day of the week as he said it («السبت»), or empty when he named none: the question about the hour says it back. */
    public static String dayWord(String said) {
        String s = " " + NameSlot.norm(said) + " ";
        for (int i = 0; i < DAYS.length; i++) if (s.contains(" " + DAYS[i] + " ")) return DAYS[i];
        for (int i = 0; i < DAYS_SHORT.length; i++) if (s.contains(" " + DAYS_SHORT[i] + " ")) return DAYS_SHORT[i];
        // the day he named with a letter wrong is still the day to say back in the question: «الأححد الجاي» was
        // answered «أصحيك الساعة ٨ الصبح؟» without the day it had just read (found 20 December, decision 179)
        int near = nearDayIndex(said);
        return near >= 0 ? DAYS[near] : "";
    }

    /**
     * Whether the sentence names an hour alongside a length: «بعد شهر الساعة ٩» and «بعد شهر ٩ الصبح» do, «بعد ٣ شهور»
     * does not - and the three in «بعد ٣ شهور» is a count, not three o'clock. The words here are the app's own day
     * parts, the same ones {@link #timeWord} knows, so this asks a question the app already answers rather than
     * starting a list of its own.
     */
    static boolean hourNamedInLength(String s) {
        if (s == null) return false;
        // THE CLOCK WORD, not a part of the day: «نبهني الفجر» answered with «بعد ساعة» carries «الفجر» from the question
        // and is one hour from now, not dawn (the suite caught it, 24 December). «الساعة» is the word that says the
        // sentence is naming a clock time, and a length with no clock word keeps the time of day it started from.
        String t = " " + NameSlot.norm(s) + " ";
        return t.contains(" الساعه ") || t.contains(" الساعة ");
    }

    public static int clockHour(String said) {
        String s = " " + NameSlot.norm(said) + " ";
        String[] tok = s.trim().split("\\s+");
        // a day of the month is not an hour: «فكرني كل شهر يوم ٥» asked «الساعة ٥ الصبح ولا بالليل؟» for a sentence with
        // no clock time in it at all (found 20 December, sweeping the weekday × repeat forms)
        int dom = dayOfMonthIndex(tok);
        for (int i = 0; i < tok.length; i++) {
            if (i == dom) continue;
            String t = tok[i];
            if (isDayToken(t)) continue;
            String digits = latinDigits(t);
            if (t.contains(".") && digits.length() > 0) {
                double d = Double.parseDouble(t.replaceAll("[^0-9.]", ""));
                if (d >= 1 && d <= 24) return (int) d;                       // «٩٫٧٥» is nine and three quarters
                if (d > 0 && d < 1) continue;                                // a bare fraction, no hour in it
            }
            if (digits.length() > 0 && digits.indexOf(':') < 0) {
                try {
                    int v = Integer.parseInt(digits);
                    if (v >= 0 && v <= 24) return v;
                } catch (Exception ignored) { }
            }
            if (digits.indexOf(':') > 0) return 0;      // «٧:٣٠» is a clock time too
            int hw = hourWord(t);
            if (hw > 0) return hw;                       // «التالتة العصر» is three o'clock
        }
        return -1;
    }

    /**
     * The minutes after «إلا»: «عشر» is ten, «خمسة» five, «٢٠» twenty. Zero means it could not read a count, and the
     * caller must not guess an hour from that.
     */
    static int minutesAfterElla(String[] tok, int at) {
        if (at >= tok.length) return 0;
        String w = tok[at];
        // the fractions he says with «إلا»: «إلا ربع» is a quarter to, «إلا تلت» twenty to, «إلا نص» half past the hour
        // before. They were read by Clock.duration and must keep working here.
        String nw = NameSlot.norm(w);
        if (nw.equals(NameSlot.norm("ربع"))) return 15;
        if (nw.equals(NameSlot.norm("تلت"))) return 20;
        if (nw.equals(NameSlot.norm("نص"))) return 30;
        // the number layer writes «إلا تلت» as a fraction of an hour (0.3333): it is twenty to, and it was read as a
        // count of minutes, failed, and the app answered «مش عارف أظبط الوقت ده» for a time he said clearly
        // (found 20 December, sweeping every hour against every fraction)
        if (w.indexOf('.') >= 0) {
            try {
                double d = Double.parseDouble(w.replaceAll("[^0-9.]", ""));
                if (d > 0 && d < 1) return minutesOf(d);
            } catch (Exception ignored) { }
        }
        String d = latinDigits(w);
        if (d.length() > 0 && d.indexOf(':') < 0) {
            try { return Integer.parseInt(d); } catch (Exception ignored) { return 0; }
        }
        long v = Calc.spokenValue(w);
        if (v > 0 && v < 60) return (int) v;
        String[] words = {"", "واحد", "اتنين", "تلاته", "اربعه", "خمسه", "سته", "سبعه", "تمانيه", "تسعه", "عشره",
            "حداشر", "اتناشر", "تلتاشر", "اربعتاشر", "خمستاشر", "ستاشر", "سبعتاشر", "تمنتاشر", "تسعتاشر", "عشرين"};
        String n = NameSlot.norm(w);
        for (int i = 1; i < words.length; i++) if (NameSlot.norm(words[i]).equals(n)) return i;
        // «عشر» on its own is ten, and it is how he says the ten in «إلا عشر»
        if (n.equals(NameSlot.norm("عشر"))) return 10;
        return 0;
    }

    public static Out resolve(String said, long now) {
        String s = " " + NameSlot.norm(said) + " ";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        int dayShift = 0;
        boolean daySaid = false;
        if (s.contains(" بعد بكره ") || s.contains(" بعد بكرة ")) { dayShift = 2; daySaid = true; }
        else if (s.contains(" بكره ") || s.contains(" بكرة ") || s.contains(" غدا ")) { dayShift = 1; daySaid = true; }
        else if (s.contains(" النهارده ") || s.contains(" النهاردة ") || s.contains(" اليوم ")) { dayShift = 0; daySaid = true; }

        int weekday = -1;
        for (int i = 0; i < DAYS.length; i++) {
            if (s.contains(" " + DAYS[i] + " ")) { weekday = i + 1; break; }
        }
        // the short form, when the long one was not in the sentence: «الحد» is «الأحد»
        if (weekday < 0) {
            for (int i = 0; i < DAYS_SHORT.length; i++) {
                if (s.contains(" " + DAYS_SHORT[i] + " ")) { weekday = i + 1; break; }
            }
        }
        // «كل سبت» and «كل جمعة» have no «ال» on the day. The repeat reader already read them (Every.weekdayIn) and the
        // date reader did not, so «فكرني كل سبت الصبح» was set for tomorrow, a Monday, and rang weekly on the wrong day
        // (found 20 December, sweeping the weekday × repeat forms). One rule for both readers: a day without the article
        // right after «كل».
        if (weekday < 0) {
            String[] w = s.trim().split("\\s+");
            for (int i = 1; i < w.length && weekday < 0; i++) {
                // A WEEKDAY SAID WITHOUT THE ARTICLE IS STILL THE WEEKDAY HE SAID (2 January): «نبهني جمعة الصبح» was
                // read as no day at all, so both paths set tomorrow morning - a Friday alarm ringing on Sunday, five
                // days early, and the line said «بكره» as if that were what he said. Only the names that are not also
                // ordinary numbers or ordinary words are read this way: «جمعه»، «سبت»، «خميس»، «ثلاثاء». «حد»،
                // «اتنين» and «اربع» are one, two and four, so they keep needing «يوم» or the article.
                if (!w[i - 1].equals("كل") && !w[i - 1].equals("يوم")
                        && !(w[i].equals("جمعه") || w[i].equals("سبت") || w[i].equals("خميس") || w[i].equals("ثلاثاء"))) continue;
                for (int k = 0; k < DAYS.length; k++) {
                    if (DAYS[k].startsWith("ال") && w[i].equals(DAYS[k].substring(2))) { weekday = k + 1; break; }
                    // «كل اتنين» and «كل تلات» are the short forms, and the long one («الاثنين») does not contain them
                    if (DAYS_SHORT[k].startsWith("ال") && w[i].equals(DAYS_SHORT[k].substring(2))) { weekday = k + 1; break; }
                }
            }
        }
        // and a day misspelt by one letter is still the day: «الأد» and «الأححد» are «الأحد», and the app asked the
        // generic hour question instead of naming the day it had read (found 20 December, decision 178). Same repair
        // as the day part (decision 165), on the same rule: one letter, and only when no day was found exactly.
        if (weekday < 0) {
            int near = nearDayIndex(said);
            if (near >= 0) weekday = near + 1;
        }

        boolean next = s.contains(" الجاي ") || s.contains(" الجايه ") || s.contains(" القادم ");
        // «آخر الأسبوع» IS FRIDAY (main, 24 December: the weekend here is Friday and Saturday, so the end of the week is
        // Friday), from whatever day he says it - and on a Friday it is the Friday that comes. It was read as tomorrow,
        // which is a day the app picked without saying so.
        boolean weekEnd = s.contains(" اخر الاسبوع ") || s.contains(" نهايه الاسبوع ");
        if (weekEnd) next = true;

        // a date written as a month name is not read yet, and reading its number as an hour is worse than asking:
        // «٢٠ ديسمبر» came back as eight in the evening today, which is a wrong moment he would never catch
        String[] months = {"يناير", "فبراير", "مارس", "ابريل", "مايو", "يونيو", "يوليو", "اغسطس", "سبتمبر",
                "اكتوبر", "نوفمبر", "ديسمبر"};
        for (int i = 0; i < months.length; i++) {
            if (s.contains(" " + months[i] + " ")) {
                return new Out(0, "أنهي يوم بالظبط؟ قولي التاريخ وأنا أظبطه", "");
            }
        }
        // «بعد ٨ ساعات» is eight hours from now, not eight o'clock: when «بعد» is followed by a number and a unit the
        // number is a count of that unit, and reading it as an hour put the alarm at eight in the morning
        long lengthDate = -1;
        if (afterUnit(s)) {
            // THE CALENDAR UNITS ARE COUNTED ON THE CALENDAR (main, 24 December): «بعد ٣ شهور» from 31 January is
            // 30 April, not ninety days, a day the next month does not have is clamped to its last day, and the clock
            // hour is kept as an hour so a length across the twice-yearly time change still rings when he said
            long lengthAt = Length.at(now, said);
            if (lengthAt > now) {
                // AN HOUR HE NAMED IS THE HOUR IT RINGS (found 24 December): «فكرني بعد شهر الساعة ٩ الصبح» rang at ten,
                // because this branch answered with the length's own time-of-day before the hour was ever read. With an
                // hour in the sentence the length decides the DATE and the normal reader decides the clock.
                if (!hourNamedInLength(s)) return new Out(lengthAt, "", readBack(lengthAt, said));
                lengthDate = lengthAt;
            }
        }
        // «نص الليل» is midnight, not half past the evening: it was read as half of the night's own hour (21:30) and
        // the reminder rang two and a half hours early (measured 20 December, sweeping every reminder shape against
        // every day part). His night rule already says twelve with «بالليل» is after midnight, so the phrase becomes
        // exactly that and the rule that already passed is the one that reads it.
        // the number layer writes «نص» as 0.5 before this point, so the phrase arrives as «0.5 الليل» too
        s = s.replace("نص الليل", "١٢ بالليل").replace("نصف الليل", "١٢ بالليل")
             .replace("منتصف الليل", "١٢ بالليل").replace("نص اليل", "١٢ بالليل")
             .replace("0.5 الليل", "١٢ بالليل").replace("0.5 ليل", "١٢ بالليل");
        int hour = -1, minute = 0;
        // a digit hour, with optional minutes
        String[] tok = s.trim().split("\\s+");
        // a day of the month is a date, not an hour: «فكرني كل شهر يوم ٥» was read as five in the morning tomorrow
        // (found 20 December, sweeping the weekday × repeat forms), so that number is taken out of the hour reading
        int domIdx = dayOfMonthIndex(tok);
        // AND A REPEAT'S COUNT IS NOT AN HOUR (main, 24 December): «فكرني كل ٣ ايام» rang at three in the morning and
        // «كل ٦ شهور» at six, because the count in front of the unit was read as a clock hour. The count belongs to the
        // repeat; the hour he did not say is a question, not a guess.
        int repeatCountIdx = repeatCountIndex(tok);
        boolean skipNext = false;
        boolean elseFailed = false;
        for (int i = 0; i < tok.length; i++) {
            if (skipNext) { skipNext = false; continue; }
            if (i == domIdx) continue;
            if (i == repeatCountIdx) continue;
            String t = tok[i];
            // a day is not an hour: «كل اتنين الصبح» read «اتنين» as two in the morning, and the reminder rang at
            // 02:00 on the wrong day (found 20 December, sweeping the weekday × repeat forms)
            if (isDayToken(t)) continue;
            String digits = latinDigits(t);
            // «١٢ إلا عشر» is ten to twelve and «١٠ إلا خمسة» is five to ten: the hour said, minus the minutes after
            // «إلا». Only «ربع/تلت/نص» were read before, so a count of minutes after «إلا» was read as the hour itself
            // and the alarm landed on a time he never said (18 December, Muse's row D07).
            if (t.equals("الا") || t.equals("إلا")) {
                int m = minutesAfterElla(tok, i + 1);
                if (m > 0 && m < 60 && hour > 0) {
                    hour = hour - 1;
                    minute = 60 - m;
                    skipNext = true;
                } else {
                    // a count it cannot read is a time it must not guess: a wrong hour is worse than a question
                    elseFailed = true;
                }
                continue;
            }
            if (t.contains(".") && digits.length() > 0) {
                // the number layer writes «عشرة إلا ربع» as 9.75 and «ستة ونص» as 6 then 0.5: the whole part is the
                // hour and the fraction is the minutes, and a bare 0.5 belongs to the hour said before it
                String plain = t.replaceAll("[^0-9.]", "");
                double d = Double.parseDouble(plain);
                int h = (int) d;
                if (h > 0 && h <= 24) { hour = h; minute = minutesOf(d - h); }
                else if (d > 0 && d < 1) minute = minutesOf(d);
                continue;
            }
            if (digits.length() > 0) {
                if (t.contains(":")) {
                    String[] hm = digits.split(":");
                    hour = Integer.parseInt(hm[0]);
                    minute = hm.length > 1 ? Integer.parseInt(hm[1]) : 0;
                } else {
                    int v = Integer.parseInt(digits);
                    if (v >= 0 && v <= 24) hour = v;
                }
            } else {
                int hw = hourWord(t);
                if (hw > 0) hour = hw;
            }
            // «ستة ونص» is six thirty and «سبعة والربع» is seven fifteen, in his words
            if (t.equals("ونص") || t.equals("والنص") || t.equals("ونصف")) minute = 30;
            if (t.equals("والربع") || t.equals("وربع")) minute = 15;
            // «سبعة وتلت» is twenty past: the third of an hour was a word the minute layer did not know, and it was
            // dropped without a word - the reminder landed on seven exactly (found 20 December, same sweep)
            if (t.equals("وتلت") || t.equals("والتلت") || t.equals("وتلته")) minute = 20;
            if (t.equals("والربع") || t.equals("وربع") || t.equals("ونص") || t.equals("والنص")
                    || t.equals("وتلت") || t.equals("والتلت") || t.equals("وتلته")) continue;
            if (t.contains("دقيقه") || t.contains("دقايق") || t.contains("دقيقة")) {
                String d = latinDigits(t);
                if (d.length() > 0 && i > 0) {
                    // «٥ و٢٠ دقيقة» — minutes after the hour
                    minute = Integer.parseInt(d);
                }
            }
        }
        if (elseFailed) {
            // a time it cannot work out is a question, not a guess (BUILD DECISION, 18 December)
            return new Out(0, "مش عارف أظبط الوقت ده — قولي الساعة كام بالظبط", "");
        }
        int part = partOfDay(s);
        if (hour > 0 && hour <= 12 && part >= 0) {
            // noon is twelve, not midnight: «صحيني ١٢ الظهر» was set to 00:00 (the alarm family, 16 December)
            if (part == 0) hour = hour == 12 ? 0 : hour;                        // morning
            // noon: twelve is noon, and every hour before it is after noon - «الساعة ٢ الضهر» was set at 02:00, an
            // alarm at two in the morning for the two in the afternoon he said (found 24 December, the hour axis)
            else if (part == 1) hour = hour == 12 ? 12 : hour + 12;
            // the night is two halves (BUILD DECISION, 20 December): «٢ بالليل» is two after midnight, because
            // «٢ الضهر» is what two in the afternoon is called and nobody says «بالليل» meaning noon. Twelve to four
            // are the hours after midnight, seven to eleven are the same day's evening, and five and six are asked
            // about - they sit on the line between dawn and night, and a wrong half of the day is twelve hours wrong.
            else if (part == 4) {
                if (hour >= 5 && hour <= 6) {
                    String at = minute > 0 ? hour + ":" + (minute < 10 ? "0" + minute : String.valueOf(minute))
                            : String.valueOf(hour);
                    return new Out(0, "الساعة " + at + " الفجر ولا بالليل؟", "");
                }
                hour = hour >= 1 && hour <= 4 ? hour : (hour == 12 ? 0 : hour + 12);
            }
            else if (part == 5) {
                // the evening: seven to eleven are the evening's own hours, and one to six are asked about - «٢ المسا»
                // is not a time people say, and a wrong half of the day is twelve hours wrong
                if (hour >= 1 && hour <= 6) {
                    String at = minute > 0 ? hour + ":" + (minute < 10 ? "0" + minute : String.valueOf(minute))
                            : String.valueOf(hour);
                    return new Out(0, "الساعة " + at + " الصبح ولا بالليل؟", "");
                }
                hour = hour == 12 ? 0 : hour + 12;
            }
            else hour = hour == 12 ? 12 : hour + 12;                            // afternoon, evening
        } else if (hour == -1 && part >= 0) {
            hour = part == 0 ? 8 : part == 1 ? 12 : part == 2 ? 15 : part == 3 ? 18 : part == 5 ? 19 : 21;
        }
        int ev = -1;
        // «١٢ الفجر» is the start of the day, not its middle: the dawn has no part of its own here (its hour is asked,
        // never guessed), but twelve said with it is midnight
        if (part < 0 && hour == 12 && (s.contains("الفجر") || s.contains("فجر"))) hour = 0;
        if (hour < 0) {
            ev = event(s);
            // «الفجر» is the one event whose hour the app cannot know: it moves through the year and differs by where he
            // prays, and the code carried a fixed five in the morning (BUILD DECISION, 18 December: a time is never
            // guessed). It asks. «قبل ما أنام» keeps its suggestion, which is read back with «لو عايز وقت تاني قوللي» -
            // an hour he is told about, not one hidden from him.
            // the answer to that question can be a length («بعد ساعة»), and a length is a time: asking again would be a
            // loop - «نبهني الفجر» then «بعد ساعة» asked the same question back (owner's second review, 18 December)
            if (ev == 4 && Clock.duration(s) <= 0) return new Out(0, ASK_EVENT[ev], "");
            if (ev >= 0) hour = Integer.parseInt(EVENTS[ev][1]);
        }
        // a weekday he named is a time: «الأحد الجاي» gets the morning hour the app already uses for «الصبح», and the
        // moment is read back so a wrong hour is one word away (Ahmed, 16 December: a time in the sentence must not
        // turn into a question). A bare «بكرة» with no part of day still asks - the old rule and its tests stand
        // a day with no hour is not given one silently: the app says the hour it would use and he answers with one
        // press (Ahmed, 16 December: «يوم الحد» and «الأحد الجاي» are the same question, and guessing an hour is the
        // thing that must not happen)
        if (hour < 0 && weekday >= 0 && Clock.duration(said) <= 0) {
            // owner, 19 December: the day and the hour it would use, in one short breath - «أحطه الأحد الساعة ٨ الصبح؟».
            // Reading his whole sentence back with eight in the morning pushed into it is not a question, it is his
            // words read at him, and it is what was wrong on 19 December, not the hour itself
            String d = dayWord(said);
            if (d.length() > 0) return new Out(0, d + " الساعة ٨ الصبح؟", "");
            return new Out(0, "الساعة ٨ الصبح؟", "");
        }
        if (hour < 0) {
            // a relative time is a time: «بعد تلات ساعات» is three hours from now, and asking for the hour is a delay,
            // not a safety (Ahmed, 16 December: «الوقت موجود في الجملة، والسؤال هنا مش أمان، ده تعطيل»). The exact
            // clock time is read back, so a wrong moment is one word away from being fixed
            // a length only where the sentence opens one: «فكرني كل يوم بالدوا» carries a unit and is still a repeat,
            // not a day from now, and reading it as a length would drop the one word that makes it daily
            long lengthAt = afterUnit(s) ? Length.at(now, said) : -1;
            if (lengthAt <= now) {
                long dur = Clock.duration(said);
                if (dur > 0) lengthAt = now + dur;
            }
            if (lengthAt > now) return new Out(lengthAt, "", readBack(lengthAt, said));
            // his words, and the one thing the sentence did not say
            // the repeat he said is kept in the question: «فكرني كل يوم بالدوا» must hear «كل يوم» back, or the app has
            // quietly dropped the one thing that makes it a daily reminder (Muse's fifth set, S45, 19 December)
            String repeat = Every.spoken(Every.parse(said), said);
            int day = dayOfMonthNumber(tok, domIdx);
            if (day > 0) {
                // the day he named stays in the question, and only the hour is missing
                String head = repeat.length() > 0 ? repeat + " " : "";
                // AND IT IS NOT SAID TWICE (2 January): «نبهني كل شهر يوم ٥» was answered «كل شهر يوم ٥ يوم ٥ الساعة
                // كام؟» - the repeat reader had already written the day into the repeat, and the question added it
                // again. When the repeat carries the number, only the hour is missing.
                String num = Every.arabic(String.valueOf(day));
                if (head.contains(num)) return new Out(0, head + "الساعة كام؟", "");
                return new Out(0, head + "يوم " + num + " الساعة كام؟", "");
            }
            // THE ALARM OFFERS THE HOUR IT ALREADY USES INSTEAD OF ASKING HIM TO COMPOSE ONE (31 December): the same
            // one default the named-day question uses, in both families, and nothing is set until he answers.
            String offer = "الساعة " + ReasonHour.spoken(ReasonHour.hour(said)) + "؟";
            return new Out(0, repeat.length() > 0 ? repeat + " " + offer : offer, "");
        }
        if (weekEnd) weekday = Calendar.FRIDAY;
        if (weekday >= 0) {
            int today = c.get(Calendar.DAY_OF_WEEK);
            int diff = (weekday - today + 7) % 7;
            if (diff == 0 && next) diff = 7;
            dayShift = diff;
        }
        // «الشهر الجاي» IS NEXT MONTH, NOT TOMORROW (found 24 December, sweeping the relative dates): the sentence said
        // next month and the app set a reminder for tomorrow - the worst kind of wrong, because it looks answered. Same
        // for «الأسبوع الجاي»: seven days from the day he said it. A day the month does not have is clamped to its last
        // day, the same rule a calendar length follows.
        if (s.contains(" الشهر الجاي ") || s.contains(" الشهر الجايه ") || s.contains(" الشهر القادم ")
                || s.contains(" الشهر اللي جاي ")) {
            c.add(Calendar.MONTH, 1);
        } else if (s.contains(" الاسبوع الجاي ") || s.contains(" الاسبوع الجايه ")
                || s.contains(" الاسبوع القادم ") || s.contains(" الاسبوع اللي جاي ")) {
            c.add(Calendar.DAY_OF_MONTH, 7);
        } else {
            c.add(Calendar.DAY_OF_MONTH, dayShift);
        }
        // «أول الشهر» and «آخر الشهر» are days, and the app was reading them as nothing: «فكرني أول الشهر الساعة ١٠»
        // set a reminder for today (owner's list, 18 December)
        int want = monthDay(s);
        if (want == 0) want = dayOfMonthNumber(tok, domIdx);
        // A DATE THE MONTH DOES NOT HAVE IS A QUESTION, NOT A GUESS (found 24 December): «فكرني يوم ٣١» in February was
        // set for 28 February and «يوم ٢٩» in a common-year February rolled to 1 March - two different wrong answers for
        // one thing, and neither is a day he named. The app already asks for «٣٠ فبراير»; now every month's own limit
        // asks the same way, and a length's clamp stays where it belongs (a length has no day to be wrong about).
        int namedDay = dayOfMonthNumber(tok, domIdx);
        if (namedDay > want) want = namedDay;
        if (want > 0 && want != LAST && want > c.getActualMaximum(Calendar.DAY_OF_MONTH)) {
            return new Out(0, "الشهر ده مالوش يوم " + Every.arabic(String.valueOf(want)) + " — قولي تاريخ تاني", "");
        }
        if (want > 0) {
            int y = c.get(Calendar.YEAR), m = c.get(Calendar.MONTH);
            c.set(Calendar.DAY_OF_MONTH, 1);
            if (want == LAST) c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
            else c.set(Calendar.DAY_OF_MONTH, want);
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            // the day has to be ahead: «أول الشهر» said on the 18th is next month's first
            if (c.getTimeInMillis() <= now) {
                c.set(Calendar.DAY_OF_MONTH, 1);
                c.add(Calendar.MONTH, 1);
                if (want == LAST) c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
                // A DAY THE MONTH DOES NOT HAVE IS ITS LAST DAY, NOT THE NEXT MONTH'S THIRD (found 25 December
                // sweeping the repeat axis): «فكرني كل شهر يوم ٣١ الساعة ٩ الصبح» said on 31 January was set for
                // 3 March - February has no 31st and the calendar rolled the overflow forward, a date he never said.
                // The calendar rule main wrote on 22 December is the answer: the day is clamped to the month's last
                // day. (The month he is IN still asks, the 24 December rule: a date he named that this month does not
                // have is a question, and that check runs above.)
                else c.set(Calendar.DAY_OF_MONTH, Math.min(want, c.getActualMaximum(Calendar.DAY_OF_MONTH)));
                c.set(Calendar.HOUR_OF_DAY, hour);
                c.set(Calendar.MINUTE, minute);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
            }
        }
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (!daySaid && weekday < 0 && c.getTimeInMillis() < now - 60000L) {
            // a bare hour that already passed today means tomorrow, and it says so in the read-back. The minute he is
            // in is still today: «فكرني ١١ بالليل» said at eleven at night was pushed to the next day, and a day that
            // slides without a word is the one thing a reminder must never do (owner, 20 December)
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        // a weekday that is today with an hour that already went is next week's same day: «نبهني يوم السبت الصبح»,
        // said on Saturday afternoon, set an alarm seven hours in the past (measured 20 December, sweeping every
        // weekday with every reminder verb at a fixed clock)
        if (weekday >= 0 && !next && c.getTimeInMillis() <= now) c.add(Calendar.DAY_OF_MONTH, 7);
        long at = c.getTimeInMillis();
        // A MOMENT THAT HAS ALREADY GONE IS A QUESTION, NOT A REMINDER (found 24 December): «فكرني النهاردة الساعة ٩
        // الصبح» said at ten was set for nine - an hour in the past, which rings at once or never, and he never learns
        // why. A bare hour may slide to tomorrow, but a day he named does not slide without a word: the app asks, and
        // the question carries both days so one word fixes it.
        if (daySaid && at <= now) {
            Calendar t = Calendar.getInstance(), b = Calendar.getInstance();
            t.setTimeInMillis(at);
            b.setTimeInMillis(at);
            b.add(Calendar.DAY_OF_MONTH, 1);
            return new Out(0, "الساعة " + Calc.toArabicDigits(String.valueOf(t.get(Calendar.HOUR_OF_DAY) % 12 == 0 ? 12 : t.get(Calendar.HOUR_OF_DAY) % 12))
                    + " عدّت النهاردة — أفكرك بكرة " + readBack(b.getTimeInMillis(), "") + "؟", "");
        }
        // the length decided the date, the sentence decided the clock: put the two together instead of letting either
        // answer for the other
        if (lengthDate > 0) {
            Calendar lc = Calendar.getInstance(), dc = Calendar.getInstance();
            lc.setTimeInMillis(lengthDate);
            dc.setTimeInMillis(at);
            dc.set(lc.get(Calendar.YEAR), lc.get(Calendar.MONTH), lc.get(Calendar.DAY_OF_MONTH));
            at = dc.getTimeInMillis();
        }
        String say = readBack(at, said);
        if (ev >= 0) say = say + " — " + EVENTS[ev][2] + ". لو عايز وقت تاني قوللي";
        return new Out(at, "", say);
    }

    /**
     * The last day of the month, as {@link #monthDay} returns it.
     *
     * <p>It was 31, and 31 is also a day he can say: «فكرني يوم ٣١» in February was read as «last day of the month» and
     * set for 28 February, a date he never said (found 24 December). A sentinel that is also a real value is the same
     * trap as a number where the truth is a date, so it is 99 - a day no month has.
     */
    static final int LAST = 99;

    /**
     * The token that is a day of the month: «كل شهر يوم ٥» and «يوم ٥ في الشهر», or -1 when the sentence names none.
     *
     * <p>Never the number right after «الساعة» - in «الساعة ١٠ يوم ٥ في الشهر» the first number is the hour and the
     * second is the day.
     *
     * <p>«يوم ٥» on its own is the fifth of the month, with or without the word «شهر» in the sentence: «فكرني يوم ٥
     * أدفع الإيجار» asked «الساعة ٥ الصبح ولا بالليل؟» - a clock hour the sentence never said - and «ذكرني يوم ١٥»
     * asked «الساعة ١٥ الصبح ولا بالليل؟», an hour no clock has (found 23 December, on his own sentences). What the
     * word before «يوم» decides: «كل يوم ٥ الصبح» is every day at five and «بعد يوم ٥» is a length of five days, so
     * neither is a date and both are left to the hour and the duration readers.
     */
    /** The index of a repeat's count: the number right after «كل» («كل ٣ ايام» is three days, never three o'clock). */
    static int repeatCountIndex(String[] tok) {
        for (int i = 1; i < tok.length; i++) {
            if (!tok[i - 1].equals("كل")) continue;
            if (latinDigits(tok[i]).length() > 0) return i;
        }
        return -1;
    }

    static int dayOfMonthIndex(String[] tok) {
        boolean monthSaid = false;
        for (int i = 0; i < tok.length; i++) if (tok[i].equals("شهر") || tok[i].equals("الشهر")) { monthSaid = true; break; }
        for (int i = 0; i < tok.length; i++) {
            String d = latinDigits(tok[i]);
            if (d.length() == 0 || d.contains(":")) continue;
            int v;
            try { v = Integer.parseInt(d); } catch (Exception e) { continue; }
            if (v < 1 || v > 31) continue;
            boolean before = i > 0 && tok[i - 1].equals("يوم");
            boolean after = i + 2 < tok.length && (tok[i + 1].equals("في") || tok[i + 1].equals("من"))
                    && (tok[i + 2].equals("الشهر") || tok[i + 2].equals("شهر"));
            boolean hourSaid = i > 0 && (tok[i - 1].equals("الساعه") || tok[i - 1].equals("الساعة"));
            if (hourSaid) continue;
            if (before && !monthSaid) {
                boolean everyDay = i >= 2 && (tok[i - 2].equals("كل") || tok[i - 2].equals("بعد"));
                if (!everyDay) return i;
                continue;
            }
            if (before || after) return i;
        }
        return -1;
    }

    /** Whether the word is one of the seven days, long or short, with or without the article. */
    static boolean isDayToken(String w) {
        for (int k = 0; k < DAYS.length; k++) {
            if (w.equals(DAYS[k]) || w.equals(DAYS_SHORT[k])) return true;
            if (DAYS[k].startsWith("ال") && w.equals(DAYS[k].substring(2))) return true;
            if (DAYS_SHORT[k].startsWith("ال") && w.equals(DAYS_SHORT[k].substring(2))) return true;
        }
        return false;
    }

    /** The day of the month at that token, or 0. */
    static int dayOfMonthNumber(String[] tok, int idx) {
        if (idx < 0 || idx >= tok.length) return 0;
        try { return Integer.parseInt(latinDigits(tok[idx])); } catch (Exception e) { return 0; }
    }

    /** The day of the month he named: «أول الشهر» is 1, «آخر الشهر» is the last, anything else is 0. */
    static int monthDay(String s) {
        if (s == null) return 0;
        String t = s.replace("أ", "ا").replace("إ", "ا").replace("ٱ", "ا");
        if (t.contains("اول الشهر") || t.contains("اول يوم في الشهر") || t.contains("غرة الشهر")) return 1;
        if (t.contains("اخر الشهر") || t.contains("اخر يوم في الشهر")) return LAST;
        return 0;
    }

    /** Whether the sentence says «بعد» and then a number and a unit of time: a length, not a clock hour. */
    static boolean afterUnit(String s) {
        String[] t = s.trim().split("\\s+");
        for (int i = 0; i < t.length - 1; i++) {
            // «بعد» and «مؤقت» both open a length, not a clock hour: the bot's parser, 16 December
            if (!"بعد".equals(t[i]) && !"مؤقت".equals(t[i]) && !"موقت".equals(t[i])
                    && !"مؤقتا".equals(t[i]) && !"موقتا".equals(t[i])) continue;
            for (int j = i + 1; j < t.length && j <= i + 2; j++) if (isUnit(t[j])) return true;
        }
        return false;
    }

    /**
     * Whether a word is a length's unit, read from the same root the length reader uses.
     *
     * <p>It was a list of fragments here (ساع، دقي، يوم، اسبوع، ثاني) and it had no «شهر» and no «سنة», so «بعد ٣ شهور»
     * and «بعد سنة إلا ربع» never reached the length reader at all: the number was read as a clock hour and three months
     * came back as 3:00 (326 minutes from the moment), and a year less a quarter was refused with a question (found
     * 24 December, sweeping every unit shape against its own duration). One reader for the unit, in the class that owns
     * the unit, is the fix; a second list here was the defect (main, 24 December: «قاعدة بتشتغل على أي كلمة = إصلاح»).
     */
    static boolean isUnit(String w) {
        return Length.rootOf(w) >= 0;
    }

    static String latinDigits(String t) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch >= 0x0660 && ch <= 0x0669) sb.append((char) ('0' + (ch - 0x0660)));
            else if (ch >= '0' && ch <= '9') sb.append(ch);
            else if (ch == ':' && sb.length() > 0) sb.append(':');
        }
        return sb.toString();
    }

    /** «بكرة ٥ العصر» → «١٢/١٢ الساعة ٥:٠٠ م»: he reads the resolved moment, not the words he said. */
    public static String readBack(long at, String said) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(at);
        int d = c.get(Calendar.DAY_OF_MONTH), m = c.get(Calendar.MONTH) + 1;
        int h = c.get(Calendar.HOUR_OF_DAY), min = c.get(Calendar.MINUTE);
        String ampm = h < 12 ? "ص" : "م";
        int h12 = h % 12; if (h12 == 0) h12 = 12;
        String body = Calc.toArabicDigits(d + "/" + m) + " الساعة "
                + Calc.toArabicDigits(h12 + ":" + (min < 10 ? "0" + min : "" + min)) + " " + ampm;
        // AND THE DAY IT CHOSE IS SAID OUT LOUD (main, 24 December): «آخر الأسبوع» is a rule, not a day, so the line says
        // which day it landed on - «آخر الأسبوع — الجمعة ٣٠/١ الساعة ٩:٠٠ ص». A day chosen silently is a day he cannot
        // correct with one word.
        String saidN = " " + NameSlot.norm(said == null ? "" : said) + " ";
        if (saidN.contains(" اخر الاسبوع ") || saidN.contains(" نهايه الاسبوع ")) {
            body = "آخر الأسبوع — الجمعة " + body;
        }
        return body;
    }
}
