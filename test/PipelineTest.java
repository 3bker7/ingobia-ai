import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Gate;

/** The same decision the home screen makes, run off the device. */
public class PipelineTest {
    static int bad = 0;

    static void step(String label, int sessionAtStart, int currentSession, boolean muted, String said, int wantType) {
        boolean accepted = Gate.accepts(sessionAtStart, currentSession, muted, said);
        int got = -1;
        if (accepted) {
            Command c = CommandParser.parse(said);
            got = c.type;
        }
        boolean ok = accepted ? got == wantType : wantType == -1;
        if (!ok) bad++;
        System.out.println((ok ? "OK   " : "BAD  ") + label + " | accepted=" + accepted
                + " command=" + (got < 0 ? "none" : String.valueOf(got)) + " | " + said);
    }

    public static void main(String[] a) {
        step("fresh session call", 3, 3, false, "اتصل على محمود", Command.CALL);
        step("fresh session open", 3, 3, false, "افتح انستجرام", Command.OPEN_APP);
        step("while speaking", 3, 3, true, "اتصل على محمود", -1);
        step("stale session", 2, 3, false, "اتصل على محمود", -1);
        step("no session", -1, 3, false, "اتصل على محمود", -1);
        step("own words", 3, 3, false, "بتكلم محمود", -1);
        step("own words 2", 3, 3, false, "هتتكلم مع محمود؟", -1);
        step("ghost", 3, 3, false, "شكرا للمشاهده", -1);
        step("thin", 3, 3, false, "ا", -1);
        System.out.println(bad == 0 ? "ALL PASS" : (bad + " FAILED"));
    }
}
