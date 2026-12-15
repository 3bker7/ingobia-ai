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
        /** What it actually did, in his words, one line per action: what it opened, what it pressed, what changed. */
        public final List<String> steps;

        Result(String answer, int pages, int claims, String mode) {
            this(answer, pages, claims, mode, new ArrayList<String>());
        }

        Result(String answer, int pages, int claims, String mode, List<String> steps) {
            this.answer = answer == null ? "" : answer;
            this.pages = pages;
            this.claims = claims;
            this.mode = mode == null ? "" : mode;
            this.steps = steps == null ? new ArrayList<String>() : steps;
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
        // A results page is a list of places to go, not a place that answers. The computer run of 14 December proved
        // it: the loop read the search page, found three long lines on it, called them claims, hit the ceiling and
        // answered from the list - pages=1 and the answer was the page title. So nothing counts as a claim until the
        // loop has actually gone into a result; what the list itself said is kept aside and only used, labelled as
        // the results page, when no result could be opened at all.
        List<String> steps = new ArrayList<String>();
        List<Deep.Claim> fromList = new ArrayList<Deep.Claim>();
        boolean wentIn = false;
        String visited = "";
        int step = 1;
        int pages = 0;
        for (int page = 0; page < Deep.MAX_PAGES; page++) {
            Hand.Seen seen = hand.read();
            if (seen == null) break;
            if (!seen.page) return new Result("المتصفح مافتحش — مش هقرا شاشة مش صفحة", pages, 0, Deep.DEEP);
            pages++;
            if (brain != null) {
                brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), seen.pkg, seen.signature)
                        .read(seen.text).his(goal).version(ver)
                        .outcome(BrainStep.CONFIRMED, seen.signature));
            }
            steps.add("فتحت: " + seen.title);
            List<Deep.Claim> here = Deep.claims(seen.text, seen.title, goal);
            if (wentIn) claims.addAll(here);
            else fromList.addAll(here);
            if (wentIn && claims.size() >= Deep.MAX_CLAIMS) break;
            if (seen.title.equals(visited)) break;
            visited = seen.title;
            Browsing.Turn t = Browsing.step(seen.title, null, seen.text, seen.nodes, goal, seen.pkg, store);
            if (!t.step.go || t.step.step == null) break;
            if (!hand.press(t.step.step.plan.element)) {
                steps.add("حاولت أدوس على «" + t.step.step.plan.element + "» — الدوسة مامشيتش");
                break;
            }
            steps.add("دوست على «" + t.step.step.plan.element + "»");
            wentIn = true;
            hand.settle(1500);
            if (brain != null) {
                brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), seen.pkg, seen.signature)
                        .chose(t.step.step.plan.element, t.step.step.plan.why).his(goal).version(ver));
            }
        }
        if (claims.isEmpty() && !fromList.isEmpty()) {
            List<Deep.Claim> relabelled = new ArrayList<Deep.Claim>();
            for (int i = 0; i < fromList.size(); i++) {
                relabelled.add(new Deep.Claim(fromList.get(i).sentence, "نتايج البحث"));
            }
            claims = relabelled;
        }
        Result out = finish(claims, pages, Deep.DEEP, brain, goal, ver, chain, step);
        return new Result(out.answer, out.pages, out.claims, out.mode, steps);
    }

    /**
     * The walk: read a page, go one link further, read again, five pages in a row.
     *
     * <p>This is level one of his ladder, and it is not the same question as {@link #deep}: deep asks "what does the
     * web say about this", the walk asks "can it keep moving". So the walk does not stop when it has enough sentences;
     * it stops when the page in front has no way forward, or when it has gone as far as he asked. The path is the
     * answer, because the path is what he can check.
     */
    public static Result walk(Hand hand, String goal, LinkStore store, BrainLog brain, int ver, String chain,
                              int maxPages) {
        return walk(hand, goal, store, brain, ver, chain, maxPages, null);
    }

    /** The walk, with the presses that led nowhere remembered across runs. */
    public static Result walk(Hand hand, String goal, LinkStore store, BrainLog brain, int ver, String chain,
                              int maxPages, DeadEnds dead) {
        List<String> path = new ArrayList<String>();
        List<String> steps = new ArrayList<String>();
        String previous = "";
        List<Deep.Claim> claims = new ArrayList<Deep.Claim>();
        int step = 1;
        int pages = 0;
        for (int i = 0; i < maxPages; i++) {
            Hand.Seen seen = hand.read();
            if (seen == null) break;
            if (!seen.page) return new Result("المتصفح مافتحش — مش هقرا شاشة مش صفحة", pages, 0, Deep.DEEP);
            if (path.contains(seen.title)) break;              // the same page twice is not further
            path.add(seen.title);
            pages++;
            claims.addAll(Deep.claims(seen.text, seen.title, goal));
            if (brain != null) {
                brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), seen.pkg, seen.signature)
                        .read(seen.text).his(goal).version(ver)
                        .outcome(BrainStep.CONFIRMED, seen.signature));
            }
            steps.add("فتحت: " + seen.title);
            if (pages >= maxPages) break;
            // the way back is not the way forward: without this the walk ping-pongs between two pages that link to
            // each other, which is what the computer run did («تعلم الآلة» ← «تعلم الآلة الآلي» ← «تعلم الآلة»)
            List<SafetyGate.Node> forward = new ArrayList<SafetyGate.Node>();
            for (int k = 0; k < seen.nodes.size(); k++) {
                SafetyGate.Node n = seen.nodes.get(k);
                if (Browsing.isShelf(n.label)) continue;   // a portal is a shelf, not a page about the subject
                if (Browsing.isHome(n.label)) continue;    // going home is not going forward
                if (dead != null && dead.known(seen.title, n.label)) continue;   // this press led nowhere last time
                boolean seenAlready = false;
                for (int v = 0; v < path.size(); v++) {
                    if (Browsing.samePage(n.label, path.get(v))) { seenAlready = true; break; }
                }
                if (seenAlready) continue;
                forward.add(n);
            }
            Browsing.Turn t = Browsing.step(seen.title, null, seen.text, forward, goal, seen.pkg, store);
            if (!t.step.go || t.step.step == null) {
                // a stop is a fact about the page and it goes in the report: "nothing here was about the request"
                // is a different thing from "it pressed and nothing happened", and he needs to see which
                steps.add("وقفت في «" + seen.title + "»: " + (t.step.said == null || t.step.said.length() == 0
                        ? "مالقيتش لينك أمشي منه" : t.step.said));
                break;
            }
            if (!hand.press(t.step.step.plan.element)) {
                steps.add("حاولت أدوس على «" + t.step.step.plan.element + "» — الدوسة مامشيتش، فوقفت");
                break;
            }
            previous = seen.title;
            hand.settle(1200);
            // press, then look: a press that changed nothing is not a step, and saying it moved when it did not is
            // the kind of quiet lie this report exists to prevent
            Hand.Seen after = hand.read();
            String now = after == null ? "" : after.title;
            if (now.length() == 0) {
                steps.add("دوست على «" + t.step.step.plan.element + "» — وماعرفتش أقرا اللي بعدها، فوقفت");
                break;
            }
            if (Browsing.samePage(now, seen.title)) {
                if (dead != null) dead.add(seen.title, t.step.step.plan.element);
                steps.add("دوست على «" + t.step.step.plan.element + "» — والصفحة ماجاتش، فوقفت"
                        + (dead == null ? "" : " (وهحفظ إن الدوسة دي مابتوصلش من هنا)"));
                break;
            }
            // the destination decides, not the label: «BBC News, عربي» does not say «الرئيسية» and still lands there
            boolean backwards = Browsing.isHome(now);
            for (int v = 0; v < path.size(); v++) {
                if (Browsing.samePage(now, path.get(v))) backwards = true;
            }
            if (backwards) {
                if (dead != null) dead.add(seen.title, t.step.step.plan.element);
                steps.add("دوست على «" + t.step.step.plan.element + "» — ووصلت لصفحة قريتها قبل كده (" + now
                        + ")، فوقفت");
                break;
            }
            steps.add("دوست على «" + t.step.step.plan.element + "» — والصفحة بقت: " + now);
            if (brain != null) {
                brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), seen.pkg, seen.signature)
                        .chose(t.step.step.plan.element, t.step.step.plan.why).his(goal).version(ver));
            }
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            if (i > 0) sb.append(" ← ");
            sb.append(path.get(i));
        }
        String answer = path.isEmpty() ? "مالقيتش صفحة أبدأ منها" : "قريت " + pages + " صفحة: " + sb;
        if (brain != null) {
            brain.add(new BrainStep(chain, step, System.currentTimeMillis(), "", "").his(goal).version(ver)
                    .read(answer).outcome(pages > 1 ? BrainStep.CONFIRMED : BrainStep.FAILED, ""));
            brain.trim();
        }
        return new Result(answer, pages, claims.size(), Deep.DEEP, steps);
    }

    /** The conversation: the request typed into the assistant, its answer read as a source. */
    public static Result fast(Hand hand, String goal, BrainLog brain, int ver, String chain) {
        List<Deep.Claim> claims = new ArrayList<Deep.Claim>();
        int step = 1;
        for (int attempt = 0; attempt < 2 && claims.isEmpty(); attempt++) {
            Hand.Seen seen = hand.read();
            if (seen == null) break;
            if (!seen.page) return new Result("المتصفح مافتحش — مش هقرا شاشة مش صفحة", 0, 0, Deep.FAST);
            hand.type(firstField(seen), goal.trim());
            hand.settle(800);
            // a send button if there is one, and Enter if there is not: the real assistant page has no button at all
            if (!hand.press(anyOf("إرسال", "Send", "بعت", "اسأل"))) hand.enter();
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
