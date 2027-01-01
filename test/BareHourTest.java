import ai.ingobia.voice.Assist;
import ai.ingobia.voice.AskTime;
import ai.ingobia.voice.Clock;
import ai.ingobia.voice.When;

/**
 * An hour with no half of the day is the same question in all three families that set a time.
 *
 * <p>Found 25 December, sweeping the three families against each other: «حطلي موعد الساعة ١٠» was written into the
 * calendar as ten in the morning while «حط منبه الساعة ١٠» asked «الصبح ولا بالليل؟» - the same words, two answers.
 * And the question switched itself off when the sentence named the day: «حط منبه بكرة الساعة ١٠» set ten in the
 * morning with no question at all, which is twelve hours wrong if he meant the night.
 *
 * <p>The owner's rule is one rule for the alarm, the reminder and the appointment (19 December). The rule now lives in
 * one place, {@link Clock#hourWithoutPart}, and this file pins what it decides: what it asks, what it does not ask
 * about, and that the question it asks can be answered.
 */
public final class BareHourTest {

    static final long NOW = 1797685200000L;   // Saturday 19 December 2026, 15:00 Cairo
    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** What a family says for a sentence: the question, or the moment it sets. */
    static String said(String family, String sentence) {
        Assist.Reply r = Assist.decide(family, sentence, NOW);
        if (r == null) return "null";
        if (r.say != null && r.say.indexOf('؟') >= 0) return r.say;
        if (r.needsConfirm()) return "SET " + r.at;
        return "SET " + r.at + " " + (r.say == null ? "" : r.say);
    }

    public static void main(String[] a) {
        // ---- the three families ask the same question about the same words ----
        String[] bare = {"الساعة ١٠", "بكرة الساعة ١٠", "الأحد الساعة ١٠", "يوم ٥ الساعة ١٠"};
        String[] pre = {"حط منبه ", "فكرني ", "حطلي موعد "};
        String[] fams = {"ALARM", "REMIND", "CALENDAR"};
        for (int i = 0; i < bare.length; i++) {
            String alarm = said("ALARM", pre[0] + bare[i]);
            for (int k = 1; k < pre.length; k++) {
                String other = said(fams[k], pre[k] + bare[i]);
                ok(other.equals(alarm), "«" + pre[k] + bare[i] + "» answers «" + other
                        + "» while the alarm answers «" + alarm + "» - one rule for the three families");
            }
            ok(alarm.indexOf("الصبح ولا بالليل") >= 0, "«" + pre[0] + bare[i] + "» asks which half of the day: " + alarm);
            ok(alarm.indexOf("SET") < 0, "and it sets nothing: " + alarm);
        }

        // CHANGED 2 January by main's decision: an hour and a half is the next time it comes round, not a question, so
        // what comes back is the moment with its day and its half said out loud. The old line pinned the question.
        String half = Clock.alarm("حط منبه ٥ ونص", NOW).say;
        ok(Clock.alarm("حط منبه ٥ ونص", NOW).at > NOW && (half.indexOf("ص") > 0 || half.indexOf("م") > 0),
                "an hour and a half is set, and the half is said back: " + half);

        // ---- what is NOT that question: a part of the day, a length, a repeat, the dawn, a bedtime ----
        ok(Clock.alarm("حط منبه ١٠ الصبح", NOW).at > 0, "«١٠ الصبح» is ten in the morning, not a question");
        ok(Clock.alarm("حط منبه ١١ العظهر", NOW).at > 0,
                "«١١ العظهر» is the afternoon with a letter wrong, not a question about the half of the day");
        ok(Clock.alarm("حط منبه بعد ٣ ساعات", NOW).at > 0, "«بعد ٣ ساعات» is a length, not three o'clock");
        ok(Clock.reminder("فكرني الساعة ٤ الفجر", NOW).ms > 0,
                "«٤ الفجر» is the hour he said: the dawn moves, the four he said does not");
        ok(Clock.reminder("حط منبه كل يوم الساعة ٩", NOW).ms > 0,
                "a repeat at an hour is nine every day, his answer of 19 December, not a question");
        ok(Clock.alarm("حط منبه كل يوم الساعة ٩", NOW).at > 0,
                "and the alarm family reads the same words the same way as the reminder");

        // ---- the question is answerable: the next thing he says is joined to it and the request runs again ----
        String merged = AskTime.merge("حطلي موعد الساعة ١٠", "بالليل");
        When.Out w = When.resolve(merged, NOW);
        ok(w.ok(), "the appointment's question has a place for the answer: «" + merged + "»");
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(w.at);
        ok(w.ok() && c.get(java.util.Calendar.HOUR_OF_DAY) == 22,
                "and «بالليل» makes it ten at night: " + w.said);

        // ---- a repeating appointment is a repeating reminder, and it never happens in silence (main, 25 December) ----
        Assist.Reply rep = Assist.decide("CALENDAR", "حطلي موعد كل يوم ٧ الصبح", NOW);
        ok(rep != null && rep.kind == Assist.REMIND, "a repeating appointment is carried as a reminder the app can repeat");
        ok(rep != null && rep.confirm.indexOf("موعد متكرر مش هقدر أكتبه في التقويم") >= 0,
                "and the line says the calendar cannot hold it: " + (rep == null ? "" : rep.confirm));
        ok(rep != null && rep.confirm.indexOf("كل يوم") >= 0,
                "and names the repeat it will use: " + (rep == null ? "" : rep.confirm));
        ok(rep != null && rep.at > 0, "and carries the moment, so one «تمام» sets it");

        // ---- the same defect one family over: the day word switched the question off ----
        Clock.Alarm t = Clock.alarm("حط منبه بكرة الساعة ١٠", NOW);
        ok(t.at == 0 && t.say.indexOf("الصبح ولا بالليل") >= 0,
                "«حط منبه بكرة الساعة ١٠» asks which half of the day, as «الأحد الساعة ١٠» already did: " + t.say);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
