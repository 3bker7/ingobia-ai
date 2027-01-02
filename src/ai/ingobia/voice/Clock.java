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
    /**
     * THE CLOCK HE IS STANDING IN (main, 2 January): four rules, the same on both paths, because the alarm and the
     * reminder answered one sentence two ways.
     * <ul>
     *   <li>a stated clock time that already went by today by more than the current minute is tomorrow, and the line
     *       says «بكرة» in words, so a wrong day is one word away from being corrected;</li>
     *   <li>a stated clock time equal to the current minute is genuinely ambiguous - it asks «دلوقتي ولا بكرة؟» and
     *       sets nothing;</li>
     *   <li>«دلوقتي» and «حالا» mean now, and ring now;</li>
     *   <li>no path resolves to a time already in the past: an alarm that fires the moment it is set is worse than a
     *       question.</li>
     * </ul>
     */
    public static Alarm alarm(String said, long now) {
        String n = NameSlot.norm(said);
        if (saysNow(n) && !n.contains("بعد")) {
            return new Alarm(now, "تمام، المنبه على دلوقتي — هرنّ حالاً");
        }
        // A LENGTH OF ZERO IS A LENGTH HE SAID (2 January): «نبهني بعد صفر دقايق» set an alarm a minute away, and
        // «بعد صفر ساعات» an hour away - the zero was refused as a count and the bare unit read as one. Zero means
        // now, and now is not something to take on his behalf, so the question carries the reading it is about to
        // take. The timer family has said this since 1 January («مؤقت صفر ثانية» asks); the length inside «بعد» had
        // not, and the two paths answer one sentence the same way.
        if (zeroLength(said)) return new Alarm(0, ZERO_QUESTION);
        Alarm rule = clockRule(said, n, now, null);
        if (rule != null) return rule;
        return alarmRaw(said, now);
    }

    /**
     * The four rules as one place both paths ask (main, 2 January). Returns null when the sentence names its own day -
     * «بكرة» and «السبت» are the day he said, and the clock he is standing in does not get to overrule it.
     */
    static Alarm clockRule(String said, String n, long now, String[] whatOut) {
        if (When.namesDay(n) || dayOffsetWords(said).length() > 0 || n.contains("بكره") || n.contains("بكرة")) return null;
        // these rules are about a clock time he stated, and only that: a length («حط تنبيه ٣ ساعات») is not an hour,
        // and a prayer with no number in it («نبهني العصر») has an hour the code does not know and must ask for
        // a sentence with two hours in it is two requests and keeps its own question (WhenEventTest holds it)
        if (duration(said) > 0 || When.clockHour(n) < 0 || countHours(n) >= 2) return null;
        // AN HOUR WITH NO HALF OF THE DAY IS THE NEXT TIME IT COMES ROUND (main, 2 January): «نبهني ٥ ونص» first,
        // and then, by the same decision an hour later that night, a bare «نبهني ٧» too. The line says the day and
        // the half out loud, so a wrong reading is visible before it fires: «المنبه على النهاردة ٥:٣٠ م»، «بكرة ٧:٠٠ ص».
        // Asking about these was friction on the commonest phrasing, and two behaviours for one shape of statement
        // cannot be explained to the person saying it. What still asks is a sentence with no clock hour in it at all
        // («نبهني العصر»): nothing there can be computed, and the question is the only honest answer.
        boolean withHalf = n.contains("ونص") || n.contains("والنص") || n.contains("0.5");
        if (hourWithoutPart(said)) {
            int mm = 0;
            if (withHalf) {
                // the half is what the sentence names: the minute comes off the moment When read, not off a guess
                When.Out hw = When.resolve(said, now);
                if (!hw.ok() || hw.at <= 0) return null;
                java.util.Calendar mins = java.util.Calendar.getInstance();
                mins.setTimeInMillis(hw.at);
                mm = mins.get(java.util.Calendar.MINUTE);
            }
            int h12 = When.clockHour(n);
            long best = 0;
            int[] hours = {h12 % 12, (h12 % 12) + 12};
            for (int i = 0; i < hours.length; i++) {
                java.util.Calendar cand = java.util.Calendar.getInstance();
                cand.setTimeInMillis(now);
                cand.set(java.util.Calendar.HOUR_OF_DAY, hours[i]);
                cand.set(java.util.Calendar.MINUTE, mm);
                cand.set(java.util.Calendar.SECOND, 0);
                cand.set(java.util.Calendar.MILLISECOND, 0);
                long at = cand.getTimeInMillis();
                if (at <= now) at += 24L * 60 * 60 * 1000;
                if (best == 0 || at < best) best = at;
            }
            if (sameMinute(best, now)) {
                if (whatOut != null) { whatOut[0] = "ASK"; }
                return new Alarm(0, "دلوقتي ولا بكرة؟");
            }
            boolean today = sameDay(best, now);
            if (whatOut != null) {
                whatOut[0] = "AT"; whatOut[1] = Long.toString(best); whatOut[2] = today ? "النهاردة" : "بكرة";
            }
            return new Alarm(best, "المنبه على " + (today ? "النهاردة " : "بكرة ") + timeWords(best));
        }
        When.Out w = When.resolve(said, now);
        if (!w.ok() || w.at <= 0) return null;
        if (sameMinute(w.at, now)) {
            if (whatOut != null) { whatOut[0] = "ASK"; }
            return new Alarm(0, "دلوقتي ولا بكرة؟");
        }
        if (w.at < now) {
            long tomorrow = w.at + 24L * 60 * 60 * 1000;
            if (whatOut != null) { whatOut[0] = "AT"; whatOut[1] = Long.toString(tomorrow); whatOut[2] = "بكرة"; }
            return new Alarm(tomorrow, "المنبه اتظبط على بكرة الساعة " + timeWords(tomorrow));
        }
        // the moment it resolved to is not today, so the hour he said has gone by - and the line says the day in words,
        // because a wrong day is one word away from being corrected (main, 2 January). The day is read off the moment
        // itself, not off the hour number: «٤ العصر» resolves to four in the afternoon, and comparing the hour he said
        // against the hour he is standing in read that as a morning four (found here, 2 January).
        java.util.Calendar cn = java.util.Calendar.getInstance();
        cn.setTimeInMillis(now);
        java.util.Calendar cw = java.util.Calendar.getInstance();
        cw.setTimeInMillis(w.at);
        boolean anotherDay = cn.get(java.util.Calendar.DAY_OF_YEAR) != cw.get(java.util.Calendar.DAY_OF_YEAR)
                || cn.get(java.util.Calendar.YEAR) != cw.get(java.util.Calendar.YEAR);
        if (anotherDay) {
            // «بكرة» IS ONLY TOMORROW (2 January): «نبهني ٥ الشهر الجاي» resolved to the second of February and the line
            // said «المنبه اتظبط على بكرة الساعة ٥:٠٠ ص» - a month away, called tomorrow. A line that names the wrong
            // day is worse than no line: he reads it, believes it, and finds out on the wrong morning. Tomorrow keeps
            // the word; anything further says the date it actually set.
            boolean tomorrow = sameDay(w.at, now + 24L * 60 * 60 * 1000);
            if (whatOut != null) { whatOut[0] = "AT"; whatOut[1] = Long.toString(w.at); whatOut[2] = tomorrow ? "بكرة" : ""; }
            if (tomorrow) return new Alarm(w.at, "المنبه اتظبط على بكرة الساعة " + timeWords(w.at));
            return new Alarm(w.at, "المنبه اتظبط على " + When.readBack(w.at, said));
        }
        return null;
    }

    static boolean saysNow(String n) {
        return n.contains("دلوقتي") || n.contains("دلوقت") || n.contains("حالا") || n.contains("حالاً");
    }

    /** Whether two moments fall on the same day. */
    static boolean sameDay(long a, long b) {
        java.util.Calendar ca = java.util.Calendar.getInstance();
        ca.setTimeInMillis(a);
        java.util.Calendar cb = java.util.Calendar.getInstance();
        cb.setTimeInMillis(b);
        return ca.get(java.util.Calendar.YEAR) == cb.get(java.util.Calendar.YEAR)
                && ca.get(java.util.Calendar.DAY_OF_YEAR) == cb.get(java.util.Calendar.DAY_OF_YEAR);
    }

    /** Whether the resolved moment falls in the same minute he is standing in. */
    static boolean sameMinute(long at, long now) {
        return Math.abs(at - now) < 60000L;
    }

    /** The time of day in the words he reads back: «٣:٠٠ م». */
    static String timeWords(long at) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(at);
        int h = c.get(java.util.Calendar.HOUR_OF_DAY);
        int m = c.get(java.util.Calendar.MINUTE);
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return Calc.toArabicDigits(String.valueOf(h12)) + ":" + Calc.toArabicDigits(String.format("%02d", m))
                + (h < 12 ? " ص" : " م");
    }

    /** The question a length of zero is asked, in both paths: the reading it is about to take, said out loud. */
    public static final String ZERO_QUESTION = "صفر معناها دلوقتي — أظبطها كده؟";

    /** True when the sentence states a length of zero: «بعد صفر دقايق»، «بعد ٠ ساعات». */
    public static boolean zeroLength(String said) {
        if (said == null || !said.contains("بعد")) return false;
        return Length.of(repairLength(said)) == 0;
    }

    static Alarm alarmRaw(String said, long now) {
        String n = NameSlot.norm(said);
        // «كل ساعة» IS A REPEAT AND ITS FIRST RING IS AN HOUR FROM NOW (2 January: main's 31 December rule reaching the
        // second path). The reminder has said this since that decision - «هفكرك كل ساعة، أول مرة بعد ساعة من دلوقتي» -
        // and the alarm still asked «كل ساعة الساعة ٨ الصبح؟» for the same words, because the rule was written in the
        // reminder only. Only H:1 is taken here: «كل ساعتين» is H:2 and keeps its own two hours, which both paths
        // already set.
        String hourlyAlarm = Every.parse(n);
        if (hourlyAlarm.equals("H:1") && When.clockHour(n) < 0) {
            return new Alarm(now + 3600000L,
                    "المنبه " + Every.spoken(hourlyAlarm, said) + "، أول مرة بعد ساعة من دلوقتي");
        }
        // «بدري» is not a time: it is his word for an hour he has in mind and has not said (Muse's alarm family,
        // 16 December: «نبهني بكرة الصبح بدري» was set at eight on a guess)
        if (n.contains("بدري") || n.contains("بدرى")) {
            return new Alarm(0, "بدري يعني الساعة كام؟");
        }
        // «متأخر» is the other end of the same thing, and its arm was dead until 1 January: it tested «متأخر» with the
        // hamza against a sentence NameSlot.norm had already stripped of it, so it never matched once - the alarm
        // offered eight instead of asking, and the reminder took «متاخر» as the thing to remember. Found by measuring
        // mutation M02, which scored SURVIVED because removing an arm that never fires changes nothing. The question
        // names his word, which is the rule the day part already follows.
        if (n.contains("متاخر")) {
            return new Alarm(0, "متأخر يعني الساعة كام؟");
        }
        // «حط منبه الصبح» names no hour at all: eight is a guess, and the app asks instead of guessing. The parts
        // that mean one hour to people (الفجر، قبل النوم) keep their hour (the alarm family, 16 December)
        // a day he named settles the hour: «السبت الصبح» is eight in the morning on Saturday, and When already reads it
        // back - asking «الصبح يعني الساعة كام؟» for a sentence that names its day was asking about a time it had
        // (measured on the held-out set, 18 December: 39 alarm rows asked while the time was known)
        // «بكرة الصبح» is left asking: treating every day word as a day settled the hour for seven held-out rows that
        // the owner's own answers ask about (measured 20 December, 994 right against 1001 with the change reverted),
        // so the ruling stays on the weekday he named, which is what he asked for
        boolean daySaid = When.namesDay(n);
        // «نص الليل» names its hour - midnight - so it is not the question «الليل يعني الساعة كام؟»: the reminder
        // already read it as 00:00 while the alarm asked, for the same words (found 21 December)
        boolean midnight = n.contains("نص الليل") || n.contains("نص اليل");
        // A PRAYER IS NOT A PART OF THE DAY (main, 31 December): «اضبط منبه صلاة العصر» was set at three and «حط منبه
        // صلاة المغرب» at six, while the comment below claimed a prayer's hour is never guessed. It was true for the
        // dawn and false for the rest. The alarm asks the same question the reminder asks, on the same words.
        if (When.clockHour(n) < 0 && Clock.duration(said) <= 0 && !midnight) {
            String prayerQ = prayerQuestion(said);
            if (prayerQ.length() > 0) return new Alarm(0, prayerQ);
        }
        if (When.clockHour(n) < 0 && hasDayPart(n) && !daySaid && !midnight && !n.contains("الفجر")
                && !n.contains("قبل النوم") && !n.contains("قبل ما انام") && !n.contains(" بعد ")) {
            // the question asks about the part of the day HE said: «نبهني بالليل» was answered «الصبح يعني الساعة
            // كام؟», a question about a word he never used (measured 20 December, sweeping every reminder shape
            // against every day part: 12 of 39 rows)
            // main, 24 December: «الصبح يعني الساعة كام؟» is a question he does not have to be asked - the app already
            // has an hour it uses for that part of the day, and the weekday question already offers it («أصحيك الاتنين
            // الساعة ٨ الصبح؟»). A question with one known answer is noise; a question with two is safety. So the
            // part of the day is offered back with the app's own hour, and one «أيوه» sets it.
            String part = dayPartWord(n);
            int partHour = When.dayPartHour(n);
            if (partHour > 0 && part.length() > 0) {
                String day = When.dayWord(n);
                // the day he said, when it is not a weekday: «نبهني بكرة الصبح» keeps its «بكرة», because a question
                // that drops the day is asking about a different morning
                if (day.length() == 0) {
                    if (n.contains("بكرة")) day = "بكرة";
                    else if (n.contains("بكره")) day = "بكره";
                    else if (n.contains("النهاردة") || n.contains("النهارده")) day = "النهاردة";
                }
                // «الصبح» WITH NO DAY IS TODAY OR TOMORROW, AND THE APP DOES NOT PICK ONE QUIETLY (main, 1 January):
                // before ten in the morning the morning has not passed, so the answer is a question about the day -
                // «الصبح يعني النهاردة ولا بكرة؟»; after that the app means tomorrow, and the offer says «بكره» in its
                // own words rather than leaving him to work out which morning it picked.
                // ONLY THE MORNING (main, 1 January: «الصبح»): «العشا» and «بالعشا» are nine at night from the reason
                // table, a known hour that does not depend on when he says it, and asking about their day was wrong -
                // DayPartTest caught it the same hour.
                boolean morning = part.equals("الصبح") || part.equals("صباح");
                if (morning && day.length() == 0 && hourOfDay(now) < 10) {
                    return new Alarm(0, part + " يعني النهاردة ولا بكرة؟");
                }
                String when = day.length() > 0 ? day + " " : "";
                // the hour as he says it: «الساعة ٩ بالليل», not «الساعة ٢١ بالليل»
                int shown = partHour > 12 ? partHour - 12 : partHour;
                // the day has to be named for the offer to be one answer: «نبهني الصبح» alone can be today or
                // tomorrow, and that is the am/pm shape - two answers, so it asks (AppWordTest holds it)
                // the day is named in the offer even when he did not say one: the app resolves the coming occurrence
                // and says which day it is («النهاردة» or «بكره»), so the offer is one answer and not a guess
                String clock = "الساعة " + Calc.toArabicDigits(String.valueOf(shown)) + " " + part;
                String line = "أصحيك " + when + clock;
                // THE OFFER HAS TO BE ANSWERABLE: a proposal with no time behind it left «أيوه» with nothing to set.
                // The hour is resolved here, so Assist carries it into its own «أظبطه؟» and one yes sets the alarm
                When.Out offered = When.resolve(Numbers.digits((day.length() > 0 ? day + " " : "")
                        + "الساعة " + partHour + " " + part), now);
                if (offered.ok()) {
                    if (day.length() == 0) {
                        // which day the app means, said out loud
                        long today = When.resolve(Numbers.digits("النهاردة الساعة " + partHour + " " + part), now).at;
                        String which = today > 0 && today == offered.at ? "النهاردة " : "بكره ";
                        line = "أصحيك " + which + clock;
                    }
                    return new Alarm(offered.at, line);
                }
                return new Alarm(0, line + "؟");
            }
            return new Alarm(0, part + " يعني الساعة كام؟");
        }
        // an hour with no part of the day is two different hours: «٤ ونص» is four in the morning or four in the
        // afternoon, and the app asks instead of picking one (the same family). The rule lives in hourWithoutPart,
        // because the reminder and the appointment have to ask the same question about the same words (BUILD
        // DECISION, 25 December).
        // «حط تنبيه ٣ ساعات» stays a question: skipping the am/pm question for a length made the app set an alarm at
        // three in the morning for a sentence that said how long (measured 21 December). A question is the safe
        // answer here, and a length said without «بعد» is the next thing to teach, not this one.
        if (hourWithoutPart(said)) return new Alarm(0, hourQuestion(said));
        // two alarms in one breath is two requests: «حط منبه ٨ الصبح وواحد تاني ٩» set only the second one and said
        // nothing about the first (Muse's alarm family, 16 December)
        if ((n.contains("تاني") || n.contains("تانى") || n.contains("واحد كمان")) && countHours(n) >= 2) {
            return new Alarm(0, "منبهين في جملة واحدة — قوللي كل منبه لوحده");
        }
        // a day to come with no hour asks the hour as an offer with the default in it, the same shape the weekday
        // already uses (main, 23 December)
        String offA = dayOffsetWords(said);
        if (offA.length() > 0) {
            When.Out wa = When.resolve(Numbers.digits(said + " " + hourPhrase(8)), now);
            if (wa.ok() && wa.at > 0) {
                return new Alarm(wa.at, "المنبه اتظبط على " + When.readBack(wa.at, said) + " — غيّره لو مش مناسب");
            }
        }
        When.Out w = When.resolve(said, now);
        // A DEFAULT HOUR IS USED, NOT ASKED (main, 31 December), the alarm's side of the same rule: a day with no hour
        // gets eight in the morning and a reason with no hour gets the table's hour, set and said in one line. The
        // questions that stay are the ones with no hour in the code at all: an hour with no half of the day, «بدري»,
        // and a prayer.
        // «اطفي المنبه» IS NOT A REQUEST TO SET ONE (found 31 December, the gate's own run: with the default hour
        // used instead of asked, turning an alarm off became SETTING one - the worst direction to get wrong). A
        // sentence with a switching-off verb on the alarm stays out of the default, and its own refusal is the answer.
        boolean offAlarm = n.contains("اطفي") || n.contains("أطفي") || n.contains("طفي") || n.contains("اقفل")
                || n.contains("أقفل") || n.contains("قفل");
        // only when the sentence names no hour at all: an hour with two readings («٥ المسا» for the reminder, «الساعة ٧»
        // for either family) keeps its own question, and appending a default hour to it would answer a different one
        // AND ONLY FOR A SENTENCE THAT ASKS FOR AN ALARM OR A REMINDER (found 31 December, DetailTest: «وطي الصوت»
        // reached this path and was set as an alarm at eight in the morning - a default hour belongs to a request for a
        // time, not to every sentence that has none)
        boolean alarmWord = timeRequest(n);
        // and a sentence that names nothing to remind him about («نبهني» alone) keeps the open question: there is no
        // reason to hang an hour on (main, 31 December: the default is for a reason, not for a bare verb)
        // THE DEFAULT BELONGS TO A REASON THE TABLE KNOWS, OR TO A DAY HE NAMED (main, 31 December): «حط منبه للدوا»
        // is eight in the morning, but «فكرني أبعت للمدير الرسالة» has no reason and no day, so it asks - the rule is
        // «if the code has a default, use it», not «every reminder is set».
        boolean hasDefault = When.namesDay(n) || n.contains("بكرة") || n.contains("بكره")
                || n.contains("النهاردة") || n.contains("النهارده") || dayOffsetWords(said).length() > 0
                || ReasonHour.known(said);
        if (w.at <= 0 && !offAlarm && alarmWord && hasDefault && When.clockHour(n) < 0 && !namesOtherThing(n)) {
            int def = When.namesDay(n) ? 8 : ReasonHour.hour(said);
            Alarm a = withDefaultHourAlarm(said, def, now);
            if (a != null) return a;
        }
        if (!w.ok()) {
            // the day is heard and the hour is what is missing: the question asks for the hour in that day, not for the
            // whole sentence read back with an hour guessed onto it (owner, 19 December: «أنا عايز تصحيني الأحد الجاي»
            // was answered «يعني أنا عايز تصحيني الأحد الجاي عشان مش هعرف أفتكر الساعة ٨ الصبح؟»)
            if (When.clockHour(n) < 0 && When.namesDay(n)) {
                return new Alarm(0, "أصحيك " + w.why);
            }
            return new Alarm(0, w.why);
        }
        return new Alarm(w.at, "المنبه اتظبط على " + When.readBack(w.at, said));
    }

    /**
     * «الساعة سبعة» names the clock and asks for nothing: there is no verb in it.
     *
     * <p>BUILD DECISION, 19 December (blind set six, T20): the app answered it with the alarm's question «الساعة ٧ الصبح ولا
     * بالليل؟», which means it read the sentence as a request to set an alarm - and nothing in the sentence asks for one.
     * The answer is «مش فاهم تقصد إيه» and then the offer, so he can say yes if that is what he meant.
     */
    public static boolean namesOnlyHour(String said) {
        String n = NameSlot.norm(said).trim();
        // the sentence opens with the clock: «الساعة سبعة». A time inside a message - «ابعت لمحمود إني هعدي الساعة ٨» - is
        // part of what he is saying, not a sentence about the clock (found 19 December, on the corpus row that broke)
        String first = n.split("\\s+")[0];
        if (!first.equals("الساعه") && !first.equals("الساعة")) return false;
        if (n.split("\\s+").length > 3) return false;
        if (When.clockHour(n) < 0) return false;
        String[] verbs = {"نبهني", "نبهنى", "نبه", "صحيني", "صحينى", "صحيلي", "صحى", "فكرني", "فكرنى", "ذكرني",
            "ذكرنى", "حط", "ظبط", "اضبط", "أظبط", "منبه", "المنبه", "مؤقت", "المؤقت", "تذكير", "التذكير"};
        for (int i = 0; i < verbs.length; i++) {
            if (n.indexOf(NameSlot.norm(Normalize.of(verbs[i]))) >= 0) return false;
        }
        String[] asks = {"كام", "فاضل", "باقي", "امتى", "إمتى", "امتي"};
        for (int i = 0; i < asks.length; i++) {
            if (n.indexOf(NameSlot.norm(Normalize.of(asks[i]))) >= 0) return false;
        }
        return true;
    }

    /** The line the app says when an hour is named and nothing is asked: the question, then the offer. */
    public static String offer(String said) {
        int h = When.clockHour(NameSlot.norm(said));
        return "مش فاهم تقصد إيه — عايز أظبط منبه الساعة " + h + "؟";
    }

    /**
     * The hour as he said it, half or quarter included: «نبهني ٥ ونص» asked «الساعة ٥ الصبح ولا بالليل؟» and dropped the «ونص»
     * (owner's seventh set, U04, 19 December). The question has to carry back what he said, or it is asking about a time he
     * never named.
     */
    /**
     * An hour with no half of the day, which is two different hours: «الساعة ١٠» is ten in the morning or ten at night.
     *
     * <p>Found 25 December, sweeping the three families against each other: «حطلي موعد الساعة ١٠» was written into the
     * calendar as ten in the morning while «حط منبه الساعة ١٠» asked «الصبح ولا بالليل؟» - the same words, two answers -
     * and the question switched itself off when the sentence named the day: «حط منبه بكرة الساعة ١٠» set ten in the
     * morning with no question at all, twelve hours wrong if he meant the night. BUILD DECISION, 25 December: the
     * appointment, the alarm and the reminder are one rule (the 19 December row in PLAN.md says so for the three), so
     * the question is decided once, here, and the three families ask it in their own voice.
     *
     * <p>What is NOT this question: a part of the day he said («١٠ الصبح»، and «١١ العظهر» with a letter wrong is still
     * the afternoon), a length («بعد ٣ ساعات» is a count, not three o'clock), a repeat («فكرني كل يوم الساعة ٩» is nine
     * every day - his answer, 19 December), the dawn (its hour moves through the year, so it asks its own question) and
     * a bedtime («قبل ما أنام»).
     */
    public static boolean hourWithoutPart(String said) {
        String n = NameSlot.norm(said);
        if (When.clockHour(n) < 0) return false;
        if (hasDayPart(n) || nearDayPart(n)) return false;
        if (n.contains(" بعد ")) return false;
        if (Every.parse(n).length() > 0) return false;
        if (n.contains(" الفجر") || n.contains(" فجر")) return false;
        if (namesNight(n)) return false;
        return true;
    }

    /** The question an hour with no half of the day is asked, in the hour he said: «الساعة ٥ ونص الصبح ولا بالليل؟». */
    public static String hourQuestion(String said) {
        return "الساعة " + hourWords(NameSlot.norm(said)) + " الصبح ولا بالليل؟";
    }

    static String hourWords(String n) {
        int h = When.clockHour(n);
        // THE DIGITS HE READS EVERYWHERE ELSE (2 January): this was String.valueOf, the one place in the clock that
        // never went through the converter, so «نبهني النهاردة ٥ ونص» answered «الساعة 5 ونص الصبح ولا بالليل؟» while
        // every confirmation in the same app says «٥:٣٠ م». Found sweeping day words against hours; it is the same
        // sentence in both families, so the fix is here, once.
        String base = h < 0 ? "" : Calc.toArabicDigits(String.valueOf(h));
        if (n.contains(" ونص") || n.contains(" ونصه") || n.contains(" والنص")) return base + " ونص";
        if (n.contains(" الا ربع") || n.contains(" إلا ربع") || n.contains(" وربع")) {
            return n.contains(" وربع") ? base + " وربع" : base + " إلا ربع";
        }
        if (n.contains(" وتلت") || n.contains(" وتلته")) return base + " وتلت";
        return base;
    }

    /** The question a bedtime reminder asks: the hour is his, and only he knows it. */
    public static final String NIGHT_QUESTION = "قبل ما تنام يعني الساعة كام؟";

    /** True when the sentence names bedtime instead of an hour: «قبل ما أنام». */
    public static boolean namesNight(String said) {
        String n = NameSlot.norm(said);
        return n.contains("قبل ما انام") || n.contains("قبل ما أنام") || n.contains("قبل النوم")
                || n.contains("قبل ما نام") || n.contains("قبل مانام");
    }

    /** «مؤقت ١٠ دقايق» — minutes, or hours, read straight off the sentence. */
    /**
     * A DEFAULT HOUR IS USED, NOT ASKED (main, 31 December): when the app already has an hour for the sentence - the
     * table's hour for a reason, eight in the morning for a day with no hour - it sets it and says which hour it used
     * in the same sentence, so a wrong hour is one word away. Asking costs him a whole turn for a word the app already
     * knows, and an alarm is changed with one word; the question is kept only where the app has no hour at all (an
     * hour with no half of the day, «بدري», a prayer).
     */
    static Timer withDefaultHour(String said, int h, long now) {
        // a default hour belongs to a request for a time, and to nothing else (found 31 December: «وطي الصوت» came out
        // of the detail as an alarm at eight in the morning)
        if (!timeRequest(NameSlot.norm(said))) return null;
        String amended = Numbers.digits(said + " " + hourPhrase(h));
        When.Out w = When.resolve(amended, now);
        if (!w.ok() || w.at <= 0) return null;
        String what = content(said);
        String say = "هفكرك " + When.readBack(w.at, said);
        if (what.length() > 0) say = say + " بـ«" + what + "»";
        return new Timer(w.at - now, w.at, what, say + " — قولي لو عايز وقت تاني");
    }

    /** The same rule for the alarm: the hour the app already has is set, and the line says which hour it used. */
    /** The hour of the day at a moment, in the phone's own zone: the app's «الصبح» depends on when it is said. */
    static int hourOfDay(long at) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(at);
        return c.get(java.util.Calendar.HOUR_OF_DAY);
    }

    static Alarm withDefaultHourAlarm(String said, int h, long now) {
        if (!timeRequest(NameSlot.norm(said))) return null;
        When.Out w = When.resolve(Numbers.digits(said + " " + hourPhrase(h)), now);
        if (!w.ok() || w.at <= 0) return null;
        return new Alarm(w.at, "المنبه اتظبط على " + When.readBack(w.at, said) + " — غيّره لو مش مناسب");
    }

    /** A sentence about the volume, a torch or a screenshot is not a request for a time, whatever verb it carries. */
    static boolean namesOtherThing(String n) {
        return n.contains("الصوت") || n.contains("صوت") || n.contains("الرنة") || n.contains("رنة")
                || n.contains("الفلاش") || n.contains("فلاش") || n.contains("الكشاف") || n.contains("كشاف")
                || n.contains("لقطة") || n.contains("شاشة") || n.contains("واي") || n.contains("بلوتوث")
                || n.contains("بيانات") || n.contains("طيران");
    }

    /** The words that say «make me a time» and name nothing: a sentence made of these has no reason to hang an hour on. */
    static final String[] EMPTY_WORDS = {"نبهني", "فكرني", "ذكرني", "صحيني", "انبهني", "حط", "اضبط", "ضبط", "شغل",
            "اعمل", "عايز", "عاوز", "محتاج", "ممكن", "لي", "ل", "منبه", "تنبيه", "تذكير", "كل", "يوم", "بكرة",
            "بكره", "النهاردة", "النهارده", "الساعة", "واحد", "حاجة", "في", "على"};

    /** Whether anything is left when the verbs and the time words are taken out: «نبهني» alone names nothing. */
    static boolean hasReason(String said) {
        String[] w = NameSlot.norm(said).trim().split("\\s+");
        for (int i = 0; i < w.length; i++) {
            String x = w[i];
            if (x.length() < 3) continue;
            boolean empty = false;
            for (int j = 0; j < EMPTY_WORDS.length; j++) {
                if (x.equals(NameSlot.norm(EMPTY_WORDS[j]))) { empty = true; break; }
            }
            if (!empty) return true;
        }
        return false;
    }

    /** Whether the sentence asks for a time at all: a default hour belongs to that, not to «وطي الصوت». */
    static boolean timeRequest(String n) {
        return n.contains("منبه") || n.contains("تنبيه") || n.contains("نبهني") || n.contains("فكرني")
                || n.contains("ذكرني") || n.contains("صحيني") || n.contains("انبهني") || n.contains("ميعاد")
                || n.contains("موعد") || n.contains("منبِّه") || n.contains("تذكير");
    }

    /** The hour as words the resolver reads back: «الساعة ٨ الصبح»، «الساعة ٢ الضهر»… no hour with two readings. */
    static String hourPhrase(int h) {
        // the app's own parts of the day, checked against its own resolver one hour at a time (31 December): «٢ بالليل»
        // was read as two in the morning, so the afternoon and the evening need the words this country uses -
        // «٢ الضهر»، «٥ المغرب»، «٩ بالليل»
        if (h <= 0 || h >= 24) return "الساعة ١٢ بالليل";
        if (h == 12) return "الساعة ١٢ الضهر";
        if (h < 12) return "الساعة " + h + " الصبح";
        if (h <= 16) return "الساعة " + (h - 12) + " الضهر";
        if (h <= 18) return "الساعة " + (h - 12) + " المغرب";
        return "الساعة " + (h - 12) + " بالليل";
    }

    public static Timer timer(String said, long now) {
        long ms = duration(said);
        if (ms <= 0) return new Timer(0, 0, "", "قوللي المدة — مثلاً «مؤقت ١٠ دقايق»");
        long at = now + ms;
        // A TIMER HE NAMED KEEPS ITS NAME (2 January): «حط مؤقت ١٠ دقايق اسمه شاي» and «مؤقت ٥ دقايق للشاي» were saved
        // with nothing in them, so the timer would ring saying only that it is done - the same empty record the
        // reminder had, on the other verb. A timer with no name is still a timer, so an unnamed one is unchanged.
        String what = content(said);
        String say = "المؤقت على " + human(ms) + " — هيرن " + When.readBack(at, said);
        if (what.length() > 0) say = say + " بـ«" + what + "»";
        return new Timer(ms, at, what, say);
    }

    /** «فكرني بعد ساعة بـ«كلم الدكتور»» — the duration and what he wants to be reminded of. */
    public static Timer reminder(String said, long now) {
        // ONE PLACE THAT MAKES SURE THE REMINDER HAS A SUBJECT (2 January): the subject can be read in every arm below,
        // and one arm forgetting it saved «ذكرني أكلم ماما الساعة ٩ بالليل» with nothing to remind him of. A reminder
        // with no subject is not a reminder, so whatever arm answered, the subject is filled here if it is missing.
        Timer t = reminder0(said, now);
        if (t.ms > 0 && (t.what == null || t.what.length() == 0)) {
            String w = content(said);
            if (w.length() > 0) return new Timer(t.ms, t.firesAt, w, t.say + " بـ«" + w + "»");
        }
        return t;
    }

    static Timer reminder0(String said, long now) {
        String n = NameSlot.norm(said);
        String what = content(said);
        if (saysNow(n) && !n.contains("بعد")) {
            return new Timer(0, now, what, "تمام، هفكرك دلوقتي" + (what.length() > 0 ? " بـ«" + what + "»" : ""));
        }
        // the same zero on the reminder path (2 January): one sentence, two paths, one answer
        if (zeroLength(said)) return new Timer(0, 0, "", ZERO_QUESTION);
        String[] mark = new String[3];
        Alarm rule = clockRule(said, n, now, mark);
        if (rule != null) {
            if ("ASK".equals(mark[0])) return new Timer(0, 0, "", "دلوقتي ولا بكرة؟");
            long at = Long.parseLong(mark[1]);
            String day = mark[2] == null || mark[2].length() == 0 ? "" : mark[2] + " ";
            // the same rule on the reminder path (2 January): a moment that is not today and not tomorrow is said as
            // the date it is, because «هفكرك الساعة ٥:٠٠ ص» for a date a month away is a day he cannot check
            String when2 = day.length() > 0 ? day + "الساعة " + timeWords(at)
                    : (sameDay(at, now) ? "الساعة " + timeWords(at) : When.readBack(at, said));
            String say = "هفكرك " + when2
                    + (what.length() > 0 ? " بـ«" + what + "»" : "");
            return new Timer(at - now, at, what, say);
        }
        return reminderRaw(said, now);
    }

    static Timer reminderRaw(String said, long now) {
        // «بدري» IS NOT A TIME, IN EITHER FAMILY (main, 31 December): the alarm answers «بدري يعني الساعة كام؟», and
        // the reminder offered ten at night for the same word - two answers to one sentence, and one of them a guess.
        // It is checked before anything is resolved, so «فكرني بكرة الصبح بدري» asks the same question in both paths.
        String rnBadri = NameSlot.norm(said);
        if (rnBadri.contains("بدري") || rnBadri.contains("بدرى")) return new Timer(0, 0, "", "بدري يعني الساعة كام؟");
        // and the other end, in the same place and for the same reason: a word that names no hour must not become the
        // thing to remember («هفكرك ٢٠/١٢ الساعة ٨:٠٠ ص بـ«متاخر»»), and the two paths answer one sentence the same way
        if (rnBadri.contains("متاخر")) return new Timer(0, 0, "", "متأخر يعني الساعة كام؟");
        // «الصبح» WITH NO DAY, IN THE REMINDER TOO (main, 1 January: «الصلاة تسبق اليوم… وأي إصلاح وقت لازم يتطبق على
        // المسارين»): before ten in the morning the morning has not passed, so the app asks which day; after that it
        // means tomorrow at the app's own hour, and the offer says «بكره» in its own words. The alarm carries the same
        // rule with the same words, and a reminder for a moment that already went by rings at once or never.
        boolean morningOnly = (rnBadri.contains("الصبح") || rnBadri.contains("صباح"))
                && !When.namesDay(rnBadri) && !rnBadri.contains("بكرة") && !rnBadri.contains("بكره")
                && !rnBadri.contains("النهاردة") && !rnBadri.contains("النهارده")
                && When.clockHour(rnBadri) < 0 && duration(said) <= 0
                // a repeat is not a one-off morning: «فكرني كل اتنين الصبح» names its weekday and its repeat, and this
                // rule took the weekday away (WeekdaySweepTest caught it the same hour)
                && !rnBadri.contains("كل");
        if (morningOnly) {
            if (hourOfDay(now) < 10) return new Timer(0, 0, "", "الصبح يعني النهاردة ولا بكرة؟");
            Timer tm = withDefaultHour(said, 8, now);
            if (tm != null && tm.firesAt > now) return tm;
        }
        // the damaged length word is put back before the sentence is read for its content as well as its time, or the
        // reminder reads its own fault back to him: «ذكرني بعد يوممين» said «هفكرك ٢١/١٢ الساعة ٣:٠٠ م بـ«يوممين»»
        // and the thing to remember was the misheard word (found 21 December, the same third seed)
        said = repairLength(said);
        long ms = duration(said);
        // a day to come with no hour asks the hour as an offer with the default in it, before the length is turned
        // into a moment: «ذكرني بعد يومين» rang two days out at three in the afternoon, a time nobody said (main's
        // decision, 23 December - the same shape the weekday already asks in)
        String offR = dayOffsetWords(said);
        if (offR.length() > 0) {
            Timer t = withDefaultHour(said, 8, now);
            if (t != null) return t;
        }
        // «قبل ما أنام» is an hour he has in mind and has not said: the app asks it instead of picking eleven at night
        // (owner's seventh set, U49, 19 December)
        if (namesNight(said)) return new Timer(0, 0, "", NIGHT_QUESTION);
        if (ms <= 0) {
            // an hour with no part of the day is two different hours for a reminder exactly as it is for an alarm:
            // «فكرني ٧» rang at seven in the morning or at seven at night with nothing said, and the app had already
            // learned to ask that question about an alarm (blind set six, T04, 19 December)
            String rn = NameSlot.norm(said);
            // a reminder that repeats every day at nine needs no half of the day: the hour it names is the one it rings at
            // (owner's seventh set, U18, 19 December: «فكرني كل يوم الساعة ٩ بالدوا» is nine in the morning, every day)
            String rule18 = Every.parse(rn);
            if (rule18 != null && rule18.length() > 0) {
                When.Out w18 = When.resolve(said, now);
                if (w18.ok()) {
                    String what18 = content(said);
                    String say18 = "هفكرك " + w18.said + "، " + Every.spoken(rule18, rn);
                    if (what18.length() > 0) say18 = say18 + " بـ«" + what18 + "»";
                    return new Timer(w18.at - now, w18.at, what18, say18);
                }
            }
            // the day-part repair the alarm has had since decision 165 belongs to the reminder too: «ذكرني ٦ المرب»
            // asked «الساعة ٦ الصبح ولا بالليل؟» for a sentence that said sunset (found 20 December, decision 177)
            // the same rule the alarm uses, from the same place: the reminder asked about the hour for a day word
            // («فكرني الأحد الساعة ١٠») and stayed silent for «بكرة» (25 December, the verb sweep)
            if (hourWithoutPart(said)) return new Timer(0, 0, "", hourQuestion(said));
            // a reminder at a clock time or at an event, not only after a stretch of time: «نبهني ٧ الصبح»
            // and «فكرني لما أرجع البيت» were answered with a question because only a duration was read
            // (measured on the held-out slice, 15 December)
            // a day heard and the hour missing asks for the hour, whatever day it is: the BUILD DECISION of 19 December
            // («خلاص ذكرني السبت الصبح» asks «أفكرك السبت الساعة ٨ الصبح؟»). It used to fire only because the guessed
            // moment had already gone by, so the same sentence set itself silently once the moment was ahead
            // (found 20 December, fixing the past-weekday row)
            // a day he named AND a part of the day is a time, not a question: «السبت الصبح» is Saturday at eight in
            // both families. The alarm already set it that way, and the reminder asked «أفكرك السبت الساعة ٨ الصبح؟»
            // for the same words - asking about a time he already said is the defect 7.92 fixed («بالليل يعني كام؟»).
            // BUILD DECISION, 21 December (kb/decisions.jsonl decision-1061): this amends the EXAMPLE in the 19
            // December row, not its rule - a day alone (no part of the day) still asks and names the hour it would
            // use. The decision is the build's, with its reason and its measurement written down there; no message
            // from him asked for it, and nothing in this tree may say he did.
            String rnDay = NameSlot.norm(said);
            // A PRAYER IS NOT A DAY DEFAULT (2 January): «نبهني صلاة الجمعة» was answered by the alarm with the prayer's
            // question and by the reminder with eight in the morning on Friday - one sentence, two answers, and the
            // reminder's answer guesses an hour that is never guessed. A sentence with «صلاة» in it goes to the prayer
            // question below, in both families.
            if (When.clockHour(rnDay) < 0 && When.dayWord(said).length() > 0 && Clock.duration(said) <= 0
                    && !hasDayPart(rnDay) && !nearDayPart(rnDay) && !saysPrayer(rnDay)) {
                Timer td = withDefaultHour(said, 8, now);
                if (td != null) return td;
            }
            // «صلاة العصر» NAMES A PRAYER, AND «العصر» ALONE NAMES A PART OF THE DAY (main's decision, 31 December):
            // with the word «صلاة» in it the sentence asks the prayer's hour, because a prayer's hour is never guessed;
            // «العصر» and «الفجر» on their own keep the rule they already had (three in the afternoon; the dawn asks,
            // because its hour moves). The two cases are told apart by «صلاة» and by nothing else.
            String rnPrayer = NameSlot.norm(said);
            if (When.clockHour(rnPrayer) < 0 && Clock.duration(said) <= 0) {
                String prayerQ = prayerQuestion(said);
                if (prayerQ.length() > 0) return new Timer(0, 0, "", prayerQ);
            }
            When.Out w = When.resolve(said, now);
            // THE REASON IT COULD NOT BE SET IS THE ANSWER (2 January): «فكرني النهاردة ٣ العصر» said at half past eleven
            // at night got «قوللي بعد قد إيه» while the alarm got «الساعة ٣ عدّت النهاردة — أفكرك بكرة ٣/١ الساعة ٣:٠٠ م؟»
            // for the same words. The clock was read, the answer was not usable, and the reason was thrown away - so
            // the reminder asked him to say a length for a sentence that had already named a time. One sentence, one
            // answer, whichever verb he used.
            // NARROWED THE SAME HOUR, BY THE GATE: returning every reason When gives took 19 rows of the phone set
            // from «set» to «asked» (60/13 -> 41/32), because the reminder's own fall-throughs are more specific than
            // a generic reason. Only the reason this defect is about is carried: a time he named that has gone today.
            if (!w.ok() && w.why != null && w.why.contains("عدّت النهاردة")) return new Timer(0, 0, "", w.why);
            if (w.ok() && w.at > now) {
                String what = text(said);
                if (what.length() == 0) what = rest(said);
                String say = "هفكرك " + w.said;
                if (what.length() > 0) say = say + " بـ«" + what + "»";
                return new Timer(w.at - now, w.at, what, say);
            }
            // a reminder with no time in it at all asks when in its own words, not the alarm's «الساعة كام تقريبًا؟»
            // (owner's seventh set, U11 and U17, 19 December)
            if (When.clockHour(NameSlot.norm(said)) < 0) {
                // the day is heard and the hour is the missing part: the question names the hour, not the whole time
                // (owner, 19 December: «خلاص ذكرني السبت الصبح» asked «أفكرك إمتى؟» though «السبت الصبح» was said)
                // A PRAYER IS A TIME HE NAMED (31 December): «حط تنبيه صلاة الفجر» asked «أفكرك إمتى؟» and «نبهني
                // صلاة العصر» asked «تحب أحطه أنهي يوم؟» - the day, when the part that is missing is the hour. The
                // alarm path asks the one question that fits a prayer, because the prayer's hour is never guessed
                // (it moves through the year and differs by where he prays); the reminder asks the same one, so the
                // same request does not get three different questions.
                String prayer = prayerWord(said);
                if (prayer.length() > 0) return new Timer(0, 0, "", prayer + " عندك كام؟");
                String day = When.dayWord(said);
                if (day.length() > 0) {
                    Timer tw = withDefaultHour(said, 8, now);
                    if (tw != null) return tw;
                }
                // a day of the month is a day too: «فكرني كل شهر يوم ٥» asked «أفكرك إمتى؟» with the day and the repeat
                // sitting in the sentence (found 20 December, sweeping the weekday × repeat forms)
                String[] wt = NameSlot.norm(said).trim().split("\\s+");
                int dom = When.dayOfMonthIndex(wt);
                if (dom >= 0) {
                    String rep = Every.spoken(Every.parse(NameSlot.norm(said)), said);
                    String head = rep.length() > 0 ? rep + " " : "";
                    // THE QUESTION MUST NOT SAY THE DAY TWICE (2 January): «نبهني كل شهر يوم ٥» was answered «كل شهر
                    // يوم ٥ يوم ٥ الساعة كام؟» - the repeat reader had already written the day into the repeat, and the
                    // question put it in again. When the repeat already carries the number, only the hour is missing.
                    String num = Every.arabic(String.valueOf(When.dayOfMonthNumber(wt, dom)));
                    if (head.contains(num)) return new Timer(0, 0, "", head + "الساعة كام؟");
                    return new Timer(0, 0, "", head + "يوم " + num + " الساعة كام؟");
                }
                // «كل ساعة» IS A TIME HE SAID (main's decision, 31 December): the first ring is one hour from now,
                // and the line says so, so a wrong start is one word away. The repeat itself is taken from the
                // sentence by Every where the reminder is created, and the reminder is confirmed before it exists.
                // Only the hourly rule: «كل يوم» with no hour is not "in an hour" and keeps its question.
                String hourly = Every.parse(NameSlot.norm(said));
                if (hourly.startsWith("H:")) {
                    long first = now + 3600000L;
                    String whatH = content(said);
                    String sayH = "هفكرك " + Every.spoken(hourly, said) + "، أول مرة بعد ساعة من دلوقتي";
                    if (whatH.length() > 0) sayH = sayH + " بـ«" + whatH + "»";
                    return new Timer(3600000L, first, whatH, sayH);
                }
                // A REPEAT WITH NO HOUR ASKS THE SAME QUESTION THE ALARM ASKS (2 January): «نبهني كل يوم» was answered
                // «كل يوم الساعة ٨ الصبح؟» and «فكرني كل يوم» was answered «أفكرك إمتى؟» - one sentence, two answers,
                // and the reminder's answer asks him to compose a time the app is already offering in the other path.
                // The offer sets nothing: it is the question, with the app's own hour in it, and one word answers it.
                // (Making the reminder SET the hour instead was tried the same night and reverted: that is a guess.)
                // Only the repeats with no day in them: a weekday repeat («كل جمعة») already has the day the alarm's
                // own default hangs on, and the alarm sets it there - so the reminder sets it through the same block
                // below, in its own voice, instead of asking.
                String repAsk = Every.parse(NameSlot.norm(said));
                if ((repAsk.startsWith("D:") || repAsk.startsWith("W:") || repAsk.startsWith("M:"))
                        && !When.namesDay(said)) {
                    String sp = Every.spoken(repAsk, said);
                    if (sp.length() > 0) return new Timer(0, 0, "", sp + " الساعة ٨ الصبح؟");
                }
                // A REASON WITH NO HOUR GETS THE APP'S OWN HOUR, NOT AN EMPTY QUESTION (31 December): «حط منبه للدوا»
                // asked «أفكرك إمتى؟», which makes him compose a time from nothing. The app already has one hour it
                // offers when a day is named («أصحيك الاتنين الساعة ٨ الصبح؟»), and it offers the same one here: one
                // word accepts it, one word corrects it, and nothing is set until he answers. A sentence with no
                // reason in it at all («نبهني» alone) still asks the open question, because there is nothing to hang
                // an offer on.
                // a day he named counts as a default even when it is «بكرة» rather than a weekday, and so does a
                // length («بعد يومين»): the app has eight in the morning for those, and one word changes it
                String rnDef = NameSlot.norm(said);
                boolean dayDefault = When.namesDay(rnDef) || rnDef.contains("بكرة") || rnDef.contains("بكره")
                        || rnDef.contains("النهاردة") || rnDef.contains("النهارده") || dayOffsetWords(said).length() > 0;
                if (timeRequest(rnDef) && (dayDefault || ReasonHour.known(said))) {
                    Timer tr = withDefaultHour(said, ReasonHour.hour(said), now);
                    if (tr != null) return tr;
                }
                return new Timer(0, 0, "", "أفكرك إمتى؟");
            }
            return new Timer(0, 0, "", "قوللي بعد قد إيه — مثلاً «فكرني بعد ساعة»");
        }
        String what = content(said);
        long at = now + ms;
        String say = "هفكرك " + When.readBack(at, said);
        if (what.length() > 0) say = say + " بـ«" + what + "»";
        return new Timer(ms, at, what, say);
    }

    /**
     * The prayer he named, in his own word («الفجر»، «العصر»): the hour of a prayer is never guessed, so a reminder
     * about one asks it. Empty when the sentence names no prayer.
     */
    /**
     * The question a prayer asks when no hour was said. A prayer's hour moves through the year and differs by where he
     * prays, so it is asked, never guessed - in the alarm and in the reminder alike (main, 31 December: the fix went
     * into the reminder alone and the alarm kept guessing «الساعة ٣ العصر»). «العصر» and «المغرب» are parts of the day
     * in this country's speech and they are prayers too, so they ask in both families, with or without the word
     * «صلاة»; «العشا» alone stays the evening, because that word is dinner as much as it is a prayer. The day he named
     * is in the question: «الفجر عندك كام بكرة؟».
     */
    static String prayerQuestion(String said) {
        String n = NameSlot.norm(said);
        String prayer = prayerWord(said);
        // «صحيني بكرة للصلاة» names the prayer and not which one: the app cannot guess which of the five, so it asks
        // the hour of the prayer he said (main, 31 December - it was set at eight in the morning).
        if (prayer.length() == 0) {
            if (!saysPrayer(n)) return "";
            String d0 = When.dayWord(said);
            if (d0.length() == 0) {
                if (n.contains("بكرة")) d0 = "بكرة";
                else if (n.contains("بكره")) d0 = "بكره";
            }
            return "الصلاة عندك كام" + (d0.length() > 0 ? " " + d0 : "") + "؟";
        }
        String bare = prayer.startsWith("ال") && prayer.length() > 3 ? prayer.substring(2) : prayer;
        // every prayer asks, with or without the word «صلاة» (main, 31 December: «اضبط منبه للفجر بكرة» and «صحيني
        // بكرة للصلاة» were set at eight in the morning on the day's default - a prayer's hour is never guessed, and
        // the day does not make it a known hour)
        // THE THREE THAT ASK ALONE, AND THE TWO THAT DO NOT (31 December): the list was widened to every prayer word
        // and the tests that were already there said no. «الظهر» alone is twelve and «العشا»/«العشاء» alone are nine at
        // night - the reason table, and «العشا» is dinner as much as it is a prayer, which the comment above already
        // said. Four of the table's 120 forms came out as a question, and the foreign set lost a row that used to be
        // set: «نبهني وقت العشا». A prayer's word only asks on its own when the day does not already fix it: «العصر»
        // and «المغرب» are parts of the day that are prayers too, and «الفجر» asks because its hour moves through the
        // year. With the word «صلاة» in the sentence every prayer asks, whatever its word.
        boolean asksAlone = bare.equals(NameSlot.norm("عصر")) || bare.equals(NameSlot.norm("مغرب"))
                || bare.equals(NameSlot.norm("فجر"));
        if (!saysPrayer(n) && !asksAlone) return "";
        String day = When.dayWord(said);
        if (day.length() == 0) {
            if (n.contains("بكرة")) day = "بكرة";
            else if (n.contains("بكره")) day = "بكره";
            else if (n.contains("النهاردة") || n.contains("النهارده")) day = "النهاردة";
        }
        return prayer + " عندك كام" + (day.length() > 0 ? " " + day : "") + "؟";
    }

    /** True when the sentence carries the word «صلاة»: the word that makes a prayer a prayer and not a part of the day. */
    static boolean saysPrayer(String said) {
        String n = NameSlot.norm(said);
        String[] w = n.split("\\s+");
        for (int i = 0; i < w.length; i++) {
            String b = w[i].startsWith("ال") && w[i].length() > 3 ? w[i].substring(2) : w[i];
            String wi = glued(w[i]);
            String bi = wi.startsWith("ال") && wi.length() > 3 ? wi.substring(2) : wi;
            if (wi.equals(NameSlot.norm("صلاة")) || bi.equals(NameSlot.norm("صلاه")) || bi.equals(NameSlot.norm("صلاة"))) return true;
        }
        return false;
    }

    /** A word with the preposition the sets glue to its front taken off: «للفجر» -> «الفجر»، «بالعصر» -> «العصر». */
    static String glued(String w) {
        String[] prep = {"لل", "بال", "كال", "فال", "ل", "ب"};
        for (int i = 0; i < prep.length; i++) {
            if (w.startsWith(prep[i]) && w.length() > prep[i].length() + 2) {
                String rest = w.substring(prep[i].length());
                return prep[i].equals("لل") || prep[i].equals("بال") || prep[i].equals("كال") || prep[i].equals("فال")
                        ? rest : "ال" + rest;
            }
        }
        return w;
    }

    static String prayerWord(String said) {
        String n = NameSlot.norm(said);
        String[] prayers = {"الفجر", "فجر", "الظهر", "الضهر", "العصر", "المغرب", "العشا", "العشاء"};
        for (int i = 0; i < prayers.length; i++) {
            String p = NameSlot.norm(prayers[i]);
            String[] w = n.split("\\s+");
            for (int j = 0; j < w.length; j++) {
                // the preposition is glued on in the sets: «للفجر»، «للصلاة»، «بالعصر» (main, 31 December: the prayer
                // question never fired for «اضبط منبه للفجر بكرة» and the app offered eight in the morning instead)
                String wj = glued(w[j]);
                String b = wj.startsWith("ال") && wj.length() > 3 ? wj.substring(2) : wj;
                if (wj.equals(p) || b.equals(p)) {
                    return prayers[i].startsWith("ال") ? prayers[i] : "ال" + prayers[i];
                }
            }
        }
        return "";
    }

    /** The duration in a sentence: «١٠ دقايق»، «ساعتين»، «نص ساعة»، «بعد ٣ ساعات». */
    /**
     * The day he named to come, with no hour in it: «بعد يومين»، «بعد أسبوع». Empty when there is an hour, a part of
     * the day, or no day at all.
     *
     * <p>Main's decision, 23 December: «الجمعة الجاية» asks the hour and «بعد أسبوع» asks, and «بعد يومين» set an alarm
     * two days out at eight - the same sentence shape with three different behaviours. The family asks the same way:
     * a concrete offer with the default in it, «أصحيك بعد يومين الساعة ٨ الصبح؟», which is one «أيوه» and names his own
     * words back, not the open question «الساعة كام؟». Measured on the v2 candidate: 13 held-out rows read as wrong
     * because the app acted where the sentence gave it no hour.
     */
    public static String dayOffsetWords(String said) {
        String n = " " + NameSlot.norm(said) + " ";
        if (hasDayPart(n) || nearDayPart(n)) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile(" بعد\\s+(\\S+)(?:\\s+(\\S+))?").matcher(n);
        if (!m.find()) return "";
        String one = m.group(1) == null ? "" : m.group(1);
        String two = m.group(2) == null ? "" : m.group(2);
        // the unit is what makes it a day: «بعد يومين»، «بعد أسبوع»، «بعد تلات ايام»
        String offset = "";
        if (one.startsWith("يوم") || one.startsWith("أسبوع") || one.startsWith("اسبوع") || one.startsWith("يومين"))
            offset = ("بعد " + one).trim();
        // the plural with a count in front: «بعد ٣ ايام»، «بعد ٥ أسابيع» (found 24 December)
        else if (two.startsWith("يوم") || two.startsWith("أيام") || two.startsWith("ايام")
                || two.startsWith("أسبوع") || two.startsWith("اسبوع")
                || two.startsWith("أسابيع") || two.startsWith("اسابيع")
                || two.startsWith("شهور") || two.startsWith("أشهر") || two.startsWith("اشهر")
                || two.startsWith("سنين") || two.startsWith("سنوات") || two.startsWith("سنه"))
            offset = ("بعد " + one + " " + two).trim();
        if (offset.length() == 0) return "";
        // the words already say days or weeks: a length the duration reader could not work out («بعد ٣ اسابيع») is
        // still a day to come, and it used to fall through and ask «أفكرك إمتى؟» (found 24 December)
        if (duration(said) < 24L * 60 * 60 * 1000 && !(offset.contains("اسبوع") || offset.contains("أسبوع")
                || offset.contains("اسابيع") || offset.contains("أسابيع")
                || offset.contains("ايام") || offset.contains("أيام") || offset.contains("يوم"))) return "";
        // «بعد ٣ ايام» is a count of days, not three o'clock: the same number was read as the hour, and a reminder for
        // three days' time rang at three in the morning the next day (found 24 December). The hour only cancels the
        // offset when it is an hour of its own - «بعد ٣ ايام الساعة ٨» keeps its eight.
        int hour = When.clockHour(n);
        if (hour < 0) return offset;
        String[] w = offset.split("\\s+");
        int count = 0;
        if (w.length >= 2) {
            String d = Numbers.digits(w[1]);
            try { count = Integer.parseInt(d); } catch (Exception ignored) { count = 0; }
        }
        if (count > 0 && hour == count) return offset;
        return "";
    }

    /**
     * True when the sentence names a day to come and no hour, so the app asks the hour instead of acting: a weekday
     * name («الجمعة الجاية») or an explicit day offset («بعد يومين»), with no clock hour and no part of the day.
     *
     * <p>Public because the measurement asks the same question the app asks (test/CorpusTest), the way it already asks
     * StateAsk for a statement about the phone's own state. Corpus v2, 23 December.
     */
    public static boolean dayAsks(String said) {
        if (dayOffsetWords(said).length() > 0) return true;
        String n = NameSlot.norm(said);
        return When.namesDay(said) && When.clockHour(n) < 0 && !hasDayPart(n);
    }

    public static long duration(String said) {
        // the spoken numbers first, so a teen is one number: «خمسه عشر دقيقه» is fifteen minutes and not ten (the
        // calculator's own table decides what a number is, so the two cannot disagree)
        // «الساعة ٩» is a clock reading, not a stretch of an hour: the definite «الساعة» before a number is taken out here so
        // the reminder resolves the hour it names instead of reading «ساعة» as one hour (owner's seventh set, U18: «فكرني كل
        // يوم الساعة ٩ بالدوا» came back as one hour from now, ١٦:٠٠, and the hour it named was ٩)
        // THE ROOT DECIDES (main, 24 December): a unit is read from its root and every form of it, and the half, the
        // quarter and the minus are read there too («ساعة ونص» ٩٠، «ساعة إلا ربع» ٤٥، «ساعتين إلا ربع» ١٠٥).
        if (said != null && said.contains("بعد")) {
            long length = Length.of(repairLength(said));
            // A MONTH OR A YEAR HAS NO FIXED SPAN (main, 24 December): this returns "no span" instead of falling through to
            // a number, so the caller has to go to Length.at - which knows the day it starts from - or say it cannot. A
            // fallback number here is exactly the trap that rang «بعد ٣ شهور» at three in the morning.
            if (length == Length.CALENDAR) return -1;
            if (length > 0) return length;
        }
        String dur = NameSlot.norm(said);
        dur = dur.replaceAll("الساعه\\s+(" + ArabicText.ARABIC + "|[0-9])", "$1");
        // «بدل الساعة» is the clock, not an hour to add: a bare «الساعة» with no number after it and no «بعد» before
        // it is not a length of time. It set an alarm for 16:00 - one hour from now - for «صحيلي الأحد الجاي بدل
        // الساعة», a sentence about next Sunday (found 19 December, decision 170's four rows).
        if (!dur.contains("بعد") && !java.util.regex.Pattern.compile("الساعه\\s*(" + ArabicText.ARABIC + "|[0-9])").matcher(dur).find()) {
            dur = dur.replace("الساعه", " ").replace("الساعة", " ");
        }
        String s = " " + Calc.spoken(dur) + " ";
        // a length word the recogniser damaged by one letter is still that length: «بعد يوممين»، «بعد يوميين»،
        // «بعد يوين»، «بعد يومن»، «بعد يوذمين»، «بعد تلات ساات»، «بعد تلات سزاعات» all asked «يعني الساعة كام
        // تقريبًا؟» - the stretch of time left the sentence and the reminder had no time in it at all (found 21
        // December on a third held-out seed, 636 rows measured for the first time: 30 of its 98 questions were a
        // damaged «بعد يومين» or a damaged «بعد تلات ساعات», the largest single group there). The repair touches a
        // word only where a length stands - right after «بعد»، «كل»، a number or a timer's own word - so a content
        // word or a name that happens to sit one letter from «ساعه» is left exactly as it was heard.
        s = repairLength(s);
        // «ساعة إلا ربع» is three quarters of an hour: the «إلا» takes from the unit in front of it. The number layer
        // has usually turned the words into a «-0.25» token by the time this runs, so both shapes are read here.
        // (the bot's parser, 16 December: ours said a whole hour where its said forty five minutes)
        double off = 0;
        java.util.regex.Matcher offm = java.util.regex.Pattern
                .compile("(?:الا|إلا)\\s+(ربع|تلت|نص)|-0\\.(25|5|3333|333)").matcher(s);
        if (offm.find()) {
            String w = offm.group(1) == null ? "" : offm.group(1);
            String d = offm.group(2) == null ? "" : offm.group(2);
            off = w.equals("ربع") || "25".equals(d) ? 0.25
                    : w.equals("تلت") || "3333".equals(d) || "333".equals(d) ? 1.0 / 3.0 : 0.5;
        }
        if (s.contains(" نص ساعه ") || s.contains(" نص ساعة ")) return 30L * 60 * 1000;
        if (s.contains(" ربع ساعه ") || s.contains(" ربع ساعة ")) return 15L * 60 * 1000;
        if (s.contains(" ساعتين ") || s.contains(" ساعتين ") || s.contains(" ساعتين")) {
            // «ساعتين ونص» is two and a half: the half after the dual was read as nothing, so two hours was answered
            // for two and a half (owner's blind set, 18 December)
            double dualHalf = 0;
            if (s.contains(" ساعتين ونص") || s.contains(" ساعتين والنص")) dualHalf = 0.5;
            if (s.contains(" ساعتين وربع") || s.contains(" ساعتين والربع")) dualHalf = 0.25;
            if (off > 0) return hours(2 + dualHalf - off);
            return (long) ((2 + dualHalf) * 60 * 60 * 1000);
        }
        // the pairs he says without a number: «بعد دقيقتين», «بعد يومين», «بعد أسبوعين»
        if (s.contains(" دقيقتين ") || s.contains(" دقيقتين")) return 2L * 60 * 1000;
        // a timer says its length with no number and no «بعد»: «حطلي مؤقت ساعة»، «مؤقت دقيقة». A timer is a length by
        // construction, so a bare unit in it is the length (swept 20 December, every timer shape)
        boolean timerSaid = s.contains(" مؤقت ") || s.contains(" موقت ") || s.contains(" عدّاد ")
                || s.contains(" عداد ") || s.contains(" عد تنازلي ") || s.contains(" عد تنازلى ");
        // only when no number is said: «مؤقت ٩٠ دقيقة» is ninety minutes, and the bare rule read it as one
        boolean numbered = s.matches(".*\\d.*");
        if (!numbered) {
            String[] tt = s.trim().split("\\s+");
            // A ZERO IS A NUMBER (1 January): «مؤقت صفر ثانية» and «مؤقت ٠ ثانية» are one sentence, and they answered
            // differently - the word fell through to the bare-unit rule and became one second, while the digit gave no
            // duration at all. A length of zero is not a length, so the zero counts as said and the timer asks.
            for (int i = 0; i < tt.length; i++) {
                if (countOf(tt[i]) > 0 || Numbers.isZero(tt[i])) { numbered = true; break; }
            }
        }
        if (timerSaid && !numbered && (s.contains(" دقيقه ") || s.contains(" دقيقة "))) return 60L * 1000;
        if (timerSaid && !numbered && (s.contains(" ثانيه ") || s.contains(" ثانية "))) return 1000L;
        // one of a thing, said with no number: «بعد دقيقة» asked «أفكرك إمتى؟» and «بعد ثانية» the same
        // (measured 20 December, sweeping every length he says in a reminder and an alarm)
        if (s.contains(" بعد دقيقه") || s.contains(" بعد دقيقة")) return 60L * 1000;
        if (s.contains(" بعد ثانيه") || s.contains(" بعد ثانية")) return 1000L;
        if (s.contains(" ثانيتين ")) return 2L * 1000;
        // «بعد ٣ ايام» is three days, and it was read as three o'clock the next morning: the count with the days word
        // after it was never a length here, so the sentence fell through to the clock (found 24 December)
        java.util.regex.Matcher dm = java.util.regex.Pattern
                .compile("(\\d+)\\s*(?:ايام|أيام|يوم|اسابيع|أسابيع|اسبوع|أسبوع)").matcher(s);
        if (dm.find()) {
            try {
                int n = Integer.parseInt(dm.group(1));
                String unit = dm.group(0);
                boolean weeks = unit.contains("اسبوع") || unit.contains("أسبوع");
                if (n >= 1 && n <= 60) return (weeks ? 7L : 1L) * n * 24L * 60 * 60 * 1000;
            } catch (Exception ignored) { }
        }
        if (s.contains(" يومين ")) return 2 * 24L * 60 * 60 * 1000;
        if (s.contains(" بعد يوم ") || s.endsWith(" بعد يوم")) return 24L * 60 * 60 * 1000;
        if (s.contains(" بعد اسبوع ") || s.contains(" بعد أسبوع ")) return 7 * 24L * 60 * 60 * 1000;
        if (s.contains(" اسبوعين ") || s.contains(" أسبوعين ")) return 14 * 24L * 60 * 60 * 1000;
        // «تلات دقايق ونص» is three and a half minutes: the «ونص» after a unit is half of that unit, and reading it as
        // nothing put the reminder at the wrong minute (18 December, the owner's list)
        double n = -1;
        String[] tok = s.trim().split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            double v = countOf(tok[i]);
            if (v > 0) {
                n = v;
                // the unit is the word after the number
                String unit = i + 1 < tok.length ? tok[i + 1] : "";
                // «دقايق» and the mangled «دقاييق» are the same unit: the corrector picks the plural and the
                // doubling is how the recogniser writes it, so the stem decides and not the whole word
                // «دقيقة»، «دقايق»، «دقييقة»، «دقاييق»: the recogniser doubles a letter and the corrector picks the
                // plural, so the stem decides and not the whole word
                // «تلات دقايق ونص» is three and a half: the half comes after the unit, and reading it as nothing put
                // the reminder at the wrong minute (18 December, the owner's list)
                double plus = 0;
                if (i + 2 < tok.length && (tok[i + 2].equals("ونص") || tok[i + 2].equals("والنص") || tok[i + 2].equals("0.5"))) plus = 0.5;
                if (i + 2 < tok.length && (tok[i + 2].equals("وربع") || tok[i + 2].equals("والربع") || tok[i + 2].equals("0.25"))) plus = 0.25;
                if (unit.contains("دقي") || unit.contains("دقا")) return Math.round((v - off + plus) * 60.0) * 1000L;
                if (unit.contains("ثاني") || unit.contains("ثواني")) return Math.round((v - off) * 1000.0);
                if (unit.contains("ساع") || unit.contains("ساعت")) return hours(v - off + plus);
                if (unit.contains("يوم") || unit.contains("ايام") || unit.contains("أيام")) return Math.round((v - off) * 24.0 * 60.0) * 60L * 1000;
                if (unit.contains("اسبوع") || unit.contains("أسبوع")) return Math.round((v - off) * 7.0 * 24.0 * 60.0) * 60L * 1000;
            }
            if (tok[i].contains("ساعه") || tok[i].contains("ساعة")) {
                // «ساعة ونص»: the half comes after the unit, and the number layer writes it as a «0.5» of its own
                double half = 0;
                if (i + 1 < tok.length && (tok[i + 1].equals("0.5") || tok[i + 1].equals("ونص") || tok[i + 1].equals("والنص"))) half = 0.5;
                // a bare hour is a length only when he said it as one: «بعد ساعة»، «ساعة ونص». «بدل الساعة» and its
                // misspelling «بدل اساعة» are the clock, and reading them as one hour set an alarm for 16:00 on a
                // sentence about next Sunday (19 December, decision 171 - the last of the four rows)
                if (!timerSaid && !s.contains(" بعد ") && !s.startsWith("بعد ") && half <= 0) continue;
                return hours(1 + half - off);
            }
        }
        return -1;
    }

    /** The length words a damaged sentence may still be saying: one fault away, and they carry a stretch of time. */
    private static final String[] LENGTHS = {
        "يومين", "ايام", "أيام", "ساعه", "ساعة", "ساعات", "ساعتين", "دقيقه", "دقيقة", "دقايق",
        "دقيقتين", "ثانيه", "ثانية", "ثانيتين", "اسبوع", "أسبوع", "اسبوعين", "أسبوعين", "شهر", "شهرين"
    };

    /** Whether the word in front of a length is a place a length stands in. */
    private static boolean lengthSlot(String w) {
        if (w == null) return false;
        if (w.equals("بعد") || w.equals("كل") || w.equals("مؤقت") || w.equals("موقت") || w.equals("عداد")
                || w.equals("عدّاد") || w.equals("عد") || w.equals("خلال") || w.equals("لمدة")) return true;
        return countOf(w) > 0;
    }

    /**
     * The sentence with every damaged length word put back, and nothing else touched.
     *
     * <p>One fault only, the same four the corpus damages with: a letter dropped, doubled, swapped with its neighbour
     * or replaced. A word that is two faults away is not repaired: it is not the same word any more.
     */
    static String repairLength(String s) {
        if (s == null || s.length() == 0) return s;
        // the sentence keeps the shape it came in: duration() reads it padded with a space on each side, and the
        // reminder reads it unpadded
        boolean padded = s.startsWith(" ") && s.endsWith(" ");
        String[] tok = s.trim().split("\\s+");
        boolean changed = false;
        for (int i = 1; i < tok.length; i++) {
            String t = tok[i];
            // «نص» و«ربع» carry half an hour only with a unit after them, and a three-letter word one fault away from
            // another three-letter word is a different word far too often to guess
            if (t.length() < 4) continue;
            boolean known = false;
            for (String k : LENGTHS) if (k.equals(t)) { known = true; break; }
            if (known) continue;
            if (!lengthSlot(tok[i - 1])) continue;
            for (String k : LENGTHS) {
                if (Repair.oneEdit(t, k)) { tok[i] = k; changed = true; break; }
            }
        }
        if (!changed) return s;
        // joined by hand: String.join arrived in Android 8 and the app says it runs on Android 7 (ApiLevelTest)
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < tok.length; i++) {
            if (i > 0) out.append(' ');
            out.append(tok[i]);
        }
        return padded ? " " + out + " " : out.toString();
    }

    /**
     * The count in front of a unit, decimals included: the number layer writes «نص ساعة» as «0.5 ساعة» and «ساعة إلا
     * ربع» as a fraction, and reading «0.5» as five hours was the shape of the old bug.
     */
    static double countOf(String w) {
        if (w == null) return -1;
        if (w.indexOf('.') >= 0) {
            try { return Double.parseDouble(w.replaceAll("[^0-9.]", "")); } catch (Throwable ignored) { return -1; }
        }
        long v = count(w);
        if (v > 0) return v;
        // «تلاتين دقيقة»: the spoken number is a count, from the calculator's own table
        long spoken = Calc.spokenValue(w);
        return spoken > 0 ? spoken : -1;
    }

    /** How many clock hours the sentence names, so two of them can be told apart from one. */
    static int countHours(String n) {
        int count = 0;
        String[] t = n.trim().split("\\s+");
        for (int i = 0; i < t.length; i++) {
            String d = When.latinDigits(t[i]);
            if (d.length() > 0 && d.indexOf(':') < 0) {
                try { int v = Integer.parseInt(d); if (v >= 0 && v <= 24) count++; } catch (Exception ignored) { }
            }
        }
        return count;
    }

    /**
     * A part of the day misspelt by one letter is still the part of the day: «١١ العظهر» is eleven in the morning.
     *
     * <p>Found 19 December on the regenerated held-out set: the app read the hour and then asked «الساعة ١١ الصبح ولا
     * بالليل؟» for a sentence that said noon, because «العظهر» is one letter from «الظهر» and the day-part list only
     * matched whole words. The misspelling families are a quarter of the corpus, and the day part had no near match
     * while the verbs and the app names both had one.
     */
    static boolean nearDayPart(String n) {
        // «بليل» is how he says it: «نبهني الساعة ٨ بليل» was answered «الساعة ٨ الصبح ولا بالليل؟», a question about
        // the part of the day he had just said (measured 21 December on the set written by somebody else)
        String[] parts = {"الصبح", "صباح", "الظهر", "الضهر", "العصر", "المغرب", "بالليل", "بليل", "الليل", "بالعشا",
                "العشا", "المسا", "مسا", "الفجر"};
        String[] w = n.split(" ");
        for (int i = 0; i < w.length; i++) {
            if (w[i].length() < 4) continue;
            for (int k = 0; k < parts.length; k++) {
                if (Math.abs(w[i].length() - parts[k].length()) > 1) continue;
                if (oneApart(w[i], parts[k])) return true;
            }
        }
        return false;
    }

    /**
     * Two words one letter apart: an inserted, dropped, replaced or **swapped** letter.
     *
     * <p>The swap was missing: «ازنل» against «انزل» read as two differences and was not repaired, so two held-out
     * status rows kept asking «أنشر إيه؟» for a sentence that said what to post (found 20 December, decision 176). A
     * swap is one of the four faults his own examples show, and a rule that reads three of them is a rule with a hole.
     */
    static boolean oneApart(String a, String b) {
        if (a.equals(b)) return true;
        int i = 0, j = 0, slips = 0;
        while (i < a.length() && j < b.length()) {
            if (a.charAt(i) == b.charAt(j)) { i++; j++; continue; }
            // two letters the other way round: «ازنل» / «انزل» is one fault, not two
            if (i + 1 < a.length() && j + 1 < b.length()
                    && a.charAt(i) == b.charAt(j + 1) && a.charAt(i + 1) == b.charAt(j)) {
                if (++slips > 1) return false;
                i += 2;
                j += 2;
                continue;
            }
            if (++slips > 1) return false;
            if (a.length() > b.length()) i++;
            else if (b.length() > a.length()) j++;
            else { i++; j++; }
        }
        return slips + (a.length() - i) + (b.length() - j) <= 1;
    }

    /** Whether the sentence names the part of the day the hour belongs to. */
    /** The part of the day he said, in his own word: the question names it instead of «الصبح» every time. */
    static String dayPartWord(String n) {
        String[] parts = {"الصبح", "صباح", "الظهر", "الضهر", "العصر", "المغرب", "بالليل", "الليل", "بالعشا",
                "العشا", "المسا", "مسا", "الفجر"};
        for (int i = 0; i < parts.length; i++) if (n.contains(parts[i])) return parts[i];
        return "الصبح";
    }

    static boolean hasDayPart(String n) {
        String[] parts = {"الصبح", "صباح", "الظهر", "الضهر", "العصر", "المغرب", "بالليل", "الليل", "بالعشا",
                "العشا", "المسا", "مسا", "الفجر"};
        for (int i = 0; i < parts.length; i++) if (n.contains(parts[i])) return true;
        return false;
    }

    /** A number of hours as milliseconds, rounded to the minute. */
    static long hours(double h) {
        return Math.round(h * 60.0) * 60L * 1000;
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

    /**
     * What he wants to be reminded of, wherever in the sentence he put it.
     *
     * <p>Found 2 January 2027, sweeping content words: the reminder took its subject from {@link #rest}, which reads only
     * what comes AFTER the last time word - so «فكرني أشتري عيش بعد ساعة», «فكرني أدفع الفاتورة بكرة الصبح» and «ذكرني
     * أكلم ماما الساعة ٩ بالليل» were all saved with NOTHING to remind him of, and would have rung saying only the
     * time. «فكرني بعد ساعتين أروح للدكتور» worked because its subject came last. A reminder with no subject is not a
     * reminder (main, 31 December: an empty record is a question, not a save).
     */
    static String content(String said) {
        String c0 = contentRaw(said);
        // the words that hang the subject on to the sentence are not part of it: «نبهني بعد ساعة على الدوا» said it
        // would remind him of «علي الدوا», and «حط مؤقت ١٠ دقايق اسمه شاي» of «اسمه شاي» (2 January)
        String[] fronts = {"علي ", "على ", "اسمه ", "اسمها ", "بـ ", "ب ", "عن ", "لل ", "ل "};
        for (int i = 0; i < fronts.length; i++) {
            if (c0.startsWith(fronts[i]) && c0.length() > fronts[i].length()) c0 = c0.substring(fronts[i].length()).trim();
        }
        // the same connectors written on to the word: «للشاي» is «شاي», «بالدوا» is «الدوا»
        String[] glued = {"لل", "بال", "كال", "فال", "ل", "ب"};
        for (int i = 0; i < glued.length; i++) {
            if (c0.startsWith(glued[i]) && c0.length() > glued[i].length() + 2) {
                c0 = c0.substring(glued[i].length()).trim();
                break;
            }
        }
        return c0;
    }

    static String contentRaw(String said) {
        String t = text(said);
        if (t.length() > 0) return t;
        String r = rest(said);
        if (r.length() > 0) return r;
        // the subject came first: everything before the first time word, with the verb taken out
        String n = NameSlot.norm(said).trim();
        if (n.length() == 0) return "";
        String[] w = n.split("\\s+");
        int first = -1;
        for (int i = 0; i < w.length; i++) {
            if (isTimeWord(w[i]) || count(w[i]) > 0) { first = i; break; }
        }
        if (first <= 0) return "";
        // the verb, and the article on a time word that is written with one («الساعة» is «ساعه» to the reader): both are
        // the app's own scaffolding, not something he wants read back to him
        String[] verbs = {"نبهن", "صحين", "صحيل", "فكرن", "ذكرن", "حط", "ظبط", "اضبط", "منبه", "تنبيه", "تذكير",
            "مؤقت", "موقت", "عداد", "عايز", "عاوز", "ممكن", "لي", "ل"};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < first; i++) {
            String x = w[i];
            boolean skip = false;
            for (int j = 0; j < verbs.length; j++) {
                if (x.startsWith(NameSlot.norm(Normalize.of(verbs[j])))) { skip = true; break; }
            }
            if (skip) continue;
            // «الساعه» and «الدقيقه»: a time word with its article on
            String bare = x.startsWith("ال") ? x.substring(2) : x;
            if (isTimeWord(bare) || isTimeWord(x)) continue;
            if (b.length() > 0) b.append(' ');
            b.append(x);
        }
        return b.toString().trim();
    }

    static boolean isTimeWord(String w) {
        // the unit by its root, not by a spelling on a list (main, 24 December): «فكرني بعد ٦ شهور» left «شهور» as the
        // thing to be reminded of, and the app said it would remind him of «شهور»
        if (Length.rootOf(NameSlot.norm(w == null ? "" : w)) >= 0) return true;
        // «الليل» is part of the time it belongs to: «فكرني نص الليل» was set for midnight with «الليل» left in the
        // thing he is to be reminded of, so the app said it would remind him of the night (found 21 December)
        // THE SPELLING HE WRITES, NOT THE ONE THE DICTIONARY HAS (2 January): «فكرني الضهر بكرة» was saved with «الضهر»
        // as the thing to remember - the day part with the Egyptian «ض» was not on the list, which carried «الظهر» only,
        // so the time became the subject. Same for «المسا» and «مسا», which are how he says the evening.
        String[] words = {"ساعه", "ساعتين", "ساعات", "دقيقه", "دقايق", "دقيقتين", "نص", "ربع", "يوم", "يومين",
            "ايام", "اسبوع", "اسبوعين", "الصبح", "الظهر", "الضهر", "ضهر", "العصر", "المغرب", "العشا", "الفجر",
            "الليل", "المسا", "مسا", "بكره", "النهارده", "دلوقتي", "حالا", "بعد", "بعدين",
            // the short weekday forms that are not a prefix of the long one
            "الحد", "الاتنين", "التلات"};
        String word = NameSlot.norm(Normalize.of(w == null ? "" : w));
        for (int i = 0; i < words.length; i++) {
            if (word.equals(NameSlot.norm(Normalize.of(words[i])))) return true;
        }
        // A WEEKDAY IS PART OF THE TIME (2 January): «فكرني الجمعة الصبح» was saved with «الجمعه» as the thing to
        // remember - the day he named became the subject, which is the defect «الضهر» had, on the other kind of day
        // word. Every weekday, with and without its article.
        for (int i = 0; i < When.DAYS.length; i++) {
            String longForm = NameSlot.norm(Normalize.of(When.DAYS[i]));
            String bareForm = When.DAYS[i].startsWith("ال")
                    ? NameSlot.norm(Normalize.of(When.DAYS[i].substring(2))) : longForm;
            if (word.equals(longForm) || word.equals(bareForm)) return true;
        }
        // the same part of the day said with the «ب» people put in front of it (1 January): «نبهني ٧ بالليل» was set
        // for seven in the evening and the app said it would remind him of «بالليل» - a time word left in the thing he
        // is to be reminded of, which is the defect «نص الليل» had (21 December) on the form the list did not carry
        if (word.length() > 2 && word.charAt(0) == 'ب') {
            String bare = word.substring(1);
            for (int i = 0; i < words.length; i++) {
                if (bare.equals(NameSlot.norm(Normalize.of(words[i])))) return true;
            }
        }
        return false;
    }

    /** The words after «بـ» or «عن», which is what he wants to be reminded of. */
    public static String text(String said) {
        String s = said == null ? "" : said;
        int i = s.lastIndexOf(" بـ");
        if (i < 0) i = s.lastIndexOf(" عن ");
        if (i < 0) return "";
        String t = s.substring(i + 2).trim();
        // the tatweel that holds «بـ» on to the word is not part of what he wants reminded of (1 January): the app's
        // own way of writing a subject left it in, so «فكرني بعد ساعة بـ«الدوا»» said it would remind him of «ـ«الدوا»»
        // - and said the «بـ» again in front of it
        t = t.replaceAll("^\u0640+", "").trim();
        t = t.replaceAll("^[\"«»]+|[\"«»]+$", "").trim();
        return t;
    }

    /** «١٠ دقايق»، «ساعتين»، «٣ ساعات» — how the duration is said back. */
    public static String human(long ms) {
        // UNDER A MINUTE THE SENTENCE SAYS SECONDS (1 January): «مؤقت ١٠ ثواني» was announced «المؤقت على ٠ دقايق» -
        // a timer that tells him it is zero minutes long, so the one thing he needs to hear is missing. The wording
        // is Alive's, the one the app already uses for a number of seconds.
        if (ms < 60000) {
            long sec = Math.max(1, Math.round(ms / 1000.0));
            return Calc.toArabicDigits(String.valueOf(sec)) + " ثانية";
        }
        long min = Math.round(ms / 60000.0);
        if (min < 60) return Calc.toArabicDigits(String.valueOf(min)) + " دقايق";
        if (min == 60) return "ساعة";
        if (min == 120) return "ساعتين";
        if (min % 60 == 0) return Calc.toArabicDigits(String.valueOf(min / 60)) + " ساعات";
        return Calc.toArabicDigits(String.valueOf(min)) + " دقيقة";
    }
}
