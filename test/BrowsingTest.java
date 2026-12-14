import ai.ingobia.voice.Browsing;
import ai.ingobia.voice.LinkStore;
import ai.ingobia.voice.SafetyGate;
import ai.ingobia.voice.StepProof;
import ai.ingobia.voice.Walker;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One turn of browsing: learn from the page in front, choose with what the store holds, and confirm only what worked.
 */
public class BrowsingTest {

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

    public static void main(String[] a) throws Exception {
        String chrome = "com.android.chrome";
        File dir = Files.createTempDirectory("browsing").toFile();
        LinkStore store = new LinkStore(new File(dir, "links.tsv"));

        List<SafetyGate.Node> page = new ArrayList<SafetyGate.Node>();
        page.add(link("تعلم الآلة"));
        page.add(link("الشبكات العصبية"));

        // first page: it teaches, and one sighting is not enough to choose
        Browsing.Turn t1 = Browsing.step("الذكاء الاصطناعي", Arrays.asList("تعلم الآلة"),
                "الذكاء الاصطناعي فرع من علوم الحاسب وفيه تعلم الآلة", page,
                "اقرا عن الذكاء الاصطناعي", chrome, store);
        t(t1.learned, "the page in front is learned from before anything is chosen");
        t(!t1.step.go, "one page is not enough to choose: " + t1.said);

        // a second page: now it may choose, and the reason carries the count
        // the second page is a different page, so the link «تعلم الآلة» is a way forward and not a self-link.
        // The first version of this test titled it «تعلم الآلة», which made the wanted link the page's own title -
        // and the self-link filter, added after the replay, rightly dropped it. The test was wrong, not the filter.
        Browsing.Turn t2 = Browsing.step("الشبكات العصبية", Arrays.asList("الذكاء الاصطناعي"),
                "تعلم الآلة جزء من الذكاء الاصطناعي ويستخدم البيانات", page,
                "اقرا عن الذكاء الاصطناعي", chrome, store);
        t(t2.step.go, "two pages make it heavy enough: " + t2.said);
        t(t2.step.step != null && t2.step.step.plan.element.equals("تعلم الآلة"),
                "and the chosen link shares no word with the request: "
                        + (t2.step.step == null ? "?" : t2.step.step.plan.element));
        t(t2.step.step != null && t2.step.step.plan.why.contains("2"),
                "the reason carries the count: " + (t2.step.step == null ? "?" : t2.step.step.plan.why));

        // nothing is confirmed by wanting it: only a proved step confirms
        t(!Browsing.record(store, "اقرا عن الذكاء الاصطناعي", "تعلم الآلة", StepProof.UNSURE, true),
                "an unproved step confirms nothing");
        t(!Browsing.record(store, "اقرا عن الذكاء الاصطناعي", "تعلم الآلة", StepProof.NOTHING, true),
                "and neither does a step that did nothing");
        t(!Browsing.record(store, "اقرا عن الذكاء الاصطناعي", "تعلم الآلة", StepProof.PROVED, false),
                "and a proved step on the emulator confirms nothing either - its screens are not his screens");
        t(store.links().confirmedCount("الذكاء الاصطناعي", "تعلم الآلة") == 0, "so nothing is confirmed yet");
        t(Browsing.record(store, "اقرا عن الذكاء الاصطناعي", "تعلم الآلة", StepProof.PROVED, true),
                "only a proved step on his own phone confirms the relation it was chosen on");
        t(store.links().confirmedCount("الذكاء الاصطناعي", "تعلم الآلة") == 1, "and it is on the record");

        // no store: it still chooses on words, and says nothing about learning
        Browsing.Turn t3 = Browsing.step("", null, "", page, "تعلم الآلة", chrome, null);
        t(!t3.learned, "with no store, nothing is learned");
        t(t3.step.go, "and it still moves on the words the page shares with the request");

        // what a run is worth: a loop that runs and learns nothing is not a success
        LinkStore cold2 = new LinkStore(new File(dir, "cold.tsv"));
        t(Browsing.verdict(cold2, null, 0, "").contains("مش نجاح"),
                "a run that learned nothing says so: " + Browsing.verdict(cold2, null, 0, ""));
        t(Browsing.verdict(store, "تعلم الآلة", 2, "").contains("2"),
                "a choice is reported with the count behind it: " + Browsing.verdict(store, "تعلم الآلة", 2, ""));
        t(Browsing.verdict(store, "تعلم الآلة", 1, "").contains("قليل"),
                "one sighting is reported as too little, not as a decision");
        t(Browsing.verdict(store, null, 0, "مفيش حاجة على الشاشة بتودّي لـ«الفيزياء»")
                        .equals("مفيش حاجة على الشاشة بتودّي لـ«الفيزياء»"),
                "a stop is reported in its own words");

        System.out.println(bad == 0 ? "PASS BrowsingTest" : "FAIL BrowsingTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
