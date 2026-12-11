import ai.ingobia.voice.Alive;
import ai.ingobia.voice.Dict;

/** Whether the listening part is running, said plainly, with the loop guard that keeps a restart honest. */
public class AliveTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    public static void main(String[] a) throws Exception {
        long t0 = 1700000000000L;

        Alive.reset();
        ok("a fresh process has not started", has(Alive.upLine(t0), "لسه مبتدتش"));
        ok("starting is allowed", Alive.start(t0));
        ok("and the uptime is said in his words", has(Alive.upLine(t0 + 3 * 60 * 1000L), "دقيقة"));
        ok("hours and minutes together", has(Alive.upLine(t0 + (3 * 60 + 12) * 60 * 1000L), "ساعة"));
        ok("seconds when it is seconds", has(Alive.duration(5000), "ثانية"));

        // ---- it stops, and says when ----
        Alive.stop(t0 + 60 * 60 * 1000L, "DESTROYED");
        ok("a stopped service says how long it has been down", has(Alive.upLine(t0 + 70 * 60 * 1000L), "وقفت من"));
        ok("the sentence carries the time it stopped", has(Alive.stopSentence(t0 + 70 * 60 * 1000L), "الساعة"));
        ok("and one press to come back", has(Alive.stopSentence(t0), "دوس ترجع شغالة"));
        ok("the stop code is kept for the report", Alive.lastStopCode().equals("DESTROYED"));

        // ---- the loop guard: a restart every minute is not a recovery ----
        Alive.reset();
        long now = t0;
        int allowed = 0;
        for (int i = 0; i < 6; i++) {
            if (Alive.start(now)) allowed++;
            Alive.stop(now + 30000L, "DESTROYED");
            now += 60000L;
        }
        ok("it does not keep restarting for ever", allowed <= Alive.MAX_RESTARTS + 1);
        ok("and it says it gave up", Alive.givingUp());
        ok("in words, not silence", has(Alive.LOOP_LINE, "مش هحاول"));

        // ---- a stop long after the last one is a normal start again ----
        Alive.reset();
        Alive.start(t0);
        Alive.stop(t0 + 1000L, "DESTROYED");
        ok("a start hours later is not a loop", Alive.start(t0 + 6 * 60 * 60 * 1000L));
        ok("and the counter is back to zero", Alive.restarts() == 0);

        // ---- the battery sentence points at the phone's own path, and admits when it has none ----
        Dict real = Dict.parse(new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("assets/appdict.tsv")), java.nio.charset.StandardCharsets.UTF_8));
        String coloros = Alive.batterySentence(real, "ColorOS", "إنجوبيا AI", t0);
        ok("the battery sentence says the phone killed it", has(coloros, "التليفون قفل الخدمة"));
        ok("and gives the path for his skin", has(coloros, "البطارية"));
        ok("it never claims the app can fix it", !has(coloros, "هصلح"));

        System.out.println("AliveTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
