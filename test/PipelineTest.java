import ai.ingobia.voice.Ask;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Gate;
import ai.ingobia.voice.Pick;
import ai.ingobia.voice.Resume;

/** The same decisions the app makes, run off the device. */
public class PipelineTest {
    static int bad = 0;

    static void ok(boolean cond, String label) {
        if (!cond) bad++;
        System.out.println((cond ? "OK   " : "BAD  ") + label);
    }

    static void step(String label, int sessionAtStart, int currentSession, boolean muted, String said, int wantType) {
        boolean accepted = Gate.accepts(sessionAtStart, currentSession, muted, said);
        int got = -1;
        if (accepted) {
            Command c = CommandParser.parse(said);
            got = c.type;
        }
        boolean good = accepted ? got == wantType : wantType == -1;
        if (!good) bad++;
        System.out.println((good ? "OK   " : "BAD  ") + label + " | accepted=" + accepted
                + " command=" + (got < 0 ? "none" : String.valueOf(got)) + " | " + said);
    }

    static void pick(String label, int best, int second, boolean want) {
        boolean got = Pick.needsChoice(best, second);
        if (got != want) bad++;
        System.out.println((got == want ? "OK   " : "BAD  ") + "pick " + label + " (" + best + "/" + second + ")=" + got);
    }

    static void range(String header, long want) {
        long got = Resume.total(header);
        if (got != want) bad++;
        System.out.println((got == want ? "OK   " : "BAD  ") + "range(" + header + ")=" + got);
    }

    public static void main(String[] a) {
        System.out.println("--- the gate");
        step("fresh session call", 3, 3, false, "اتصل على محمود", Command.CALL);
        step("fresh session open", 3, 3, false, "افتح انستجرام", Command.OPEN_APP);
        step("while speaking", 3, 3, true, "اتصل على محمود", -1);
        step("stale session", 2, 3, false, "اتصل على محمود", -1);
        step("no session", -1, 3, false, "اتصل على محمود", -1);
        step("own words", 3, 3, false, "هتتكلم مع محمود؟", -1);
        step("own words 2", 3, 3, false, "مش قادر أفتح واتساب", -1);
        step("ghost", 3, 3, false, "شكرا للمشاهده", -1);
        step("thin", 3, 3, false, "ا", -1);
        // what the engine really returns: a leading space and a full stop, and it must still work
        step("engine output with punctuation", 3, 3, false, " اتصل على محمود.", Command.CALL);
        step("engine output, no alef", 3, 3, false, "إفتح واتساب", Command.OPEN_APP);
        // a common word in the middle of a real command must not cost the command
        step("common word + command", 3, 3, false, "خلصت الشغل، اتصل على محمود", Command.CALL);
        step("common word 2 + command", 3, 3, false, "أنا بتكلم في التليفون، افتح الواتساب", Command.OPEN_APP);

        ok(Gate.check(3, 3, false, "اتصل على محمود") == Gate.OK, "gate: a real command passes");
        ok(Gate.check(2, 3, false, "اتصل على محمود") == Gate.STALE, "gate: an old session is refused, with a reason");
        ok(Gate.check(3, 3, true, "اتصل على محمود") == Gate.MUTED, "gate: while speaking is refused, with a reason");
        ok(Gate.check(3, 3, false, "شكرا للمشاهده") == Gate.GHOST, "gate: an invented line is refused, with a reason");
        ok(Gate.check(3, 3, false, "هتتكلم مع محمود") == Gate.OWN_WORDS, "gate: our own sentence is refused, with a reason");
        ok(Gate.check(3, 3, false, "ا") == Gate.THIN, "gate: too short is refused, with a reason");
        ok(Gate.reason(Gate.STALE).length() > 0 && Gate.reason(Gate.MUTED).length() > 0, "gate: every reason has words");

        System.out.println("--- one confirmed person or a question");
        pick("exact only", 100, 0, false);
        pick("two with the same name", 100, 100, true);
        pick("exact beats a close second", 100, 62, false);
        pick("exact vs word match", 100, 92, true);
        pick("one whole word of the name", 92, 0, false);
        pick("one prefix and nobody else", 85, 0, true);
        pick("contains only", 70, 0, true);
        pick("fuzzy only", 58, 0, true);
        pick("nothing", 40, 0, true);
        pick("prefix vs prefix", 85, 85, true);

        System.out.println("--- the file on the server");
        range("bytes 100-32152672/32152673", 32152673L);
        range("bytes 0-9/100", 100L);
        range("bytes 100-999/*", -1L);
        range(null, -1L);
        range("garbage", -1L);
        ok(Resume.sameFile(-1, 32152673L), "unknown total is not a mismatch");
        ok(Resume.sameFile(32152673L, 32152673L), "same total");
        ok(!Resume.sameFile(30000000L, 32152673L), "different total restarts");
        ok(Resume.totalForProgress(-1, 0, 32152673L) == 32152673L, "no length header: total is the known size");
        ok(Resume.totalForProgress(-1, 5000, 32152673L) == 32152673L, "no length header, half done: total is the known size");

        // --- a connection that drops in the middle continues from the last byte, and a dead one does not
        ok(Resume.MAX_TRIES == 3, "one press gets three tries");
        ok(Resume.retry(0, 5_000_000L, false), "a try that moved the file is continued");
        ok(Resume.retry(1, 1L, false), "and so is the second");
        ok(!Resume.retry(2, 5_000_000L, false), "the third try is the last");
        ok(!Resume.retry(0, 0L, false),
                "a try that arrived nothing is not continued: the network is down, not slow");
        ok(!Resume.retry(0, 5_000_000L, true), "stopping on purpose never continues");
        ok(Resume.totalForProgress(100, 20, 32152673L) == 120L, "length header wins");

        System.out.println("--- a permission answer only runs its own command");
        Command c = new Command();
        c.type = Command.CALL;
        c.target = "محمود";
        Ask.clear();
        Ask.put(c, "sink-A", 51);
        ok(Ask.take(52) == null, "an answer for another request runs nothing");
        ok(Ask.waiting(), "the real request is still waiting after a foreign answer");
        Ask.Req got = Ask.take(51);
        ok(got != null && got.cmd == c, "its own answer runs the command");
        ok(Ask.take(51) == null, "one answer only");
        Ask.put(c, "sink-A", 51);
        Ask.putAt(c, "sink-B", 52, System.currentTimeMillis());
        ok(Ask.take(51) == null, "a newer request replaced the old one");
        ok(Ask.take(52) != null, "the newer request answers");
        Ask.putAt(c, "sink-A", 51, System.currentTimeMillis() - Ask.TTL_MS - 1);
        ok(Ask.take(51) == null, "an answer that comes too late runs nothing");
        ok(Ask.lastExpired(), "a late answer is known to be late, so it can be said out loud");
        Ask.put(c, "sink-A", 51);
        ok(Ask.take(51) != null && !Ask.lastExpired(), "a fresh answer is not called late");
        Ask.clear();
        ok(Ask.take(51) == null, "nothing waiting runs nothing");

        System.out.println(bad == 0 ? "ALL PASS" : (bad + " FAILED"));
        if (bad != 0) System.exit(1);
    }
}
