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
            try { return Integer.parseInt(r.repeat.substring("monthly:".length()).trim()); } catch (Throwable t) { }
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

    /** The row as a monthly schedule: the day he gave, or 0 when he did not say one. */
    public static RecordRow schedule(RecordRow row, int day) {
        if (row == null) return null;
        return row.withRepeat("monthly:" + day);
    }
}
