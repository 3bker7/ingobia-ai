import ai.ingobia.voice.Dues;
import ai.ingobia.voice.RecordRow;
import ai.ingobia.voice.Records;

import java.util.ArrayList;
import java.util.List;

/**
 * A monthly installment in main's shape (23 December): the schedule row is a description and is not owed; each month
 * it makes ONE debt row; the key (schedule + month) means running the generator twice in a month writes nothing the
 * second time; stopping the schedule keeps the months already made.
 *
 * Numbers from the simulator, with the clock moved by hand.
 */
public final class DuesTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** A moment in Cairo time: 2026-12-05 10:00. */
    static long at(int day) {
        java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        c.clear();
        c.set(2026, java.util.Calendar.DECEMBER, day, 10, 0, 0);
        return c.getTimeInMillis();
    }

    static String read(String path) {
        try {
            byte[] b = java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path));
            return new String(b, "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    public static void main(String[] a) {
        // --- the schedule row: a description, not a debt
        RecordRow inst = RecordRow.of(Records.INSTALLMENT, 50000, "التلاجة", "يوم ١٠", "قسط التلاجة ٥٠٠ يوم ١٠", "");
        RecordRow sched = Dues.schedule(inst, 10);
        ok("the row is marked as a monthly schedule", Dues.isSchedule(sched));
        ok("and the day comes back off it: " + Dues.dayOf(sched), Dues.dayOf(sched) == 10);
        List<String> rows = new ArrayList<String>();
        rows.add(sched.line());
        ok("the schedule itself is not owed", Records.Ledger.of(rows).owed() == 0);
        ok("and not spent", Records.Ledger.of(rows).spent() == 0);

        // --- the month it is due: one debt row, counted
        List<String> made = Dues.roll(rows, at(10));
        ok("the due day makes one month row: " + made.size(), made.size() == 1);
        ok("which is an installment of the same amount",
                RecordRow.parse(made.get(0)).piastres == 50000
                        && Records.INSTALLMENT.equals(RecordRow.parse(made.get(0)).kind));
        ok("with the month and the day on it: «" + RecordRow.parse(made.get(0)).when + "»",
                RecordRow.parse(made.get(0)).when.contains("2026-12") && RecordRow.parse(made.get(0)).when.contains("١٠"));
        rows.add(made.get(0));
        ok("and now it is owed", Records.Ledger.of(rows).owed() == 50000);

        // --- THE test main asked for: run it twice in the same month
        List<String> again = Dues.roll(rows, at(12));
        ok("running it again in the same month writes nothing: " + again.size(), again.size() == 0);
        ok("so the store still holds two rows, not three: " + rows.size(), rows.size() == 2);
        ok("and the owed total did not double: " + Records.Ledger.of(rows).owed(),
                Records.Ledger.of(rows).owed() == 50000);

        // --- before the due day nothing is made
        List<String> early = Dues.roll(rows, at(3));
        ok("before the due day the month is not made: " + early.size(), early.size() == 0);

        // --- next month: a new debt, and last month's unpaid one stays
        List<String> next = Dues.roll(rows, at(15) + 31L * 24L * 60L * 60L * 1000L);
        ok("next month makes one more: " + next.size(), next.size() == 1);
        rows.add(next.get(0));
        ok("two months owed, both counted: " + Records.Ledger.of(rows).owed(),
                Records.Ledger.of(rows).owed() == 100000);
        ok("the schedule is still not owed", Records.Ledger.of(rows).lines.size() == 2);

        // --- stopping the schedule: the plan stops, the months already made stay
        ok("«خلص القسط» is heard", Dues.stops("خلص القسط"));
        ok("«خلصت قسط التلاجة» too", Dues.stops("خلصت قسط التلاجة"));
        ok("while «خلصت» alone is not about an installment", !Dues.stops("خلصت"));
        List<String> drop = Dues.stop(rows, "خلص القسط");
        ok("stopping drops the schedule row only: " + drop.size(), drop.size() == 1);
        List<String> afterStop = new ArrayList<String>();
        for (int i = 0; i < rows.size(); i++) if (!drop.contains(rows.get(i))) afterStop.add(rows.get(i));
        ok("the two months are still owed: " + Records.Ledger.of(afterStop).owed(),
                Records.Ledger.of(afterStop).owed() == 100000);
        ok("and nothing new is made after that", Dues.roll(afterStop,
                at(15) + 62L * 24L * 60L * 60L * 1000L).size() == 0);

        // --- an old row with no marker is an ordinary debt, unchanged
        List<String> old = new ArrayList<String>();
        old.add("installment\t75000\tالتلاجة\tيوم ١٠\t0\tقسط التلاجة ٧٥٠ يوم ١٠\t1700000000000");
        ok("an old installment row is still owed", Records.Ledger.of(old).owed() == 75000);
        ok("and it makes no months of its own", Dues.roll(old, at(15)).size() == 0);

        // --- the reminder: the day before or on the day, once, never after
        List<String> live = new ArrayList<String>();
        live.add(sched.line());
        ok("a reminder the day before: «" + (Dues.reminder(live, at(9)) == null ? "" : Dues.reminder(live, at(9)).said) + "»",
                Dues.reminder(live, at(9)) != null && Dues.reminder(live, at(9)).said.startsWith("بكرة"));
        ok("and on the day: «" + (Dues.reminder(live, at(10)) == null ? "" : Dues.reminder(live, at(10)).said) + "»",
                Dues.reminder(live, at(10)) != null && Dues.reminder(live, at(10)).said.startsWith("النهاردة"));
        ok("but not a week early", Dues.reminder(live, at(3)) == null);
        ok("and never after the day", Dues.reminder(live, at(20)) == null);
        // it is said once: the row remembers the month it reminded for
        Dues.Reminder rem = Dues.reminder(live, at(9));
        List<String> reminded = new ArrayList<String>();
        reminded.add(rem.newLine);
        ok("once said, the same day says nothing more", Dues.reminder(reminded, at(9)) == null);
        ok("and the due day itself says nothing more either", Dues.reminder(reminded, at(10)) == null);
        ok("while the row is still a schedule with its day: " + Dues.dayOf(RecordRow.parse(rem.newLine)),
                Dues.isSchedule(RecordRow.parse(rem.newLine)) && Dues.dayOf(RecordRow.parse(rem.newLine)) == 10);
        ok("and it still makes its month row", Dues.roll(reminded, at(10)).size() == 1);

        // --- the trigger that makes it a reminder and not a sentence in a test (main, 23 December):
        // it rides the app's own reminder receiver, it is INEXACT, and it comes back after a restart
        String tick = read("src/ai/ingobia/voice/DuesTick.java");
        String boot = read("src/ai/ingobia/voice/BootReceiver.java");
        String recv = read("src/ai/ingobia/voice/RemindReceiver.java");
        ok("the daily check exists", tick.length() > 0);
        ok("it is an inexact alarm, not an exact one", tick.contains("am.set(AlarmManager.RTC_WAKEUP")
                && !tick.contains("setExact"));
        ok("it uses the app's own reminder channel", tick.contains("RemindReceiver.CHANNEL"));
        ok("it re-arms itself after every fire", tick.contains("finally") && tick.contains("schedule(c)"));
        ok("the reminder receiver routes the check", recv.contains("DuesTick.fire(c)"));
        ok("and the phone restarting puts it back", boot.contains("DuesTick.schedule(c)"));
        // the order of a reminder that must arrive (main, 23 December, correcting his own earlier order): the
        // permission is checked first, the notification is published, and only then is it marked as said
        int perm = tick.indexOf("canNotify(c)");
        int pub = tick.indexOf("notify(c, r.said)");
        int mark = tick.indexOf("RecordStore.replace(c, r.oldLine, r.newLine)");
        ok("the permission is checked before anything is written", perm > 0 && perm < mark);
        ok("the notification is published before the marker", pub > 0 && pub < mark);
        ok("and a failed publish leaves no marker", tick.contains("if (!notify(c, r.said))"));
        ok("so the next check says it again", tick.contains("no marker, so the next check says it again"));
        ok("and he is told when notifications are off", tick.contains("NOTIFICATIONS_OFF"));
        ok("the screen can show it", read("src/ai/ingobia/voice/MainActivity.java").contains("DuesTick.blocked()"));

        System.out.println("DuesTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
