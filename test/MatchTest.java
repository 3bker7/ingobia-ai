import ai.ingobia.voice.Match;

import java.util.ArrayList;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The five rules of the matcher, one case each, on the screens that used to go wrong.
 */
public final class MatchTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        // rule 1: the element's own text beats a description that happens to contain the word
        List<Match.Node> l1 = new ArrayList<Match.Node>();
        Match.Node descOnly = new Match.Node("", "إرسال صورة", "", true, "desc");
        Match.Node textExact = new Match.Node("إرسال", "", "", true, "text");
        l1.add(descOnly);
        l1.add(textExact);
        Match.Pick p1 = Match.pick(l1, "إرسال");
        check("own text beats a description", p1.found() && "text".equals(p1.one.tag), p1.why);

        // rule 2: a label that cannot be pressed is not the control
        List<Match.Node> l2 = new ArrayList<Match.Node>();
        l2.add(new Match.Node("إرسال", "", "", false, "label"));
        l2.add(new Match.Node("إرسال", "", "", true, "button"));
        Match.Pick p2 = Match.pick(l2, "إرسال");
        check("only a pressable thing is a candidate", p2.found() && "button".equals(p2.one.tag), p2.why);
        List<Match.Node> l2b = new ArrayList<Match.Node>();
        l2b.add(new Match.Node("إرسال", "", "", false, "label"));
        check("a screen with only a label finds nothing", !Match.pick(l2b, "إرسال").found(), "found one");

        // rule 3: the view id is a key of its own, and it works when the text is empty
        List<Match.Node> l3 = new ArrayList<Match.Node>();
        l3.add(new Match.Node("", "", "com.whatsapp:id/send", true, "byid"));
        Match.Pick p3 = Match.pick(l3, "send");
        check("an exact id is a match with no text", p3.found() && "byid".equals(p3.one.tag), p3.why);

        // rule 4: one normaliser on both sides, so an alef with a hamza is the same word
        List<Match.Node> l4 = new ArrayList<Match.Node>();
        l4.add(new Match.Node("إرسال", "", "", true, "hamza"));
        check("the same word with a different alef matches", Match.pick(l4, "ارسال").found(), "no match");
        check("the same word with a different alef scores exact",
                Match.score(l4.get(0), "ارسال") == Match.TEXT_EXACT,
                String.valueOf(Match.score(l4.get(0), "ارسال")));

        // rule 5: two equal candidates are a question, not a pick
        List<Match.Node> l5 = new ArrayList<Match.Node>();
        l5.add(new Match.Node("إرسال", "", "a", true, "first"));
        l5.add(new Match.Node("إرسال", "", "b", true, "second"));
        Match.Pick p5 = Match.pick(l5, "إرسال");
        check("two equal candidates ask instead of picking", p5.tie() && !p5.found(), p5.why);
        check("the question names both", p5.ask().contains("أنهي"), p5.ask());
        check("the question is not empty", p5.ask().length() > 10, p5.ask());

        // a repeated node with the same text and id is one element seen twice, not a tie
        List<Match.Node> l6 = new ArrayList<Match.Node>();
        l6.add(new Match.Node("إرسال", "", "same", true, "x"));
        l6.add(new Match.Node("إرسال", "", "same", true, "x2"));
        check("the same element seen twice is not a tie", Match.pick(l6, "إرسال").found(), "asked");

        // a clear winner with a weaker runner-up is not a tie
        List<Match.Node> l7 = new ArrayList<Match.Node>();
        l7.add(new Match.Node("إرسال", "", "a", true, "exact"));
        l7.add(new Match.Node("إرسال الآن", "", "b", true, "contains"));
        Match.Pick p7 = Match.pick(l7, "إرسال");
        check("an exact match beats a partial one", p7.found() && "exact".equals(p7.one.tag), p7.why);

        // nothing on screen says what he means
        List<Match.Node> l8 = new ArrayList<Match.Node>();
        l8.add(new Match.Node("إلغاء", "", "", true, "cancel"));
        Match.Pick p8 = Match.pick(l8, "إرسال");
        check("a screen without the control finds nothing", !p8.found() && !p8.tie(), p8.why);
        check("the reason says what was looked for", p8.why.contains("إرسال"), p8.why);

        // ---- reachability: five rules are worth what the app path that reaches them ----
        // Written after a night in which a curated word list sat in the tree, tested, and was never loaded by the
        // app. A rule that no shipped path calls is not a fix, so the call sites are pinned here by name.
        String svc = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/WhatsAppStatusService.java")),
                StandardCharsets.UTF_8);
        check("the status path calls the matcher", svc.contains("Match.pick("), "no call site in WhatsAppStatusService");
        String map = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/AppMap.java")),
                StandardCharsets.UTF_8);
        // the route path resolves through the map, which matches an exact normalised label and nothing else. That
        // is narrower than the matcher on purpose, and this line is a tripwire: if someone wires the matcher into
        // the map path, this fails and the difference has to be argued with a test instead of assumed
        check("the map path is still exact-label-only, so the matcher cannot widen it silently",
                map.contains("NameSlot.norm(s.nodes.get(i).label).equals(w)"), "AppMap.nodeFor changed shape");

        System.out.println("MatchTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.out.println("FAILED " + failed);
            System.exit(1);
        }
    }

    private static void check(String what, boolean ok, String detail) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("  FAIL: " + what + " -> " + detail);
        }
    }
}
