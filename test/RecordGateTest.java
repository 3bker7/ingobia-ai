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

        // 2. the recording itself: a press with a readable screen becomes a step. Since 441 the door is shut at the
        // gate (the recorder sleeps until the map has been tried), so the recorder's own logic is exercised here
        // directly - the behaviour is still tested, it is the DOOR that is closed, and that is tested above.
        ai.ingobia.voice.RouteRecorder rec = new ai.ingobia.voice.RouteRecorder("الانستجرام", "com.instagram", "status");
        String one = rec.pressed(s("الرئيسية", "القصص"), "القصص");
        ok(one.indexOf("سجلت دوسة واحدة") >= 0, "a press becomes a step: «" + one + "»");
        ok(rec.count() == 1, "and it is counted");

        // 3. failure closed: a screen that cannot be read records nothing
        String bad = rec.pressed(new ArrayList<String>(), "القصص");
        ok(bad.equals(RecordSay.UNREADABLE), "an unreadable screen is a gap, not a step");
        ok(rec.count() == 1, "and no step was added for it");

        // 4. leaving the app stops the recording
        String left = rec.leftApp("واتساب");
        ok(left.indexOf("خرجت من الانستجرام") >= 0, "a press in another app stops the recording");
        ok(rec.stopped(), "and the recording stops");

        // 5. the cap: it stops and says so
        ai.ingobia.voice.RouteRecorder capped = new ai.ingobia.voice.RouteRecorder("الانستجرام", "com.instagram", "status");
        String atCap = "";
        for (int i = 0; i < RecordGate.MAX_STEPS + 2; i++) {
            String line = capped.pressed(s("شاشة"), "دوسة" + i);
            if (RecordSay.cap().equals(line)) atCap = line;   // the cap says itself once, then the door is shut
        }
        ok(RecordSay.cap().equals(atCap), "at the cap it stops and says so: «" + atCap + "»");
        ok(capped.stopped(), "and the recording stops");
        ok(capped.count() == RecordGate.MAX_STEPS, "with exactly the cap's steps kept: " + capped.count());

        // 6. labels: a long screen cannot flood the shape, and repeats are dropped
        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 30; i++) many.add("كلمة" + i);
        many.add("كلمة0");
        ok(RecordGate.labels(many).size() <= 12, "a screen's labels are capped");

        // --- the recorder sleeps in this release (main, 23 December): the flag is false, and even a start leaves
        // nothing recording, so a press inside an app cannot become a step while the map is still untried
        ok(!RecordGate.RECORDER_ENABLED, "the recorder is asleep in this release");
        RecordGate.clearForTest();
        RecordGate.start("الانستجرام", "com.instagram.android", "ستوري");
        ok(!RecordGate.recording(), "starting it while asleep leaves nothing recording");
        ok(RecordGate.observe("com.instagram.android",
                java.util.Arrays.asList("القصص", "عمر"), "القصص").length() == 0,
                "and a press inside an app records nothing");
        RecordGate.clearForTest();

        System.out.println("RecordGateTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
