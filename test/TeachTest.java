import ai.ingobia.voice.Teach;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * Teaching by hand: it asks, he presses, it watches, and it never learns on its own.
 *
 * <p>Ahmed's rule: nothing is learned without his press. The states are the rule, so they are tested without a
 * phone: nothing is recorded before «علّمني», nothing is recorded after he stops, and a press that changed nothing
 * is not a step.
 */
public class TeachTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        Teach t0 = new Teach();
        t(t0.state() == Teach.IDLE && !t0.watching(), "a fresh session watches nothing");
        t(!t0.record("A", "الستوري", "B"), "and records nothing before it was asked");

        t0.ask("انستجرام", "الستوري");
        t(t0.state() == Teach.ASKED, "asking puts it in the asked state");
        t(!t0.watching(), "asking does not start watching");
        // the offer does not invite him to press «علّمني» while nothing records the screen (release review, 15 December)
        t(t0.askLine().indexOf("علّمني") < 0, "the offer promises nothing it cannot do: " + t0.askLine());
        t(t0.askLine().indexOf("هجيبهالك قريب") > 0, "and it says what will happen: " + t0.askLine());
        t(!t0.record("A", "الستوري", "B"), "still nothing recorded before his press");

        t(t0.begin(), "his press starts the session");
        t(t0.watching(), "and it watches");
        t(t0.record("A", "الستوري", "B"), "a press that changed the screen is a step");
        t(!t0.record("B", "زيادة", "B"), "a press that changed nothing is not");
        t(!t0.record("", "الستوري", "B"), "a step with no screen is not a step");
        t(t0.size() == 1, "one step kept: " + t0.size());

        t0.finish();
        t(!t0.watching(), "finishing stops the watching");
        t(t0.doneLine().indexOf("خطوة") > 0, "and says how many: " + t0.doneLine());
        t(!t0.record("B", "الرسايل", "C"), "nothing is recorded after it finished");

        Teach t1 = new Teach();
        t1.ask("واتساب", "الشات");
        t1.begin();
        t1.finish();
        t(t1.doneLine().indexOf("ماسجلتش") >= 0, "an empty session says it learned nothing: " + t1.doneLine());

        Teach t2 = new Teach();
        t2.ask("فيسبوك", "البوست");
        t2.begin();
        t2.stop();
        t(!t2.watching(), "stopping ends the watching");
        t(!t2.record("A", "البوست", "B"), "and keeps nothing after it");

        Teach t3 = new Teach();
        t(!t3.begin(), "a session that was never asked cannot begin");
        // the wiring: the offer is made where a place is asked for, and the only way in is his word
        String svc = "";
        try { svc = new String(Files.readAllBytes(new File("src/ai/ingobia/voice/ListeningService.java").toPath()),
                Charset.forName("UTF-8")); } catch (Throwable ignored) { }
        // 16 December: the offer is gone until real learning exists - a button that promises teaching and cannot
        // deliver is exactly what Ahmed asked to remove
        t(svc.indexOf("teach.ask(inside.app") < 0, "no «علّمني» offer is made");
        // 16 December: the press no longer opens a session that records nothing. What must hold is that the word
        // is recognised only after the app asked, and that the press is answered with the truth rather than with a
        // session that promises work.
        t(svc.indexOf("isTeachWord(said)") > 0, "his word is recognised");
        t(svc.indexOf("لسه مش بعرف أتعلم الشاشات") > 0, "and the press is answered with the truth");
        t(svc.indexOf("Teach.ASKED && isTeachWord") > 0, "the word only counts after the app asked");
        System.out.println(bad == 0 ? "TEACH: PASS" : "TEACH: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
