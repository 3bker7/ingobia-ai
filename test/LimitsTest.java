import ai.ingobia.voice.BrainLog;
import ai.ingobia.voice.Hand;
import ai.ingobia.voice.Limits;
import ai.ingobia.voice.LinkStore;
import ai.ingobia.voice.Loop;
import ai.ingobia.voice.SafetyGate;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The ceilings on the walk: no page and no walk may leave the screen standing still.
 *
 * <p>His rule, 15 December: the worst thing that can happen on his phone is a screen that never comes back - no
 * report, no reason. So the walk must stop itself and say how many seconds it waited and on which page. These hold it
 * to that on a hand that is deliberately slow, and on a hand that stops answering altogether.
 */
public class LimitsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static SafetyGate.Node link(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable("", label, "");
        n.cls = "a; role=link";
        return n;
    }

    static Hand.Seen seen(String title, String text, SafetyGate.Node... nodes) {
        List<SafetyGate.Node> l = new ArrayList<SafetyGate.Node>();
        for (int i = 0; i < nodes.length; i++) l.add(nodes[i]);
        return new Hand.Seen("com.android.chrome", title, text, "sig-" + title, l);
    }

    /** A hand that takes its time, and can be told to stop answering after a while. */
    static final class Slow implements Hand {
        final List<Hand.Seen> screens = new ArrayList<Hand.Seen>();
        int at = 0;
        final long readMs;
        int readsLeft = 1000;
        Slow(long readMs) { this.readMs = readMs; }
        Slow add(Hand.Seen s) { screens.add(s); return this; }
        public Seen read() {
            if (readMs > 0) { try { Thread.sleep(readMs); } catch (InterruptedException e) { } }
            if (readsLeft-- <= 0) return null;
            return screens.get(Math.min(at, screens.size() - 1));
        }
        public boolean press(String label) {
            for (int i = 0; i < screens.size(); i++) {
                if (screens.get(i).title.contains(label)) { at = i; return true; }
            }
            return false;
        }
        public boolean type(String label, String text) { return true; }
        public boolean enter() { return true; }
        public boolean back() { if (at > 0) { at--; return true; } return false; }
        public void settle(long ms) { }
    }

    static Slow chain(long readMs) {
        return new Slow(readMs)
                .add(seen("الذكاء الاصطناعي", "الذكاء الاصطناعي فرع من علوم الحاسب.",
                        link("الذكاء الاصطناعي العام")))
                .add(seen("الذكاء الاصطناعي العام", "النظام العام بيفهم أي مهمة زي الإنسان.",
                        link("سلامة الذكاء الاصطناعي")))
                .add(seen("سلامة الذكاء الاصطناعي", "السلامة معناها إن النظام مايضرش حد.",
                        link("أخلاقيات الذكاء الاصطناعي")))
                .add(seen("أخلاقيات الذكاء الاصطناعي", "الأخلاقيات بتحدد الصح والغلط في القرار.",
                        link("تنظيم الذكاء الاصطناعي")))
                .add(seen("تنظيم الذكاء الاصطناعي", "التنظيم قواعد بتكتبها الدول للشركات."));
    }

    static String steps(Loop.Result r) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r.steps.size(); i++) sb.append(r.steps.get(i)).append(" | ");
        return sb.toString();
    }

    public static void main(String[] a) throws Exception {
        t(Limits.seconds(0) == 0 && Limits.seconds(12500) == 13 && Limits.seconds(-5) == 0,
                "seconds are whole and never negative: " + Limits.seconds(12500));

        File dir = Files.createTempDirectory("limits").toFile();
        LinkStore store = new LinkStore(new File(dir, "links.tsv"));
        BrainLog brain = new BrainLog(new File(dir, "brain.jsonl"));

        // a page that takes longer than one page is allowed: it is dropped and named, and the walk does not go on
        // waiting on it - the ceiling is one page, so the whole run is short
        Slow slowPage = chain(150);
        long started = System.currentTimeMillis();
        Loop.Result r = Loop.walk(slowPage, "الذكاء الاصطناعي", store, brain, 89, "lim-page", 5, null,
                new Limits(100, 60000));
        long took = System.currentTimeMillis() - started;
        t(r.pages <= 2, "a page past its ceiling is not counted as a page read: pages=" + r.pages);
        t(steps(r).contains("ثانية"), "and the stop says how many seconds it waited: " + steps(r));
        t(took < 20000, "the run itself is bounded: " + took + " ms");

        // the whole walk has its own ceiling, separate from one page
        Slow slowWalk = chain(0);
        Loop.Result w = Loop.walk(slowWalk, "الذكاء الاصطناعي", store, brain, 89, "lim-walk", 5, null,
                new Limits(60000, 1));
        t(w.pages < 5, "a walk past its ceiling does not read all five: pages=" + w.pages);
        t(steps(w).contains("الوقت المسموح للجولة خلص"),
                "and says the walk's own time ran out: " + steps(w));

        // a hand that stops answering is a named dead end, never a wait
        Slow mute = chain(0);
        mute.readsLeft = 2;
        Loop.Result m = Loop.walk(mute, "الذكاء الاصطناعي", store, brain, 89, "lim-mute", 5, null,
                new Limits(5000, 60000));
        t(m.pages >= 1, "a hand that stops answering still comes back with a report: pages=" + m.pages);
        t(steps(m).contains("مارجعتش تتقرا") || steps(m).contains("مافيش صفحة تتقرا") || steps(m).contains("وقفت بعد"),
                "and names why it stopped: " + steps(m));

        // with the real ceilings a healthy walk is untouched
        Slow fine = chain(0);
        Loop.Result f = Loop.walk(fine, "الذكاء الاصطناعي", store, brain, 89, "lim-fine", 5);
        t(f.pages == 5, "the ceilings do not touch a walk that is already fast: pages=" + f.pages);

        System.out.println(bad == 0 ? "PASS LimitsTest" : "FAIL LimitsTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
