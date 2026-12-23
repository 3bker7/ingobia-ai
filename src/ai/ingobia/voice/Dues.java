package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * A monthly installment, in main's shape (23 December): one row DESCRIBES the schedule - the day it comes down -
 * and that row is not money he owes. Each month the schedule makes one debt row, which is counted, paid and removed
 * like any bill.
 *
 * <p>The key that stops the same debt being written twice is (the schedule's own name and amount) + the month, and
 * it lives in the row's optional ninth column: {@code monthly:10} on the schedule, {@code copy:<name>:<piastres>:<month>}
 * on the month row. Generating twice in one month finds its own key and writes nothing, which is what a phone that
 * closes and opens again during the work needs.
 */
public final class Dues {

    private static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");

    public static final String ASK_DAY = "القسط بيتنزل يوم كام في الشهر؟";

    private Dues() { }

    /** True when the row describes a monthly schedule rather than a debt. */
    public static boolean isSchedule(RecordRow r) {
        return r != null && r.repeat.startsWith("monthly:");
    }

    /** The day of the month it comes down, or 0 when the row does not say. */
    public static int dayOf(RecordRow r) {
        if (r == null) return 0;
        if (r.repeat.startsWith("monthly:")) {
            // «monthly:10» or «monthly:10:r:2026-12» - the day is the first part either way
            String rest = r.repeat.substring("monthly:".length()).trim();
            int colon = rest.indexOf(':');
            try { return Integer.parseInt((colon < 0 ? rest : rest.substring(0, colon)).trim()); } catch (Throwable t) { }
        }
        // «يوم ١٠» in the row's own day words
        String w = r.when == null ? "" : r.when;
        int at = w.indexOf("يوم");
        if (at >= 0) {
            String rest = w.substring(at + 3).trim();
            String[] parts = rest.split("\\s+");
            if (parts.length > 0) {
                long d = Records.amountOfWord(parts[0]);
                if (d > 0 && d % 100 == 0) return (int) (d / 100);
            }
        }
        return 0;
    }

    /** The due day written in a row's own day words («يوم ١٠»), or 0 when it does not say one. */
    public static int dayIn(String when) {
        String w = when == null ? "" : when;
        int at = w.indexOf("يوم");
        if (at < 0) return 0;
        String[] parts = w.substring(at + 3).trim().split("\\s+");
        if (parts.length == 0) return 0;
        long d = Records.amountOfWord(parts[0]);
        return d > 0 && d % 100 == 0 ? (int) (d / 100) : 0;
    }

    /** The month key a copy is made under: «2026-12» in the owner's own timezone. */
    public static String monthKey(long now) {
        Calendar c = Calendar.getInstance(CAIRO);
        c.setTimeInMillis(now);
        int y = c.get(Calendar.YEAR), m = c.get(Calendar.MONTH) + 1;
        return y + "-" + (m < 10 ? "0" + m : String.valueOf(m));
    }

    /** The day of the month at {@code now}, in the owner's own timezone. */
    public static int dayNow(long now) {
        Calendar c = Calendar.getInstance(CAIRO);
        c.setTimeInMillis(now);
        return c.get(Calendar.DAY_OF_MONTH);
    }

    /** The key that marks this month's debt for one schedule. */
    public static String copyKey(RecordRow schedule, long now) {
        return "copy:" + schedule.category + ":" + schedule.piastres + ":" + monthKey(now);
    }

    /**
     * The rows this month still needs, for the schedules in the store: one per schedule, and none when the key for
     * that schedule and month is already there. Running it twice in one month returns nothing the second time.
     */
    public static List<String> roll(List<String> rows, long now) {
        List<String> add = new ArrayList<String>();
        if (rows == null) return add;
        List<RecordRow> schedules = new ArrayList<RecordRow>();
        List<RecordRow> all = new ArrayList<RecordRow>();
        for (int i = 0; i < rows.size(); i++) {
            RecordRow r = RecordRow.parse(rows.get(i));
            if (r == null) continue;
            all.add(r);
            if (isSchedule(r)) schedules.add(r);
        }
        for (int i = 0; i < schedules.size(); i++) {
            RecordRow s = schedules.get(i);
            int day = dayOf(s);
            if (day <= 0) continue;
            if (dayNow(now) < day) continue;           // not due yet this month
            String key = copyKey(s, now);
            boolean made = false;
            for (int j = 0; j < all.size() && !made; j++) if (key.equals(all.get(j).repeat)) made = true;
            if (made) continue;
            RecordRow month = RecordRow.of(Records.INSTALLMENT, s.piastres, s.category,
                    "شهر " + monthKey(now) + " يوم " + Calc.toArabicDigits(String.valueOf(day)),
                    s.source, key);
            add.add(month.line());
        }
        return add;
    }

    /**
     * «خلص القسط»: the schedule stops making new months. The rows already made stay - money he already owes is not
     * erased by stopping the plan (main, 23 December).
     */
    public static List<String> stop(List<String> rows, String said) {
        List<String> drop = new ArrayList<String>();
        if (!stops(said) || rows == null) return drop;
        for (int i = 0; i < rows.size(); i++) {
            RecordRow r = RecordRow.parse(rows.get(i));
            if (r != null && isSchedule(r)) drop.add(r.raw);
        }
        return drop;
    }

    /** True when he said the installment is over. */
    public static boolean stops(String said) {
        String n = Normalize.of(said == null ? "" : said);
        if (n.length() == 0) return false;
        boolean over = n.contains("خلص") || n.contains("خلصت") || n.contains("قفلت") || n.contains("وقفت")
                || n.contains("بطّل") || n.contains("بطل");
        return over && (n.contains("قسط") || n.contains("اقساط") || n.contains("أقساط"));
    }

    /** A reminder that is due now: what to say, and the schedule row marked so it is said once. */
    public static final class Reminder {
        public final String said;
        public final String oldLine;
        public final String newLine;
        Reminder(String said, String oldLine, String newLine) {
            this.said = said; this.oldLine = oldLine; this.newLine = newLine;
        }
    }

    /**
     * The one reminder (main, 23 December): on the due day or the day before, never after, and never twice. The
     * month it reminded for is written on the schedule row, so the phone can be opened ten times that day and he
     * hears it once.
     */
    public static Reminder reminder(List<String> rows, long now) {
        if (rows == null) return null;
        String month = monthKey(now);
        int today = dayNow(now);
        for (int i = 0; i < rows.size(); i++) {
            RecordRow r = RecordRow.parse(rows.get(i));
            if (!isSchedule(r)) continue;
            int day = dayOf(r);
            if (day <= 0) continue;
            if (today != day && today != day - 1) continue;           // before the day or after it: no word
            if (r.repeat.contains(":r:" + month)) continue;           // said once for this month
            String when = today == day ? "النهاردة" : "بكرة";
            String said = when + " قسط " + r.category + " " + Records.money(r.piastres) + " جنيه.";
            String marker = "monthly:" + day + ":r:" + month;
            return new Reminder(said, r.raw, r.withRepeat(marker).line());
        }
        return null;
    }

    /** The row as a monthly schedule: the day he gave, or 0 when he did not say one. */
    public static RecordRow schedule(RecordRow row, int day) {
        if (row == null) return null;
        return row.withRepeat("monthly:" + day);
    }
}
