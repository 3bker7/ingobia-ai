import ai.ingobia.voice.Clock;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * The parts of the day, as he says them and as this country says them.
 *
 * <p>Found 24 December grading the hour axis: «فكرني بكرة الساعة ٢ الضهر» was set for 02:00 - an alarm at two in the
 * morning for the two in the afternoon he said - and «نبهني الساعة ٧ المسا» asked «الصبح ولا بالليل؟» because «المسا»
 * was not a word the clock reader knew at all.
 *
 * <p>main's mapping: الضهر = ١٢، العصر = ٣، المغرب = ٦، المسا = ٧، بالليل = ٩، الفجر = ٤، نص الليل = ١٢ بالليل،
 * الصبح = صباح - and the hour said with a part is the hour inside that part («الساعة ٢ الضهر» is two after noon), not
 * the part's own hour. What is not clear is asked, never guessed.
 */
public class DayPartTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        long now = java.time.ZonedDateTime.of(2026, 12, 23, 23, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
        ShippedPath.fixNow(now);
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US);

        // the hour said inside the part: the part decides which half of the day it is in
        String[][] inside = {
                {"فكرني الساعة ٢ الضهر", "2026-12-24 14:00"},
                {"فكرني الساعة ١٢ الضهر", "2026-12-24 12:00"},
                {"فكرني الساعة ٣ العصر", "2026-12-24 15:00"},
                {"فكرني الساعة ٦ المغرب", "2026-12-24 18:00"},
                {"فكرني الساعة ٧ المسا", "2026-12-24 19:00"},
                {"فكرني الساعة ١٠ المسا", "2026-12-24 22:00"},
                {"فكرني الساعة ٩ بالليل", "2026-12-24 21:00"},
                {"فكرني الساعة ٢ بالليل", "2026-12-24 02:00"},
                {"فكرني الساعة ٤ الفجر", "2026-12-24 04:00"},
                {"فكرني الساعة ٧ الصبح", "2026-12-24 07:00"},
                {"فكرني الساعة ١٢ الصبح", "2026-12-24 00:00"},
        };
        for (int i = 0; i < inside.length; i++) {
            long at = Clock.reminder(inside[i][0], now).firesAt;
            String got = f.format(new java.util.Date(at));
            t(inside[i][1].equals(got), "«" + inside[i][0] + "» rings at " + inside[i][1] + ": " + got);
        }

        // the part on its own is its own hour, main's numbers - except «العصر» and «المغرب», which are prayers as
        // well as parts of the day: they ask the hour in both families (main's decision, 31 December), and their two
        // checks live in the prayer block below with the rest.
        String[][] alone = {
                {"نبهني الضهر", "2026-12-24 12:00"},
                {"نبهني المسا", "2026-12-24 19:00"},
                {"نبهني نص الليل", "2026-12-24 00:00"},
        };
        for (int i = 0; i < alone.length; i++) {
            long at = Clock.reminder(alone[i][0], now).firesAt;
            String got = f.format(new java.util.Date(at));
            t(alone[i][1].equals(got), "«" + alone[i][0] + "» rings at " + alone[i][1] + ": " + got);
        }

        // what is not clear is asked, not guessed
        // «نبهني الساعة ٧» moved OUT of this list by main's decision (2 January): a stated clock time is its next
        // coming round, and the line says the day and the half out loud. The change is declared, not quiet - it used
        // to be graded here as "unclear is asked", and the two rows that stay are the ones that name a part of the day
        // the clock reader cannot place («٥ المسا», «٢ المسا»).
        String[] unclear = {"فكرني الساعة ٥ المسا", "فكرني الساعة ٢ المسا"};
        for (int i = 0; i < unclear.length; i++) {
            String d = ShippedPath.detail(unclear[i]);
            t(d.startsWith("ask=") && d.contains("الصبح ولا بالليل"), "«" + unclear[i] + "» asks which half of the day: " + d);
        }

        // THE BARE HOUR TAKES THE NEXT OCCURRENCE (main, 2 January, the same decision as «٥ ونص»): «نبهني ٧» at 2pm
        // is seven tonight, the same sentence at 6am is seven this morning, and either line says the day and the half
        // so a wrong reading is visible before it rings. On the code before this change both sentences asked.
        long at2pm = java.time.ZonedDateTime.of(2026, 12, 23, 14, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
        long at6am = java.time.ZonedDateTime.of(2026, 12, 23, 6, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
        Clock.Alarm eve = Clock.alarm("نبهني ٧", at2pm);
        t(eve.at > at2pm && eve.say.contains("النهاردة") && eve.say.contains("٧:٠٠ م"),
                "«نبهني ٧» at 2pm is seven tonight, and the line names the day and the half: " + eve.say);
        Clock.Alarm morn = Clock.alarm("نبهني ٧", at6am);
        t(morn.at > at6am && morn.say.contains("النهاردة") && morn.say.contains("٧:٠٠ ص"),
                "«نبهني ٧» at 6am is seven this morning, and the line names the day and the half: " + morn.say);

        // A PRAYER IN A REMINDER ASKS THE PRAYER'S HOUR (31 December): «حط تنبيه صلاة الفجر» was answered «أفكرك
        // إمتى؟» while «اضبط منبه صلاة الفجر» was answered «الفجر عندك كام؟» - one request, two different questions.
        // The hour of a prayer is never guessed, so the question is the one that fits it, whichever verb he used.
        long prayNow = System.currentTimeMillis();
        t("الفجر عندك كام؟".equals(Clock.reminder("حط تنبيه صلاة الفجر", prayNow).say),
                "a reminder about the dawn asks the dawn's hour: " + Clock.reminder("حط تنبيه صلاة الفجر", now).say);
        t("الفجر عندك كام؟".equals(Clock.reminder("اضبط منبه صلاة الفجر", prayNow).say),
                "and the alarm asks the same question: " + Clock.reminder("اضبط منبه صلاة الفجر", prayNow).say);
        // A DEFAULT HOUR IS USED, NOT ASKED (main, 31 December): the app has eight in the morning for a reason, so it
        // sets it and says which hour it used; the question was a turn spent on a word the app already knows.
        t(Clock.reminder("حط منبه للدوا", prayNow).firesAt > 0
                        && Clock.reminder("حط منبه للدوا", prayNow).say.indexOf("قولي لو عايز وقت تاني") > 0,
                "a reminder with a reason and no hour sets the app's hour and says it: "
                        + Clock.reminder("حط منبه للدوا", prayNow).say);

        // «صلاة العصر» NAMES A PRAYER AND «العصر» ALONE NAMES A PART OF THE DAY (main's decision, 31 December): the
        // word «صلاة» turns the question to the hour, because a prayer's hour is never guessed; «العصر» on its own
        // keeps the rule it had. The two cases are told apart by «صلاة» and by nothing else.
        t("العصر عندك كام؟".equals(Clock.reminder("نبهني صلاة العصر", prayNow).say),
                "a prayer with «صلاة» asks the hour: " + Clock.reminder("نبهني صلاة العصر", prayNow).say);
        t("المغرب عندك كام؟".equals(Clock.reminder("اضبط تنبيه صلاة المغرب", prayNow).say),
                "and so does «صلاة المغرب», instead of ringing at six on a guess: "
                        + Clock.reminder("اضبط تنبيه صلاة المغرب", prayNow).say);
        // a reason the table does not know and no hour: the open question, not a guessed eight (main, 31 December)
        t(Clock.reminder("نبهني كل يوم اشرب مية", prayNow).firesAt == 0,
                "a daily reminder with no hour and no known reason asks: "
                        + Clock.reminder("نبهني كل يوم اشرب مية", prayNow).say);

        // «كل ساعة» IS A TIME HE SAID (main's decision, 31 December): the first ring is one hour from now, and the
        // line says so. The repeat itself comes from the sentence where the reminder is created.
        Clock.Timer hourly = Clock.reminder("نبهني اشرب مية كل ساعة", prayNow);
        t(hourly.ms == 3600000L, "«كل ساعة» rings in an hour: " + hourly.ms);
        t(hourly.say.contains("كل ساعة") && hourly.say.contains("أول مرة بعد ساعة من دلوقتي"),
                "and says when the first one is: " + hourly.say);

        // A PRAYER'S HOUR IS ASKED IN BOTH FAMILIES (main, 31 December: the fix went into the reminder alone and the
        // alarm kept guessing «الساعة ٣ العصر»). One helper answers both, and these checks fail if either path goes
        // back to guessing. «العصر» and «المغرب» ask with or without the word «صلاة»; «العشا» alone stays the evening.
        String[][] asks = {
                {"اضبط منبه صلاة العصر", "العصر عندك كام؟"},
                {"اضبط منبه صلاة المغرب", "المغرب عندك كام؟"},
                {"حط منبه صلاة الظهر", "الظهر عندك كام؟"},
                {"حط منبه صلاة العشاء", "العشاء عندك كام؟"},
                {"اضبط منبه العصر", "العصر عندك كام؟"},
                {"نبهني صلاة العصر", "العصر عندك كام؟"},
                {"نبهني المغرب", "المغرب عندك كام؟"},
        };
        for (int i = 0; i < asks.length; i++) {
            Clock.Alarm al = Clock.alarm(asks[i][0], prayNow);
            t(al.at == 0 && asks[i][1].equals(al.say),
                    "the alarm asks, it does not guess: «" + asks[i][0] + "» → " + al.say + " (at " + al.at + ")");
            Clock.Timer tm = Clock.reminder(asks[i][0], prayNow);
            t(tm.ms == 0 && asks[i][1].equals(tm.say),
                    "and so does the reminder: «" + asks[i][0] + "» → " + tm.say + " (ms " + tm.ms + ")");
        }
        // the day he named is in the question, in both families
        t("الفجر عندك كام بكره؟".equals(Clock.reminder("فكرني بكرة صلاة الفجر", prayNow).say),
                "the day he said is in the question: " + Clock.reminder("فكرني بكرة صلاة الفجر", prayNow).say);
        t("الفجر عندك كام بكره؟".equals(Clock.alarm("اضبط منبه بكرة صلاة الفجر", prayNow).say),
                "and in the alarm's question too: " + Clock.alarm("اضبط منبه بكرة صلاة الفجر", prayNow).say);
        // «العشا» on its own is the evening, not a prayer, and it keeps its rule
        t(Clock.reminder("نبهني العشا", prayNow).ms > 0, "«نبهني العشا» still sets the evening, it is not a prayer");

        // THE REASON TABLE, EVERY LINE, IN THE FOUR FORMS PEOPLE USE, IN BOTH FAMILIES (main, 31 December): the first
        // version of this loop walked the bare word only, so it passed while «حط منبه للنوم» and «فكرني بالغدا» fell
        // back to eight in the morning. The table is asked on the bare form, and the words people put in front of it -
        // «لل»، «بال»، «ال»، and nothing - are the same word.
        int rows = 0, wrongRows = 0;
        for (int i = 0; i < ai.ingobia.voice.ReasonHour.TABLE.length; i++) {
            String word = ai.ingobia.voice.ReasonHour.TABLE[i][0];
            int hour = Integer.parseInt(ai.ingobia.voice.ReasonHour.TABLE[i][1]);
            String spoken = ai.ingobia.voice.ReasonHour.spoken(hour);
            String stem = word.startsWith("ال") && word.length() > 3 ? word.substring(2) : word;
            String[] forms = {stem, "ال" + stem, "لل" + stem, "بال" + stem};
            for (int k = 0; k < forms.length; k++) {
                rows++;
                Clock.Alarm al = Clock.alarm("حط منبه " + forms[k], prayNow);
                Clock.Timer tm = Clock.reminder("نبهني " + forms[k], prayNow);
                java.util.Calendar ca = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
                ca.setTimeInMillis(al.at > 0 ? al.at : prayNow);
                int alarmHour = al.at > 0 ? ca.get(java.util.Calendar.HOUR_OF_DAY) : -1;
                ca.setTimeInMillis(tm.firesAt > 0 ? tm.firesAt : prayNow);
                int remindHour = tm.firesAt > 0 ? ca.get(java.util.Calendar.HOUR_OF_DAY) : -1;
                boolean alarmOk = alarmHour == hour || al.say.contains(spoken);
                boolean remindOk = remindHour == hour || tm.say.contains(spoken);
                if (!alarmOk || !remindOk) {
                    wrongRows++;
                    System.out.println("BAD  «" + forms[k] + "» should be " + spoken + " in both: alarm «" + al.say
                            + "» at " + alarmHour + ", reminder «" + tm.say + "» at " + remindHour);
                }
            }
        }
        t(wrongRows == 0, "every line of the reason table, in the four forms, comes out right in both families ("
                + (rows - wrongRows) + " of " + rows + ")");
        // THE ONLY DEFAULT IS EIGHT (1 January, mutation M09). The catalogue tested the empty sentence's guard, and
        // nothing in the app ever asks an empty sentence for its hour - so the entry measured a branch nobody reaches
        // and scored SURVIVED. The rule a person meets is the other end of the same method: a reason the table does not
        // know gets eight in the morning, never noon. Measured directly, because the route asks instead of setting and
        // would hide the hour behind the question.
        String[] unknown = {"فكرني اقرا قران", "حط منبه اقرا قران", "نبهني ابعت للمدير", "فكرني اكلم بابا"};
        for (int i = 0; i < unknown.length; i++) {
            t(ai.ingobia.voice.ReasonHour.hour(unknown[i]) == 8,
                    "a reason not in the table gets eight, not noon: «" + unknown[i] + "» → "
                            + ai.ingobia.voice.ReasonHour.hour(unknown[i]));
        }
        t(ai.ingobia.voice.ReasonHour.hour("نبهني العشا") == 21,
                "and a reason in the table still gets its own hour: «نبهني العشا» → "
                        + ai.ingobia.voice.ReasonHour.hour("نبهني العشا"));

        // and a reason that is not in the table gets the only default, never an invented hour
        t(Clock.alarm("حط منبه اقرا قران", prayNow).at == 0,
                "a reason that is not in the table asks instead of taking a guessed hour: " + Clock.alarm("حط منبه اقرا قران", prayNow).say);

        // «بدري» SAYS THE SAME THING IN BOTH FAMILIES (main, 31 December): it is his word for an hour he has in mind
        // and has not said, so neither path may guess one, and the two may not answer differently.
        String[] badri = {"نبهني بدري", "حط منبه بدري", "فكرني بكرة الصبح بدري", "اضبط منبه بدري"};
        for (int i = 0; i < badri.length; i++) {
            String alSay = Clock.alarm(badri[i], prayNow).say;
            String remSay = Clock.reminder(badri[i], prayNow).say;
            t(alSay.equals(remSay) && alSay.contains("بدري"),
                    "«" + badri[i] + "» gets one answer from both paths: alarm «" + alSay + "», reminder «" + remSay + "»");
            t(Clock.alarm(badri[i], prayNow).at == 0 && Clock.reminder(badri[i], prayNow).ms == 0,
                    "and neither sets a time from it: «" + badri[i] + "»");
        }

        // A DAY TO COME WITH NO HOUR ASKS THE HOUR, AND THE OFFER CARRIES THE DEFAULT (main, 23 December, mutation M03
        // rewritten 1 January): «فكرني بعد يومين» rang two days out at the hour he happened to be standing in - and
        // nobody had said an hour. The offer names the day it means and the app's own hour, so one «أيوه» sets it. The
        // catalogue entry that used to hold this pointed at a line that is no longer in the file, so it had been
        // skipped and measuring nothing.
        String[] dayOffers = {"فكرني بعد يومين", "ذكرني بعد ٣ ايام"};
        int[] daysAhead = {2, 3};
        java.time.ZoneId tz = java.time.ZoneId.of("Africa/Cairo");
        java.time.LocalDate today = java.time.Instant.ofEpochMilli(now).atZone(tz).toLocalDate();
        for (int i = 0; i < dayOffers.length; i++) {
            ai.ingobia.voice.Clock.Timer off = Clock.reminder(dayOffers[i], now);
            java.time.ZonedDateTime when = java.time.Instant.ofEpochMilli(off.firesAt).atZone(tz);
            t(off.firesAt > now && when.getHour() == 8 && when.getMinute() == 0
                            && when.toLocalDate().equals(today.plusDays(daysAhead[i])),
                    "«" + dayOffers[i] + "» is offered at eight in the morning " + daysAhead[i] + " days out: "
                            + off.say);
        }

        // «متأخر» IS THE OTHER END OF «بدري» (1 January): an hour he has in mind and has not said, so neither path may
        // guess one, and the question names the word he said. The alarm had an arm for it - and that arm was dead: it
        // compared «متأخر» with the hamza against a sentence NameSlot.norm has already stripped of it, so it never
        // matched once. What the two paths did instead: the alarm offered eight, and the reminder took «متاخر» as the
        // thing to remember - «هفكرك ٢٠/١٢ الساعة ٨:٠٠ ص بـ«متاخر»» - a reminder about a word that is not a subject.
        // Found by measuring mutation M02, which scored SURVIVED because removing a dead arm changes nothing.
        String[] late = {"نبهني متأخر", "حط منبه متأخر", "اضبط منبه متأخر", "فكرني متأخر",
                "فكرني بكرة الصبح متأخر"};
        for (int i = 0; i < late.length; i++) {
            ai.ingobia.voice.Clock.Alarm al = Clock.alarm(late[i], prayNow);
            ai.ingobia.voice.Clock.Timer tm = Clock.reminder(late[i], prayNow);
            t(al.at == 0 && al.say.contains("متأخر"),
                    "«" + late[i] + "» asks the hour and names his word: " + al.say);
            t(tm.ms == 0 && tm.say.contains("متأخر"), "and the reminder asks it the same way: " + tm.say);
            t(tm.what.length() == 0 || tm.what.indexOf("متاخر") < 0,
                    "and «متأخر» is never the thing to remember: «" + tm.what + "»");
        }

        // A DEFAULT HOUR IS USED, NOT ASKED (main, 31 December): where the app already has an hour - the reason table's,
        // or eight in the morning for a day with no hour - it sets it and says which hour it used in the same line. The
        // question is kept only where the code has no hour at all: an hour with no half of the day, «بدري», a prayer.
        String[][] setNow = {
                {"حط منبه للدوا", "08:00"},
                {"اضبط منبه الفطار", "08:00"},
                {"حط منبه مشي", "18:00"},
                {"حط تنبيه نوم", "22:00"},
                {"اضبط منبه يوم الاتنين", "08:00"},
                {"فكرني بالدوا", "08:00"},
        };
        for (int i = 0; i < setNow.length; i++) {
            ai.ingobia.voice.Clock.Alarm al = Clock.alarm(setNow[i][0], now);
            ai.ingobia.voice.Clock.Timer tm = Clock.reminder(setNow[i][0], now);
            boolean alarmSet = al.at > 0;
            boolean reminderSet = tm.firesAt > 0;
            t(alarmSet || reminderSet, "«" + setNow[i][0] + "» is set, not asked");
            if (alarmSet) {
                t(f.format(new java.util.Date(al.at)).endsWith(setNow[i][1]),
                        "«" + setNow[i][0] + "» at the app's own hour " + setNow[i][1]);
                t(al.say.indexOf("غيّره لو مش مناسب") >= 0, "and the alarm says the assumption out loud");
            }
            if (reminderSet) {
                t(f.format(new java.util.Date(tm.firesAt)).endsWith(setNow[i][1]),
                        "«" + setNow[i][0] + "» at the app's own hour " + setNow[i][1]);
                t(tm.say.indexOf("قولي لو عايز وقت تاني") >= 0, "and the reminder says the assumption out loud");
            }
        }
        // and the questions that must stay questions, because the code has no hour for them
        // «حط منبه الساعة ٧» came out of this list with the bare-hour decision (2 January): a stated hour is its next
        // coming round now. The rows that stay name no hour at all - a bedtime, a prayer - and the question is the only
        // honest answer for them.
        String[] stillAsk = {"نبهني انام بدري", "حط منبه صلاة الفجر", "فكرني انام بدري"};
        for (int i = 0; i < stillAsk.length; i++) {
            boolean asksStill = Clock.alarm(stillAsk[i], now).at <= 0 || Clock.reminder(stillAsk[i], now).firesAt <= 0;
            t(asksStill, "«" + stillAsk[i] + "» still asks: no hour in the code for it");
        }
        System.out.println(bad == 0 ? "DayPartTest: PASS" : "DayPartTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
