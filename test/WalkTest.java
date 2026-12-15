import ai.ingobia.voice.BrainLog;
import ai.ingobia.voice.Hand;
import ai.ingobia.voice.LinkStore;
import ai.ingobia.voice.Loop;
import ai.ingobia.voice.SafetyGate;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Level one of his ladder, on a script instead of a browser: five pages in a row, moving forward each time.
 *
 * <p>What the walk must do, and what this holds it to: never stand still on the same page, never go back to a page it
 * already read, stop honestly when the page in front has no way forward, and say the path in words he can check. The
 * computer run found both defects this test now covers - the ping-pong between two pages that link to each other, and
 * the self-link with the extra «ال» that made it press the page it was already on.
 */
public class WalkTest {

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

    static final class Script implements Hand {
        final List<Hand.Seen> screens = new ArrayList<Hand.Seen>();
        int at = 0;
        final List<String> pressed = new ArrayList<String>();
        final java.util.Map<String, Integer> jump = new java.util.HashMap<String, Integer>();
        Script add(Hand.Seen s) { screens.add(s); return this; }
        public Seen read() { return screens.get(Math.min(at, screens.size() - 1)); }
        public boolean press(String label) {
            pressed.add(label);
            if (jump.containsKey(label)) { at = jump.get(label); return true; }
            for (int i = 0; i < screens.size(); i++) {
                if (screens.get(i).title.equals(label) || screens.get(i).title.contains(label)) {
                    at = i;
                    return true;
                }
            }
            return false;
        }
        public boolean type(String label, String text) { return true; }
        public boolean enter() { return true; }
        public boolean back() { if (at > 0) { at--; return true; } return false; }
        public void settle(long ms) { }
    }

