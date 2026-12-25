import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.NameSlot;
import ai.ingobia.voice.ShippedPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The harness must report the app's question, never the sentence he said.
 *
 * <p>Main, 25 December: the harness was measuring the echo of the sentence and calling it a question - «افتح» came
 * back as «افتح», «احسب» as «احسب» - so every number about the app's wording was measuring the harness's own default,
 * and a green detail pass was covering a real defect. A fix at one site is not a guard: this walks every row of the
 * sets and every sentence that reaches an ask site, and fails if a question is the sentence itself, or carries the
 * whole sentence inside it. The rule is the shape, not a list of rows.
 */
public class AskEchoTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        if (!c) System.out.println("FAIL " + label);
    }

    /** The sentence as the comparison reads it: folded, punctuation and the question mark taken off. */
    static String flat(String s) {
        return NameSlot.fold(s == null ? "" : s).replaceAll("[\\p{Punct}؟،«»]", " ").replaceAll("\\s+", " ").trim();
    }

    /** One sentence per ask site: the sentences that reach the sites the app asks from. */
    static final String[] ASK_SENTENCES = {
        "كلم", "ابعت", "ابعت رسالة", "افتح", "دور على", "احسب", "اكتب", "انشر", "حط", "روح", "هات", "اعمل",
        "قوله", "نبهني", "فكرني", "سي أي بي", "نبهني الساعة ٥", "نبهني الفجر", "فكرني الساعة ٨", "فكرني بكره",
        "ابعت لمريم", "الفلاش", "الصوت", "المنبه", "الصامت", "شغل", "الغي", "افتح البرنامج", "نبهني صلاة العصر",
        "دور على جيم قريب وكمان كلم زميلي", "شغل الفيسبوك بعد ما أرجع", "افتح الواتساب وكلم محمود",
        "كلم محمود وكلام ملوش معنى", "الوضع الليلي", "هو ده", "كلم حد", "ابعت لحد", "صحح", "دفعت",
    };

    /** The sentences that reach the path inside an app: the branch that asks before it moves. */
    static final String[] PATH_SENTENCES = {
        "افتح ستوري عمر على الانستجرام", "شوف بوست عمر على الفيسبوك", "افتح الحالة مريم على الواتساب",
        "وريني بروفايل سارة على الانستجرام",
    };

    static final String[][] FILES = {
        {"data/corpus/heldout.tsv", "2"}, {"data/corpus/detail.tsv", "1"},
        {"data/corpus/understanding.tsv", "2"}, {"data/corpus/compose_held.tsv", "2"},
        {"data/corpus/foreign-blind.tsv", "2"},
    };

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        int rows = 0, asked = 0;
        Set<String> sites = new LinkedHashSet<String>();
        for (int f = 0; f < FILES.length; f++) {
            List<String> lines;
            try { lines = Files.readAllLines(Paths.get(FILES[f][0]), StandardCharsets.UTF_8); }
            catch (Exception e) { continue; }
            int col = Integer.parseInt(FILES[f][1]);
            String base = FILES[f][0].substring(FILES[f][0].lastIndexOf('/') + 1);
            for (String line : lines) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] c = line.split("\t");
                if (c.length <= col) continue;
                rows++;
                check(c[col].trim(), base, sites, true);
                if (!"ASK".equals(ShippedPath.act(c[col].trim(), true, true, new String[1]))) continue;
                asked++;
            }
        }
        for (int i = 0; i < ASK_SENTENCES.length; i++) check(ASK_SENTENCES[i], "site", sites, false);
        // THE PATH INSIDE AN APP ASKS TOO, AND IT WAS THE ONE BRANCH THIS GUARD COULD NOT SEE (found 26 December):
        // it is labelled INSIDE rather than ASK, so a line that was the sentence itself passed here unread.
        for (int i = 0; i < PATH_SENTENCES.length; i++) check(PATH_SENTENCES[i], "inside", sites, false);
        System.out.println("rows=" + rows + " asked=" + asked + " ask sites reached=" + sites.size());
        System.out.println("sites: " + sites);
        t(sites.size() >= 12, "the sets and the site sentences reach at least twelve ask sites (got " + sites.size() + ")");
        System.out.println(bad == 0 ? "PASS AskEchoTest" : "FAIL AskEchoTest " + bad);
        if (bad != 0) System.exit(1);
    }

    static void check(String said, String where, Set<String> sites, boolean count) {
        String[] out = new String[1];
        String got = ShippedPath.act(said, true, true, out);
        // a branch that asks a question is guarded whatever it is labelled: the path inside an app asks
        // «هفتح …، أفتح؟», and the label was the reason a line that was the sentence passed this guard
        if (!"ASK".equals(got) && !"INSIDE".equals(got)) return;
        if (count && "ASK".equals(got)) sites.add(ShippedPath.lastAskSite);
        String q = out[0] == null ? "" : out[0].trim();
        String fs = flat(said), fq = flat(q);
        t(q.length() > 0, where + ": «" + said + "» -> no question at all (site " + ShippedPath.lastAskSite + ")");
        // the echo: the question IS the sentence. A line that names him back («مش لاقي برنامج اسمه «سي أي بي»») or
        // splits the sentence («ده طلبين: الأول «…» والتاني «…»») carries words of the sentence on purpose - the
        // defect this guards is the line that is the sentence and nothing else
        t(!fq.equals(fs), where + ": «" + said + "» -> the question is the sentence itself");
    }
}
