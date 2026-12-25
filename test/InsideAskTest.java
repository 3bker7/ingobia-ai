import ai.ingobia.voice.AppSections;
import ai.ingobia.voice.Inside;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.PathAsk;
import ai.ingobia.voice.SectionPath;
import ai.ingobia.voice.Sections;
import ai.ingobia.voice.ShippedPath;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * The path inside an app is said, and asked about, before anything moves.
 *
 * <p>Main, 23 December: «هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟» is the line, and it comes before the app opens
 * the program. On 26 December the path «افتح ستوري عمر على الانستجرام» was walked end to end and the app opened
 * Instagram without saying it: the read-back was assigned to a variable nothing read, {@link SectionPath#ask} was
 * called by its own test and by nothing else, and the mirror said the sentence back instead of the question. Three
 * ways of the same defect - the app moving in silence - so this guards all three: the words, the word for the place,
 * and the order in the runner.
 */
public final class InsideAskTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    /** The sentence as a comparison reads it: folded, punctuation off. */
    static String flat(String s) {
        return ai.ingobia.voice.NameSlot.fold(s == null ? "" : s).replaceAll("[\\p{Punct}؟،«»]", " ").replaceAll("\\s+", " ").trim();
    }

    /** One sentence per shape of the path: an app, a place inside it, and a person. */
    static final String[] PATHS = {
        "افتح ستوري عمر على الانستجرام",
        "افتح ستوري عمر على انستجرام",
        "شوف بوست عمر على الفيسبوك",
        "افتح الحالة مريم على الواتساب",
        "وريني بروفايل سارة على الانستجرام",
    };

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");

        // 1. THE MIRROR SAYS THE QUESTION, NOT THE SENTENCE (main, 25 December: the harness must report the app's
        // words; 26 December: this branch was the last one still echoing, because it is labelled INSIDE and not ASK)
        int said = 0, asked = 0;
        for (int i = 0; i < PATHS.length; i++) {
            String[] out = new String[1];
            String got = ShippedPath.act(PATHS[i], true, true, out);
            if (!"INSIDE".equals(got)) continue;
            said++;
            String line = out[0] == null ? "" : out[0].trim();
            if (!flat(line).equals(flat(PATHS[i]))) asked++;
            String who = Inside.of(PATHS[i], Sections.shipped()).person;
            ok(!flat(line).equals(flat(PATHS[i])), "the line is not the sentence he said: «" + PATHS[i] + "» -> «" + line + "»");
            ok(SectionPath.oneBreath(line), "and it is one breath with one question: «" + line + "»");
            ok(line.indexOf("أفتح؟") >= 0, "and it asks before moving: «" + line + "»");
            ok(who.length() > 0 && line.indexOf(who) >= 0, "and it names the person he named («" + who + "»): «" + line + "»");
        }
        ok(said == PATHS.length, "every path sentence reaches the path branch (" + said + " of " + PATHS.length + ")");
        ok(asked == said, "and every one of them hears a question, not itself (" + asked + " of " + said + ")");

        // 2. THE WORD FOR THE PLACE IS THE ONE HE WILL HEAR AGAIN ON THE SCREEN. The sections table's first word for
        // Instagram's status is «الحالة» and the shipped app row's first word is «ستوري»; asking with the first and
        // stopping with the second is two names for one place, and he hears the wrong one first.
        AppSections.Row ig = AppSections.shipped().row("com.instagram", "status");
        String askedWord = SectionPath.placeWord(ig, "status");
        ok("ستوري".equals(askedWord), "the place is named with the shipped row's word, not the table's: «" + askedWord + "»");
        String question = SectionPath.ask("انستجرام", askedWord, "عمر");
        ok(question.equals("هفتح انستجرام، وأدور على ستوري عمر. أفتح؟"), "and the question is main's line: «" + question + "»");
        SectionPath.Stop stop = SectionPath.stop("انستجرام", ig, "عمر", labels("القصص", "عمر"));
        ok(stop.said.indexOf("ستوري") >= 0, "and the stop says the same word: «" + stop.said + "»");
        ok(SectionPath.placeWord(null, "status").equals(Inside.sectionWord("status")),
                "an app with no shipped row falls back to the sections table's word");
        ok(SectionPath.placeWord(AppSections.shipped().row("com.whatsapp", "status"), "status").equals("الحالة"),
                "and WhatsApp's own row says its own word");

        // 3. THE QUESTION WAITS, AND A YES RUNS THE SAME SENTENCE ONCE. Rule 31: a yes answers the moment it was
        // given in, so a yes after the question's life runs nothing.
        long t0 = 1000000L;
        PathAsk.clear();
        ok(!PathAsk.waiting(t0), "nothing is waiting before the app asks");
        ok(!PathAsk.take("افتح ستوري عمر على الانستجرام", t0), "and no sentence may run without a question");
        String s = "افتح ستوري عمر على الانستجرام";
        PathAsk.offer(s, t0);
        ok(PathAsk.waiting(t0), "the question waits once it is asked");
        ok(PathAsk.sentence().indexOf("ستوري") >= 0 && PathAsk.sentence().indexOf("عمر") >= 0,
                "and it keeps the sentence it asked about: «" + PathAsk.sentence() + "»");
        ok(PathAsk.waiting(t0 + PathAsk.LIFE_MS - 1), "still waiting inside the window");
        ok(!PathAsk.waiting(t0 + PathAsk.LIFE_MS + 1), "spent after the window");
        ok(!PathAsk.take(s, t0 + PathAsk.LIFE_MS + 1), "and a yes that late opens nothing");
        PathAsk.offer(s, t0);
        PathAsk.confirm(s, t0 + 10);
        ok(!PathAsk.waiting(t0 + 10), "answering the question spends it");
        ok(PathAsk.take(s, t0 + 20), "the sentence he said yes to may run");
        ok(!PathAsk.take(s, t0 + 30), "and only once: the same sentence said again asks again");
        // a yes to one sentence never opens another
        PathAsk.offer(s, t0);
        PathAsk.confirm(s, t0 + 10);
        ok(!PathAsk.take("افتح ستوري مريم على الواتساب", t0 + 20), "a yes on one path does not open a different one");
        ok(!PathAsk.take(s, t0 + 30), "and the yes was spent by the sentence that was not it");
        // a confirmation that goes stale opens nothing either
        PathAsk.confirm(s, t0);
        ok(!PathAsk.take(s, t0 + PathAsk.LIFE_MS + 1), "a confirmation older than the window opens nothing");
        PathAsk.clear();

        // 4. THE RUNNER ASKS BEFORE IT MOVES, AND THE TEST SAYS SO BY READING THE RUNNER. A test that calls
        // SectionPath.ask while the path opens the program first proves nothing about the path.
        String runner = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/ListeningService.java")),
                StandardCharsets.UTF_8);
        int askAt = runner.indexOf("PathAsk.offer(");
        int moveAt = runner.indexOf("startActivity(hit.intent)");
        ok(askAt > 0, "the runner asks the path question");
        ok(moveAt > 0, "and it still opens the program itself");
        ok(askAt > 0 && moveAt > 0 && askAt < moveAt, "and the question comes before the program is opened");
        ok(runner.indexOf("PathAsk.take(") > 0, "the sentence runs only on an answer he gave");
        ok(runner.indexOf("PathAsk.waiting(") > 0 && runner.indexOf("PATH_YES") > 0,
                "and the answer is read in the runner, on the sentence that comes after it");
        int takeAt = runner.indexOf("PathAsk.take(");
        String gate = takeAt < 0 ? "" : runner.substring(Math.max(0, takeAt - 2500), Math.min(runner.length(), takeAt));
        ok(gate.indexOf("inside.needsPath(") >= 0, "the question sits on the path branch itself, not beside it");
        ok(gate.indexOf("startActivity(") < 0, "and the open is after the question, not before it");
        ok(runner.indexOf("String path = Inside.readBack(") < 0,
                "and the read-back that nothing read is gone, not left beside the question");

        System.out.println("InsideAskTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static List<String> labels(String... l) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < l.length; i++) out.add(l[i]);
        return out;
    }
}
