import ai.ingobia.voice.RouteRecorder;
import ai.ingobia.voice.RecordSay;
import ai.ingobia.voice.RouteStore;
import ai.ingobia.voice.SectionWalk;

import java.util.ArrayList;
import java.util.List;

/**
 * THE LOOP, CLOSED ON THE SIMULATOR (main, 23 December): record a whole route, save it, read it back, and walk it.
 *
 * <p>This is the test main asked for instead of a report per commit: it proves the recorder and the walker are the same
 * loop and not two halves that meet in a document. Every screen here is a list of labels the simulator supplies.
 */
public final class RecorderLoopTest {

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
        // 1. RECORD: he opens Instagram, presses the stories row, presses Omar's ring
        RouteRecorder rec = new RouteRecorder("الانستجرام", "com.instagram", "status");
        ok(RecordSay.START.indexOf("خلصت") >= 0, "the recording starts with the word that ends it");
        String said1 = rec.pressed(s("الرئيسية", "القصص", "الرسائل"), "القصص");
        ok(said1.equals("سجلت دوسة واحدة: «القصص». كمّل."), "first press: «" + said1 + "»");
        String said2 = rec.pressed(s("القصص", "عمر", "سارة"), "عمر");
        ok(said2.indexOf("التانية") >= 0, "second press: «" + said2 + "»");
        String ask = rec.finishAsk("ستوري");
        ok(ask.equals("سجلت اتنين دوسات في الانستجرام. أحفظهم باسم «ستوري»؟"), "the save question: «" + ask + "»");

        // 2. SAVE and read it back through the store
        SectionWalk.Route route = rec.route();
        ok(route != null && RouteStore.valid(route), "the recorded route is valid");
        List<SectionWalk.Route> store = RouteStore.parse(RouteStore.write(java.util.Collections.singletonList(route), "ستوري"));
        ok(store.size() == 1, "it survives being written and read back");
        SectionWalk.Route back = RouteStore.forSection(store, "com.instagram", "status");
        ok(back != null, "and the walker finds it by app and place");
        ok(RecordSay.saved("ستوري", "الانستجرام").indexOf("افتح ستوري على الانستجرام") >= 0,
                "and the app tells him how to ask for it next time");

        // 3. WALK it: the same screens he recorded on, in the same order
        List<List<String>> screens = new ArrayList<List<String>>();
        screens.add(s("الرئيسية", "القصص", "الرسائل"));
        screens.add(s("القصص", "عمر", "سارة"));
        SectionWalk.Outcome walked = SectionWalk.walk("الانستجرام", back, screens);
        ok(SectionWalk.ARRIVED.equals(walked.state), "the recorded route walks to the place");
        ok(walked.said.length() == 0, "in silence, and then the stop line is what he hears");

        // 4. and it refuses when the app changed under it
        List<List<String>> changed = new ArrayList<List<String>>();
        changed.add(s("الرئيسية", "القصص", "الرسائل"));
        changed.add(s("الرئيسية", "الريلز", "الملف الشخصي"));
        SectionWalk.Outcome stopped = SectionWalk.walk("الانستجرام", back, changed);
        ok(SectionWalk.SHAPE_CHANGED.equals(stopped.state), "a changed screen stops the walk");
        ok(stopped.said.equals("وصلت لشاشة مش زي اللي سجلتها. وقفت."), "and says where it stopped");

        // 5. the three rules that keep a route inside its app and inside his hand
        RouteRecorder r2 = new RouteRecorder("الانستجرام", "com.instagram", "status");
        r2.pressed(s("القصص"), "القصص");
        ok(r2.back().indexOf("شيلت آخر دوسة") >= 0, "back takes the last press off");
        ok(r2.count() == 0, "and the route is empty again");
        String unread = r2.pressed(new ArrayList<String>(), "القصص");
        ok(unread.equals(RecordSay.UNREADABLE) && r2.hasGap(), "an unreadable screen is a gap, not a wall");
        ok(r2.finishAsk("ستوري").indexOf("وخطوة ماعرفتش أسجلها") >= 0, "and the gap is in the save question");
        RouteRecorder r3 = new RouteRecorder("الانستجرام", "com.instagram", "status");
        ok(r3.leftApp("com.whatsapp").equals("خرجت من الانستجرام. أحفظ اللي سجلته؟"),
                "leaving the app stops the recording and asks");

        System.out.println("RecorderLoopTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
