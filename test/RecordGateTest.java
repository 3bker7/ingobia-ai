import ai.ingobia.voice.RecordGate;
import ai.ingobia.voice.RecordSay;

import java.util.ArrayList;
import java.util.List;

/**
 * The recorder's door (main, 23 December): open only while recording, closed on failure, capped, and it never touches
 * anything that is not a recording.
 */
public final class RecordGateTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    private static List<String> s(String... l) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < l.length; i++) out.add(l[i]);
        return out;
    }

    public static void main(String[] a) throws Exception {
        RecordGate.clearForTest();
        // 1. nothing is recorded when nothing is being recorded: every other path is untouched
        ok(!RecordGate.recording(), "the door is shut by default");
        ok(RecordGate.observe("com.instagram", s("القصص"), "القصص").equals(""),
                "and an event with no recording says nothing at all");

        // 2. open: a press with a readable screen becomes a step
        RecordGate.start("الانستجرام", "com.instagram", "status");
        ok(RecordGate.recording(), "recording opens the door");
        String one = RecordGate.observe("com.instagram", s("الرئيسية", "القصص"), "القصص");
        ok(one.indexOf("سجلت دوسة واحدة") >= 0, "a press becomes a step: «" + one + "»");
        ok(RecordGate.steps() == 1, "and it is counted");

        // 3. failure closed: a screen that cannot be read records nothing
        String bad = RecordGate.observe("com.instagram", new ArrayList<String>(), "القصص");
        ok(bad.equals(RecordSay.UNREADABLE), "an unreadable screen is a gap, not a step");
        ok(RecordGate.steps() == 1, "and no step was added for it");

        // 4. leaving the app stops the recording
        String left = RecordGate.observe("com.whatsapp", s("المحادثات"), "المحادثات");
        ok(left.indexOf("خرجت من الانستجرام") >= 0, "a press in another app stops the recording");
        ok(!RecordGate.recording(), "and the door shuts");

        // 5. the cap: it stops and says so
        RecordGate.start("الانستجرام", "com.instagram", "status");
        String last = "";
        for (int i = 0; i < RecordGate.MAX_STEPS + 2; i++) {
            String line = RecordGate.observe("com.instagram", s("شاشة"), "دوسة" + i);
            if (line.length() > 0) last = line;      // the door shuts after the cap, and later events say nothing
        }
        ok(last.equals(RecordSay.cap()), "at the cap it stops and says so: «" + last + "»");
        ok(!RecordGate.recording(), "and the door shuts");

        // 6. labels: a long screen cannot flood the shape, and repeats are dropped
        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 30; i++) many.add("كلمة" + i);
        many.add("كلمة0");
        ok(RecordGate.labels(many).size() <= 12, "a screen's labels are capped");

        System.out.println("RecordGateTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