    public static void main(String[] a) throws Exception {
        File dir = Files.createTempDirectory("walk").toFile();
        LinkStore store = new LinkStore(new File(dir, "links.tsv"));
        BrainLog brain = new BrainLog(new File(dir, "brain.jsonl"));

        // a real chain: each page offers the next one and the one before it
        Script chain = new Script()
                .add(seen("ذكاء اصطناعي", "الذكاء الاصطناعي فرع من علوم الحاسب يدرس الآلات الذكية.",
                        link("ذكاء اصطناعي عام"), link("ذكاء اصطناعي رمزي")))
                .add(seen("ذكاء اصطناعي عام", "الذكاء الاصطناعي العام هو نظام يفهم أي مهمة زي الإنسان.",
                        link("سلامة الذكاء الاصطناعي"), link("ذكاء اصطناعي")))
                .add(seen("سلامة الذكاء الاصطناعي", "سلامة الذكاء الاصطناعي معناها إن النظام مايضرش حد.",
                        link("أخلاقيات الذكاء الاصطناعي"), link("ذكاء اصطناعي عام")))
                .add(seen("أخلاقيات الذكاء الاصطناعي", "أخلاقيات الذكاء الاصطناعي بتحدد الصح والغلط في القرار.",
                        link("تنظيم الذكاء الاصطناعي"), link("سلامة الذكاء الاصطناعي")))
                .add(seen("تنظيم الذكاء الاصطناعي", "تنظيم الذكاء الاصطناعي قواعد بتكتبها الدول للشركات.",
                        link("أخلاقيات الذكاء الاصطناعي")));
        Loop.Result r = Loop.walk(chain, "الذكاء الاصطناعي", store, brain, 89, "walk-chain", 5);
        t(r.pages == 5, "it reads five pages in a row: " + r.pages);
        t(r.answer.contains("تنظيم الذكاء الاصطناعي"), "and the path it says ends where it ended: " + r.answer);
        t(brain.countChain("walk-chain") >= 5, "every step is in the brain: " + brain.countChain("walk-chain"));

        // the way back is not the way forward: two pages that link to each other must not become a loop
        Script pingpong = new Script()
                .add(seen("ذكاء اصطناعي", "الذكاء الاصطناعي كلام في الصفحة الأولى.", link("ذكاء اصطناعي رمزي")))
                .add(seen("ذكاء اصطناعي رمزي", "الذكاء الاصطناعي الرمزي بيمثل المعرفة برموز.", link("ذكاء اصطناعي")));
        Loop.Result p = Loop.walk(pingpong, "الذكاء الاصطناعي", store, brain, 89, "walk-ping", 5);
        t(p.pages == 2, "two pages that link to each other stop at two, not five: " + p.pages);

        // a shelf is not a page about the subject: a portal link is not a step forward
        Script shelf = new Script()
                .add(seen("ذكاء اصطناعي", "الذكاء الاصطناعي كلام في الصفحة.", link("بوابة:الذكاء الاصطناعي")))
                .add(seen("بوابة:الذكاء الاصطناعي", "بوابة الذكاء الاصطناعي فيها لينكات كتير.", link("ذكاء اصطناعي")));
        Loop.Result sh = Loop.walk(shelf, "الذكاء الاصطناعي", store, brain, 89, "walk-shelf", 5);
        t(sh.pages == 1, "a portal is not a step forward: pages=" + sh.pages);
        t(!shelf.pressed.contains("بوابة:الذكاء الاصطناعي"), "and it never pressed the portal: " + shelf.pressed);

        // a page with nothing forward stops and says how far it got
        Script dead = new Script().add(seen("ذكاء اصطناعي", "الذكاء الاصطناعي صفحة لوحدها مفيش منها حتة.", link("رجوع")));
        Loop.Result d = Loop.walk(dead, "الذكاء الاصطناعي", store, brain, 89, "walk-dead", 5);
        t(d.pages == 1, "a dead end reads one page: " + d.pages);
        t(d.answer.startsWith("قريت " + ai.ingobia.voice.Pages.count(1)), "and says so plainly: " + d.answer);

        // a download is a dead end, not the end of the walk: «تحميل الحلقة» opens a file, and a file is not a page.
        // His decision, 15 December: go back to the results and open another source instead of stopping.
        Script download = new Script()
                .add(seen("ذكاء اصطناعي", "الذكاء الاصطناعي نتايج البحث.",
                        link("مقالة أولى"), link("مقالة تانية")))
                .add(seen("", "", link("تحميل")))
                .add(seen("مقالة تانية", "الذكاء الاصطناعي في المقالة التانية كلام أوضح.", link("ذكاء اصطناعي")));
        download.jump.put("مقالة أولى", 1);
        Loop.Result dl = Loop.walk(download, "الذكاء الاصطناعي", store, brain, 89, "walk-download", 5);
        t(download.pressed.contains("مقالة أولى"), "it opened the source that turned out to be a download: " + download.pressed);
        t(download.pressed.contains("مقالة تانية"), "and opened another source instead of stopping: " + download.pressed);
        t(!dl.answer.contains("ماعرفتش أقرا") && !dl.answer.contains("فوقفت"),
                "it did not give up on the page that opened nothing: " + dl.answer);
        t(dl.pages == 2, "the page that opened nothing was not counted as a page: pages=" + dl.pages);

        // the same word on the same page is not pressed twice in one run, even with no DeadEnds store: measured
        // 15 December on Youm7, where the walk pressed «رياضة», landed on the page it had read, went back and pressed
        // it again until the clock ran out
        Script again = new Script()
                .add(seen("ذكاء اصطناعي", "الذكاء الاصطناعي نتايج البحث.", link("رياضة")))
                .add(seen("أخبار الرياضة", "أخبار الرياضة كل نتايج الماتشات والتحليلات.", link("ذكاء اصطناعي")));
        Loop.Result ag = Loop.walk(again, "الذكاء الاصطناعي", store, brain, 89, "walk-again", 5);
        t(again.pressed.size() <= 2, "the same word is not pressed over and over: " + again.pressed);
        t(ag.pages == 2, "and it keeps what it read: pages=" + ag.pages);

        System.out.println(bad == 0 ? "PASS WalkTest" : "FAIL WalkTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
