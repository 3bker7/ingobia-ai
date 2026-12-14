package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The browsing loop itself, written once for every kind of hand.
 *
 * <p>His rule, 14 December 22:06: one loop, one brain record, one fast mode and one deep mode, on the phone and on a
 * computer. This class is that loop; {@link Hand} is the only thing that differs, and it knows nothing about what the
 * loop is doing.
 *
 * <p>Two modes, chosen from the request ({@link Deep#mode}): an explanation is a conversation with a search assistant
 * read as a source, a named thing wants the pages themselves. Either way every sentence of the answer carries the
 * source it came from, an empty read is a sentence rather than an invented answer, and every step is written to the
 * brain in the shape the document fixes.
 */
public final class Loop {

    private Loop() { }

    /** The answer, and what it cost: how many pages were read and how many claims it rests on. */
    public static final class Result {
        public final String answer;
        public final int pages;
        public final int claims;
        public final String mode;
        Result(String answer, int pages, int claims, String mode) {
            this.answer = answer == null ? "" : answer;
            this.pages = pages;
            this.claims = claims;
            this.mode = mode == null ? "" : mode;
        }
    }

    /** Run a request: the mode is chosen here, and a deep read that found little hands over to the conversation. */
    public static Result run(Hand hand, String goal, LinkStore store, BrainLog brain, int ver, String chain) {
        if (hand == null || goal == null || goal.trim().length() == 0) {
            return new Result("مش عارف أدوّر على إيه", 0, 0, "");
        }
        String mode = Deep.mode(goal);
        if (Deep.FAST.equals(mode)) {
            Result fast = fast(hand, goal, brain, ver, chain);
            if (fast.claims > 0) return fast;
            Result deep = deep(hand, goal, store, brain, ver, chain);
            return new Result(deep.answer, deep.pages, deep.claims, Deep.DEEP);
        }
        Result deep = deep(hand, goal, store, brain, ver, chain);
        if (Deep.escalate(deep.claims)) {
            // the pages said almost nothing: ask the assistant, and say so in the answer's source
            Result fast = fast(hand, goal, brain, ver, chain);
            if (fast.claims > deep.claims) return new Result(fast.answer, deep.pages, fast.claims, Deep.FAST);
        }
        return deep;
    }

    /** The pages themselves: read, follow one link closer to the request, read again, gather with sources. */
    public static Result deep(Hand hand, String goal, LinkStore store, BrainLog brain, int ver, String chain) {
        List<Deep.Claim> claims = new ArrayList<Deep.Claim>();
        String visited = "";
        int step = 1;
        int pages = 0;
        for (int page = 0; page < Deep.MAX_PAGES; page++) {
            Hand.Seen seen = hand.read();
            if (seen == null) break;
            if (!SafetyGate.browserPackage(seen.pkg)) return new Result("المتصفح مافتحش — مش هقرا شاشة مش صفحة", pages, 0, Deep.DEEP);
            pages++;
            if (brain != null) {
                brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), seen.pkg, seen.signature)
                        .read(seen.text).his(goal).version(ver)
                        .outcome(BrainStep.CONFIRMED, seen.signature));
            }
            claims.addAll(Deep.claims(seen.text, seen.title, goal));
            if (claims.size() >= Deep.MAX_CLAIMS) break;
            if (seen.title.equals(visited)) break;
            visited = seen.title;
            Browsing.Turn t = Browsing.step(seen.title, null, seen.text, seen.nodes, goal, seen.pkg, store);
            if (!t.step.go || t.step.step == null) break;
            if (!hand.press(t.step.step.plan.element)) break;
            hand.settle(1500);
            if (brain != null) {
                brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), seen.pkg, seen.signature)
                        .chose(t.step.step.plan.element, t.step.step.plan.why).his(goal).version(ver));
            }
        }
        return finish(claims, pages, Deep.DEEP, brain, goal, ver, chain, step);
    }

    /** The conversation: the request typed into the assistant, its answer read as a source. */
    public static Result fast(Hand hand, String goal, BrainLog brain, int ver, String chain) {
        List<Deep.Claim> claims = new ArrayList<Deep.Claim>();
        int step = 1;
        for (int attempt = 0; attempt < 2 && claims.isEmpty(); attempt++) {
            Hand.Seen seen = hand.read();
            if (seen == null) break;
            if (!SafetyGate.browserPackage(seen.pkg)) return new Result("المتصفح مافتحش — مش هقرا شاشة مش صفحة", 0, 0, Deep.FAST);
            hand.type(firstField(seen), goal.trim());
            hand.settle(800);
            hand.press(anyOf("إرسال", "Send", "بعت", "اسأل"));
            hand.settle(45000);
            Hand.Seen after = hand.read();
            if (after == null) break;
            List<Deep.Claim> here = Deep.claims(after.text, "مساعد بحث", goal);
            if (!here.isEmpty()) {
                claims.addAll(here);
                if (brain != null) {
                    brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), after.pkg, after.signature)
                            .read(after.text).his(goal).version(ver)
                            .outcome(BrainStep.CONFIRMED, after.signature));
                }
            }
        }
        Result r = finish(claims, 1, Deep.FAST, brain, goal, ver, chain, step);
        return claims.isEmpty() ? new Result("المساعد ماردّش بحاجة أقدر أقراها", 1, 0, Deep.FAST) : r;
    }

    static Result finish(List<Deep.Claim> claims, int pages, String mode, BrainLog brain, String goal, int ver,
                         String chain, int step) {
        String answer = Deep.answer(claims);
        if (brain != null) {
            brain.add(new BrainStep(chain, step, System.currentTimeMillis(), "", "").his(goal)
                    .outcome(claims.isEmpty() ? BrainStep.FAILED : BrainStep.CONFIRMED, "").version(ver).read(answer));
            brain.trim();
        }
        return new Result(answer, pages, claims.size(), mode);
    }

    static String firstField(Hand.Seen seen) {
        if (seen == null || seen.nodes == null) return "";
        for (int i = 0; i < seen.nodes.size(); i++) {
            SafetyGate.Node n = seen.nodes.get(i);
            if (n != null && n.editable && n.label.length() > 0) return n.label;
        }
        return "";
    }

    static String anyOf(String... labels) {
        for (int i = 0; i < labels.length; i++) if (labels[i] != null && labels[i].length() > 0) return labels[i];
        return "";
    }
}
