import ai.ingobia.voice.Clock;

/**
 * The app follows the phone's own clock, not Cairo.
 *
 * <p>The suite pins its own zone (Africa/Cairo) so two runs can be compared, and that pin could hide a worse
 * thing: an app that computes on Cairo would wake a man in Tokyo at the wrong hour, or Ahmed himself if he
 * travelled or changed his phone's time zone. This test is the one place the zone is moved, and it asks the same
 * three sentences under UTC and under Asia/Tokyo: the hour must come out in the zone the phone is set to.
 *
 * <p>A wall-clock hour, not an instant: «نبهني السبت الصبح» on a Tokyo phone is eight in the morning there.
 */
public final class ZoneTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** The hour of the day an instant falls on in the zone the JVM is set to. */
    static int hour(long at) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(at);
        return c.get(java.util.Calendar.HOUR_OF_DAY);
    }

    static int minute(long at) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(at);
        return c.get(java.util.Calendar.MINUTE);
    }

    public static void main(String[] a) {
        // Saturday 19 December 2026, 15:00 in Cairo, the instant the rest of the suite measures at
        final long NOW = 1797685200000L;
        java.util.TimeZone saved = java.util.TimeZone.getDefault();
        try {
            String[] zones = {"UTC", "Asia/Tokyo"};
            for (int i = 0; i < zones.length; i++) {
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zones[i]));
                Clock.Alarm sat = Clock.alarm("نبهني السبت الصبح", NOW);
                ok("on a " + zones[i] + " phone «نبهني السبت الصبح» is eight in the morning there",
                        sat.at > 0 && hour(sat.at) == 8 && minute(sat.at) == 0);
                // AMENDED 25 December (BUILD DECISION, in the same PLAN row as BareHourTest): «بكرة ٩» names a day and
                // an hour but not the half of it, and the app now asks which half - nine in the morning or nine at
                // night - as the alarm already did for the same words. The part of the day keeps this test measuring
                // what it was written for: the hour in the phone's own zone.
                Clock.Timer nine = Clock.reminder("فكرني بكرة ٩ الصبح", NOW);
                ok("and «فكرني بكرة ٩ الصبح» is nine there", nine.ms > 0 && hour(nine.firesAt) == 9);
                Clock.Alarm midnight = Clock.alarm("نبهني نص الليل", NOW);
                ok("and «نبهني نص الليل» is midnight there",
                        midnight.at > 0 && hour(midnight.at) == 0 && minute(midnight.at) == 0);
            }
            // the two zones must not land on the same instant: if they do, the hour was computed on one zone and
            // the other was only relabelled
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
            long utc = Clock.alarm("نبهني السبت الصبح", NOW).at;
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Tokyo"));
            long tokyo = Clock.alarm("نبهني السبت الصبح", NOW).at;
            ok("two phones nine hours apart are not woken at the same instant", utc != tokyo);
        } finally {
            java.util.TimeZone.setDefault(saved);
        }
        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
