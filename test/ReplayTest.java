import ai.ingobia.voice.Browsing;
import ai.ingobia.voice.LinkStore;
import ai.ingobia.voice.SafetyGate;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The chooser on real pages, replayed from a captured page.
 *
 * <p>Two Arabic Wikipedia articles were captured once - title, headings, body text and the page's own sixty link
 * labels, in page order - and this runs the decision over them with no browser, no emulator and no network. What it
 * answers is: on a real page's contents, what does it choose, and on what count.
 *
 * <p>What this is NOT, and the wording matters: a replay result is «قرار على صفحة حقيقية اتسجلت». It is never
 * «اشتغل على المتصفح» - only a run on a device can say that - and it can never confirm a relation, because
 * confirming belongs to a step that worked on his phone.
 *
 * <p>The captured tree is the page's own links and text, not Android's accessibility tree: the labels and their
 * order are the page's, the roles are what a browser page gives a link.
 */
public class ReplayTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String title = "";
    static final List<String> heads = new ArrayList<String>();
    static String body = "";
    static final List<String> links = new ArrayList<String>();

    static void load(String path) throws Exception {
        title = ""; heads.clear(); body = ""; links.clear();
        for (String line : Files.readAllLines(new File(path).toPath(), StandardCharsets.UTF_8)) {
            if (line.startsWith("T\t")) title = line.substring(2);
            else if (line.startsWith("H\t")) heads.add(line.substring(2));
            else if (line.startsWith("B\t")) body = line.substring(2);
            else if (line.startsWith("L\t")) links.add(line.substring(2));
        }
    }

    static List<SafetyGate.Node> nodes() {
        List<SafetyGate.Node> out = new ArrayList<SafetyGate.Node>();
        for (int i = 0; i < links.size(); i++) {
            SafetyGate.Node n = new SafetyGate.Node();
            n.clickable("", links.get(i), "");
            n.cls = "android.view.View; role=link";
            out.add(n);
        }
        return out;
    }

    static Browsing.Turn step(String goal, LinkStore store) {
        return Browsing.step(title, heads, body, nodes(), goal, "com.android.chrome", store);
    }

    static String chosenOf(Browsing.Turn t) {
        return t.step.go && t.step.step != null ? t.step.step.plan.element : null;
    }

    public static void main(String[] a) throws Exception {
        File dir = Files.createTempDirectory("replay").toFile();
        LinkStore store = new LinkStore(new File(dir, "links.tsv"));

        load("test/fixtures/wiki-ai.txt");
        t(title.length() > 0 && links.size() >= 40, "the captured page is real: " + title + ", " + links.size() + " links");
        t(links.contains("تعلم الآلة"), "and it carries the link a person would open: «تعلم الآلة»");

        // 1. a request that shares a word with a link: chosen on the words, and said so
        Browsing.Turn t1 = step("اقرا عن الذكاء الاصطناعي", store);
        String c1 = chosenOf(t1);
        t(c1 != null, "it chooses something on a real page: " + c1);
        t(t1.byWords, "and it chose on the words, not on a relation");
        String v1 = Browsing.verdict(store, c1, 0, t1.byWords, t1.step.said);
        t(v1.contains("تشابه كلام"), "the sentence says it is a word match and does not claim a count: " + v1);

        // 2. the same page, a request whose words are not on any link as written: «بيتعلم» has to reach «تعلم»
        Browsing.Turn t2 = step("عايز أفهم إزاي المكن بيتعلم", store);
        String c2 = chosenOf(t2);
        t("تعلم الآلة".equals(c2), "«بيتعلم» reaches «تعلم»: " + c2);
        t(t2.stemA.length() > 0, "and the match was on the shared root: «" + t2.stemA + "» ~ «" + t2.stemB + "»");
        String v2 = Browsing.verdict(store, c2, 0, t2.byWords, t2.stemA, t2.stemB, t2.step.said);
        t(v2.contains("نفس الجذر"), "the sentence says it was a root, not a relation: " + v2);

        // 2b. a request that has nothing to do with the page: the stem must not invent a match
        Browsing.Turn cook = step("عايز أعرف أعمل إيه في المطبخ النهاردة", store);
        t(chosenOf(cook) == null, "cooking is not on an encyclopaedia page: " + cook.step.said);
        Browsing.Turn ball = step("مباراة الكورة بكرة الساعة كام", store);
        t(chosenOf(ball) == null, "and neither is a football match: " + ball.step.said);

        // 3. a second real page, and the same request again: the store is heavier, the answer is what it is
        int before = store.links().size();
        load("test/fixtures/wiki-ml.txt");
        Browsing.Turn t3 = step("عايز أفهم إزاي المكن بيتعلم", store);
        t(store.links().size() > before, "two pages taught it more than one: " + before + " -> " + store.links().size());
        System.out.println("     second page: chosen=" + chosenOf(t3) + " said=" + t3.step.said);
        System.out.println("     verdict: " + Browsing.verdict(store, chosenOf(t3),
                chosenOf(t3) == null ? 0 : store.links().count("عايز أفهم إزاي المكن بيتعلم", chosenOf(t3)),
                t3.byWords, t3.step.said));

        // 4. a page from the wild: a news site with menus, adverts and sections instead of an encyclopaedia
        load("test/fixtures/news.txt");
        t(title.length() > 0 && links.size() >= 30, "the news page is real: " + title + ", " + links.size() + " links");
        Browsing.Turn sport = step("عايز أعرف أخبار الرياضة", store);
        String cs = chosenOf(sport);
        // «أخبار الرياضة» is a better target than the bare «رياضة» on this page, and both are the sport section:
        // the test holds the word, not the exact string, because which of the two a page offers is the page's choice
        t(cs != null && ai.ingobia.voice.WordMatch.has(cs, "الرياضة"),
                "on a news page, a request about sport picks a sport section: " + cs);
        Browsing.Turn cook2 = step("عايز أتعلم أعمل كشري", store);
        t(chosenOf(cook2) == null, "and cooking still stops on it: " + cook2.step.said);

        System.out.println(bad == 0 ? "PASS ReplayTest" : "FAIL ReplayTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
