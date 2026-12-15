import ai.ingobia.voice.BrainLog;
import ai.ingobia.voice.Deep;
import ai.ingobia.voice.Hand;
import ai.ingobia.voice.LinkStore;
import ai.ingobia.voice.Loop;
import ai.ingobia.voice.SafetyGate;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The whole loop, run against a hand that is a script instead of a phone.
 *
 * <p>This is the point of the split: the loop does not know whether it is on a phone or on a computer, so a fake hand
 * with three screens can exercise everything a device run would - the reading, the choice, the press, the second page,
 * the answer with its sources, and the brain rows written along the way - in a second, and the same script runs
 * against the real hand on the phone.
 */
public class LoopTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static SafetyGate.Node link(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable("", label, "");
        n.cls = "android.view.View; role=link";
        return n;
    }

    static SafetyGate.Node field(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.editable = true;
        n.label = label;
        return n;
    }

    static Hand.Seen seen(String pkg, String title, String text, SafetyGate.Node... nodes) {
        List<SafetyGate.Node> l = new ArrayList<SafetyGate.Node>();
        for (int i = 0; i < nodes.length; i++) l.add(nodes[i]);
        return new Hand.Seen(pkg, title, text, "sig-" + title, l);
    }

    /** A hand that reads a script of screens, and presses by word. */
    static final class Script implements Hand {
        final List<Hand.Seen> screens = new ArrayList<Hand.Seen>();
        int at = 0;
        final List<String> pressed = new ArrayList<String>();
        final List<String> typed = new ArrayList<String>();
        int entered = 0;
        Script add(Hand.Seen s) { screens.add(s); return this; }
        public Seen read() { return at < screens.size() ? screens.get(at) : screens.get(screens.size() - 1); }
        public boolean press(String label) {
            pressed.add(label);
            if (at < screens.size() - 1) at++;
            return true;
        }
        public boolean type(String label, String text) { typed.add(label + "=" + text); return true; }
        public boolean enter() { entered++; return true; }
        public boolean back() { if (at > 0) { at--; return true; } return false; }
        public void settle(long ms) { }
    }

    public static void main(String[] a) throws Exception {
        String chrome = "com.android.chrome";
        File dir = Files.createTempDirectory("loop").toFile();
        LinkStore store = new LinkStore(new File(dir, "links.tsv"));
        BrainLog brain = new BrainLog(new File(dir, "brain.jsonl"));

        // 1. deep: a search page, a result that is about the thing, and an article with a sentence that answers
        Script deep = new Script()
                .add(seen(chrome, "بحث", "نتايج البحث", link("تعلم الآلة"), link("تاريخ مصر")))
                .add(seen(chrome, "تعلم الآلة", "تعلم الآلة هو فرع من فروع الذكاء الاصطناعي يدرس الخوارزميات التي تتعلم من البيانات.",
                        link("الشبكات العصبية")))
                .add(seen(chrome, "الشبكات العصبية", "الشبكات العصبية جزء من تعلم الآلة وتستخدم في الذكاء الاصطناعي."));
        Loop.Result r = Loop.deep(deep, "تعلم الآلة", store, brain, 89, "chain-deep");
        t(r.pages >= 1, "the deep loop reads a page: " + r.pages);
        t(r.claims >= 1, "and gathers a claim: " + r.claims);
        t(r.answer.contains("المصدر"), "the answer names its source: " + r.answer);
        t(deep.pressed.contains("تعلم الآلة"), "it pressed the link that was about the request: " + deep.pressed);
        t(!deep.pressed.contains("تاريخ مصر"), "and not the one that was not");
        t(brain.countChain("chain-deep") >= 1, "and every step is in the brain: " + brain.countChain("chain-deep"));

        // 2. a hand that is not a browser is refused, and says so
        Script notBrowser = new Script().add(seen("com.android.launcher", "الرئيسية", "اللانشر"));
        Loop.Result bad1 = Loop.deep(notBrowser, "تعلم الآلة", store, brain, 89, "chain-x");
        t(bad1.answer.contains("المتصفح مافتحش"), "a screen that is not a browser is refused: " + bad1.answer);

        // 3. fast: the assistant is typed into, and its answer comes back with the assistant named as the source
        Script fast = new Script()
                .add(seen(chrome, "مساعد", "اكتب سؤالك", field("اسأل المساعد")))
                .add(seen(chrome, "مساعد", "تعلم الآلة هو أسلوب لتحليل البيانات وبناء نماذج تتعلم من الأمثلة بدل قواعد ثابتة.",
                        link("ارسال")));
        Loop.Result f = Loop.fast(fast, "اشرحلي يعني إيه تعلم الآلة", brain, 89, "chain-fast");
        t(fast.typed.size() == 1 && fast.typed.get(0).contains("اشرحلي"), "the request is typed into the assistant");
        t(f.claims >= 1, "and its answer is read as a claim: " + f.claims);
        t(f.answer.contains("مساعد بحث"), "with the assistant named as the source: " + f.answer);

        // 3b. a page with no send button: the real assistant page has none, and Enter is the only way to ask.
        // Measured on gemini.google.com, 14 December 23:24.
        final List<String> typedNoButton = new ArrayList<String>();
        final int[] entered = {0};
        Hand noButton = new Hand() {
            public Seen read() {
                List<SafetyGate.Node> ns = new ArrayList<SafetyGate.Node>();
                ns.add(field("اسأل المساعد"));
                return new Hand.Seen(chrome, "مساعد",
                        "تعلم الآلة هو أسلوب لتحليل البيانات وبناء نماذج تتعلم من الأمثلة بدل قواعد ثابتة.", "s", ns);
            }
            public boolean press(String label) { return false; }   // there is no button to press
            public boolean type(String label, String text) { typedNoButton.add(text); return true; }
            public boolean enter() { entered[0]++; return true; }
            public boolean back() { return false; }
            public void settle(long ms) { }
        };
        Loop.Result nb = Loop.fast(noButton, "اشرحلي يعني إيه تعلم الآلة", brain, 89, "chain-nobutton");
        t(typedNoButton.size() == 1, "a page with no send button still gets the question typed: " + typedNoButton.size());
        t(entered[0] >= 1, "and sent with Enter, because there is no button to press: " + entered[0]);
        t(nb.claims >= 1, "and the answer is read as a claim: " + nb.claims);

        // 4. the mode is chosen from the request, and the deep mode hands over when it read nothing
        t(Deep.FAST.equals(Deep.mode("اشرحلي يعني إيه تعلم الآلة")), "an explanation goes to the conversation");
        Script empty = new Script().add(seen(chrome, "صفحة", "مفيش حاجة مفيدة هنا", link("رجوع")));
        Loop.Result hand = Loop.run(empty, "الذكاء الاصطناعي", store, brain, 89, "chain-y");
        t(hand.answer.length() > 0, "a request that found nothing still answers with a sentence: " + hand.answer);

        System.out.println(bad == 0 ? "PASS LoopTest" : "FAIL LoopTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
