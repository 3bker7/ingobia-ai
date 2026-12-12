import ai.ingobia.voice.KnowledgeBase;
import ai.ingobia.voice.KnowledgeBase.Entry;
import ai.ingobia.voice.KnowledgeBase.Evidence;

import java.util.ArrayList;
import java.util.List;

/** An entry is used only when its evidence is bound; everything else is "I do not know". */
public class KnowledgeBaseTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Evidence ev(String source) {
        return new Evidence(source, "2026-12-01", "5.41", "tap:send", "the send button sits bottom right");
    }

    static List<Evidence> one(Evidence e) {
        List<Evidence> l = new ArrayList<Evidence>();
        l.add(e);
        return l;
    }

    public static void main(String[] a) {
        Entry good = new Entry("kb-1", "com.whatsapp", 0.9, one(ev(KnowledgeBase.RECORDING)));
        ok("a bound entry is usable", KnowledgeBase.usable(good));
        ok("and hands out its value", "com.whatsapp".equals(KnowledgeBase.value(good)));

        ok("no evidence is not knowledge",
                !KnowledgeBase.usable(new Entry("kb-2", "x", 0.9, new ArrayList<Evidence>())));
        ok("no evidence gives no value",
                KnowledgeBase.value(new Entry("kb-2", "x", 0.9, null)) == null);

        ok("evidence missing its signature is not bound",
                !KnowledgeBase.usable(new Entry("kb-3", "x", 0.9,
                        one(new Evidence(KnowledgeBase.RUN, "2026-12-01", "5.41", "", "saw it")))));
        ok("evidence with an unknown source is refused",
                !KnowledgeBase.usable(new Entry("kb-4", "x", 0.9, one(ev("my_guess")))));
        ok("a model-only entry is never usable",
                !KnowledgeBase.usable(new Entry("kb-5", "x", 0.9, one(ev(KnowledgeBase.MODEL)))));
        List<Evidence> both = new ArrayList<Evidence>();
        both.add(ev(KnowledgeBase.MODEL));
        both.add(ev(KnowledgeBase.RUN));
        ok("a model record beside a real one is fine",
                KnowledgeBase.usable(new Entry("kb-6", "x", 0.9, both)));
        ok("an entry with no id cannot be traced",
                !KnowledgeBase.usable(new Entry("", "x", 0.9, one(ev(KnowledgeBase.RUN)))));
        ok("zero confidence is not believed",
                !KnowledgeBase.usable(new Entry("kb-7", "x", 0.0, one(ev(KnowledgeBase.RUN)))));
        ok("a null entry is not usable", !KnowledgeBase.usable(null));

        ok("the reason names what is missing",
                KnowledgeBase.why(new Entry("kb-8", "x", 0.9, new ArrayList<Evidence>())).indexOf("evidence") >= 0);
        ok("the decision line says used or not",
                KnowledgeBase.line(good).indexOf("used") >= 0
                        && KnowledgeBase.line(new Entry("kb-9", "x", 0.9, null)).indexOf("not used") >= 0);

        System.out.println("KnowledgeBaseTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
