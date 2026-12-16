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
        return walk(hand, goal, store, brain, ver, chain, maxPages, null, Limits.standard());
    }

    /** The walk, with the presses that led nowhere remembered across runs. */
    public static Result walk(Hand hand, String goal, LinkStore store, BrainLog brain, int ver, String chain,
                              int maxPages, DeadEnds dead) {
        return walk(hand, goal, store, brain, ver, chain, maxPages, dead, Limits.standard());
    }

    /**
     * The walk, with its ceilings handed in.
     *
     * <p>His rule, 15 December: a page that never answers must not leave the screen standing still. Every wait here is
     * bounded, and when a ceiling is passed the walk stops itself and says how many seconds it waited and on which
     * page - a stop he can read instead of a wait he cannot explain.
     */
    public static Result walk(Hand hand, String goal, LinkStore store, BrainLog brain, int ver, String chain,
                              int maxPages, DeadEnds dead, Limits limits) {
        if (limits == null) limits = Limits.standard();
        long walkStart = System.currentTimeMillis();
        int nulls = 0;
        // presses in a row that came back with nothing to read: one is a download or a bad link, two in a row means
        // the site itself is not answering, and there is no point spending the walk's whole budget proving it
        int noAnswer = 0;
        String here = "";
        List<String> path = new ArrayList<String>();
        List<String> steps = new ArrayList<String>();
        List<Deep.Claim> claims = new ArrayList<Deep.Claim>();
        int step = 1;
        int pages = 0;

        Hand.Seen first = hand.read();
        if (first == null) return new Result("مفيش صفحة أبدأ منها", 0, 0, Deep.DEEP, steps);
        if (!first.page) return new Result("المتصفح مافتحش — مش هقرا شاشة مش صفحة", 0, 0, Deep.DEEP, steps);
        String results = first.title;
        // the sources the results page offers, in the order it offered them
        List<String> sources = new ArrayList<String>();
        for (int i = 0; i < first.nodes.size(); i++) {
            SafetyGate.Node n = first.nodes.get(i);
            if (n == null || !n.clickable || n.label.length() == 0) continue;
            if (Browsing.isShelf(n.label) || Browsing.isHome(n.label)) continue;
            if (dead != null && dead.known(results, n.label)) continue;
            if (!sources.contains(n.label)) sources.add(n.label);
        }
        // the page it started on is a page it read: on Wikipedia the search lands on the article itself, and calling
        // that zero pages was the first thing the rewrite got wrong
        path.add(first.title);
        pages = 1;
        steps.add("فتحت: " + first.title);
        claims.addAll(Deep.claims(first.text, first.title, goal));
        if (brain != null) {
            brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), first.pkg, first.signature)
                    .read(first.text).his(goal).version(ver)
                    .outcome(BrainStep.CONFIRMED, first.signature));
        }
        int next = 0;
        boolean atResults = false;
        String previous = "";
        // presses that led nowhere on this run, so a page with a link that opens nothing readable is not pressed twice
        // even when no DeadEnds store was handed in
        List<String> noGood = new ArrayList<String>();

        while (pages < maxPages) {
            long spent = System.currentTimeMillis() - walkStart;
            if (limits.over(walkStart, limits.walkMs)) {
                steps.add("وقفت بعد " + Limits.seconds(spent) + " ثانية" + onPage(here)
                        + " — الوقت المسموح للجولة خلص");
                break;
            }
            Hand.Seen seen = hand.read();
            if (seen == null) {
                // a screen that gives nothing back is a named dead end, not a wait
                nulls++;
                steps.add("الصفحة «" + here + "» مارجعتش تتقرا — بحاول أرجع لنتايج البحث");
                if (nulls >= 2 || !hand.back()) {
                    steps.add("وقفت بعد " + Limits.seconds(System.currentTimeMillis() - walkStart) + " ثانية"
                            + onPage(here));
                    break;
                }
                atResults = true;
                continue;
            }
            here = seen.title;
            if (!seen.page) return new Result("المتصفح مافتحش — مش هقرا شاشة مش صفحة", pages, 0, Deep.DEEP, steps);

            if (!atResults && !seen.title.equals(results)) {
                if (path.contains(seen.title)) break;          // the same page twice is not further
                path.add(seen.title);
                pages++;
                steps.add("فتحت: " + seen.title);
                claims.addAll(Deep.claims(seen.text, seen.title, goal));
                if (brain != null) {
                    brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), seen.pkg, seen.signature)
                            .read(seen.text).his(goal).version(ver)
                            .outcome(BrainStep.CONFIRMED, seen.signature));
                }
                if (pages >= maxPages) break;
            }

            // one: a link about the request on this page
            List<SafetyGate.Node> forward = new ArrayList<SafetyGate.Node>();
            for (int k = 0; k < seen.nodes.size(); k++) {
                SafetyGate.Node n = seen.nodes.get(k);
                if (Browsing.isShelf(n.label) || Browsing.isHome(n.label)) continue;
                if (dead != null && dead.known(seen.title, n.label)) continue;
                if (noGood.contains(seen.title + "\u0000" + n.label)) continue;
                boolean seenAlready = false;
                for (int v = 0; v < path.size(); v++) if (Browsing.samePage(n.label, path.get(v))) seenAlready = true;
                if (seenAlready) continue;
                forward.add(n);
            }
            Browsing.Turn t = Browsing.step(seen.title, null, seen.text, forward, goal, seen.pkg, store);
            if (t.step.go && t.step.step != null) {
                long pageStart = System.currentTimeMillis();
                if (!hand.press(t.step.step.plan.element)) {
                    steps.add("حاولت أدوس على «" + t.step.step.plan.element + "» — الدوسة مامشيتش، فوقفت");
                    break;
                }
                previous = seen.title;
                atResults = false;
                hand.settle(1200);
                Hand.Seen after = hand.read();
                String now = after == null ? "" : after.title;
                if (now.length() == 0) {
                    // a slow page is not a dead end: give it a second chance, but only inside the page's ceiling
                    if (!limits.over(pageStart, limits.pageMs)) {
                        hand.settle(Math.min(2500L, limits.pageMs));
                        after = hand.read();
                        now = after == null ? "" : after.title;
                    }
                }
                if (limits.over(pageStart, limits.pageMs)) {
                    // the page took longer than one page is allowed: a named dead end, not a wait
                    if (dead != null) dead.add(seen.title, t.step.step.plan.element);
                    noGood.add(seen.title + "\u0000" + t.step.step.plan.element);
                    noAnswer++;
                    steps.add("الصفحة دي خدت " + Limits.seconds(System.currentTimeMillis() - pageStart)
                            + " ثانية — سبتها، هرجع لنتايج البحث");
                    if (noAnswer >= 2) {
                        steps.add("الموقع مابيردّش — مافيش صفحة بترجع، وقفت بعد "
                                + Limits.seconds(System.currentTimeMillis() - walkStart) + " ثانية" + onPage(here));
                        break;
                    }
                    if (hand.back()) { atResults = true; continue; }
                    steps.add("ومش قادر أرجع لنتايج البحث، فوقفت");
                    break;
                }
                if (now.length() == 0) {
                    // his decision, 15 December: a press that lands on nothing to read is a dead end, not the end of the
                    // walk. A download is the usual one - «تحميل الحلقة» opens a file, and a file is not a page. Go back
                    // to the search results and open another source.
                    if (dead != null) dead.add(seen.title, t.step.step.plan.element);
                    noGood.add(seen.title + "\u0000" + t.step.step.plan.element);
                    noAnswer++;
                    steps.add("دوست على «" + t.step.step.plan.element + "» — مافيش صفحة تتقرا بعدها (تحميل مثلًا)");
                    if (noAnswer >= 2) {
                        steps.add("الموقع مابيردّش — مافيش صفحة بترجع، وقفت بعد "
                                + Limits.seconds(System.currentTimeMillis() - walkStart) + " ثانية" + onPage(here));
                        break;
                    }
                    boolean home = false;
                    for (int k = 0; k < 3; k++) {
                        if (!hand.back()) break;
                        hand.settle(700);
                        Hand.Seen b = hand.read();
                        String landed = b == null ? "" : b.title;
                        if (landed.length() == 0) continue;   // still nothing to read: go back again
                        if (Browsing.samePage(landed, results)) { home = true; break; }
                    }
                    if (home) {
                        atResults = true;
                        steps.add("رجعت لنتايج البحث: «" + results + "»");
                        continue;
                    }
                    steps.add("ومش قادر أرجع لنتايج البحث، فوقفت");
                    break;
                }
                boolean backwards = Browsing.isHome(now);
                for (int v = 0; v < path.size(); v++) if (Browsing.samePage(now, path.get(v))) backwards = true;
                if (backwards) {
                    if (dead != null) dead.add(seen.title, t.step.step.plan.element);
                    // measured 15 December: without a DeadEnds store the walk pressed the same word on Youm7, landed
                    // on the page it had already read, went back and pressed it again until the clock ran out. The
                    // same word on the same page is never pressed twice in one run, store or no store.
                    noGood.add(seen.title + "\u0000" + t.step.step.plan.element);
                    // his decision, 15 December: a source that brings you back where you were is finished with, and
                    // the walk returns to the search results for another source instead of stopping here
                    steps.add("دوست على «" + t.step.step.plan.element + "» — ووصلت لصفحة قريتها قبل كده (" + now + ")");
                    if (hand.back()) {
                        atResults = true;
                        steps.add("رجعت لنتايج البحث: «" + results + "»");
                        continue;
                    }
                    steps.add("ومش قادر أرجع لنتايج البحث، فوقفت");
                    break;
                }
                noAnswer = 0;
                steps.add("دوست على «" + t.step.step.plan.element + "» — والصفحة بقت: " + now);
                if (brain != null) {
                    brain.add(new BrainStep(chain, step++, System.currentTimeMillis(), seen.pkg, seen.signature)
                            .chose(t.step.step.plan.element, t.step.step.plan.why).his(goal).version(ver));
                }
                continue;
            }

            // two: nothing here about the request - go back to the results and open another source
            if (!atResults && hand.back()) {
                atResults = true;
                steps.add("مالقيتش لينك عن الموضوع في «" + seen.title + "» — رجعت لنتايج البحث");
                // a source that brought nothing is remembered as blocked
                if (dead != null && !seen.title.equals(results)) dead.add(results, seen.title);
                continue;
            }
            // on the page it started from there is nowhere back to go: the sources themselves are the next step
            if (atResults || seen.title.equals(results)) {
                String pick = "";
                while (next < sources.size()) {
                    String candidate = sources.get(next++);
                    if (dead != null && dead.known(results, candidate)) continue;
                    if (noGood.contains(results + "\u0000" + candidate)) continue;
                    pick = candidate;
                    break;
                }
                if (pick.length() == 0) {
                    steps.add("خلصت المصادر اللي عندي — مش هلف على نفسي");
                    break;
                }
                if (!hand.press(pick)) {
                    steps.add("حاولت أفتح مصدر «" + pick + "» — الدوسة مامشيتش");
                    if (dead != null) dead.add(results, pick);
                    continue;
                }
                steps.add("فتحت مصدر من نتايج البحث: «" + pick + "»");
                atResults = false;
                hand.settle(1200);
                Hand.Seen after = hand.read();
                String now = after == null ? "" : after.title;
                if (now.length() == 0 || path.contains(now)) {
                    if (dead != null) dead.add(results, pick);
                    if (now.length() == 0) {
                        noAnswer++;
                        if (noAnswer >= 2) {
                            steps.add("الموقع مابيردّش — مافيش صفحة بترجع، وقفت بعد "
                                    + Limits.seconds(System.currentTimeMillis() - walkStart) + " ثانية" + onPage(here));
                            break;
                        }
                    }
                    steps.add("المصدر «" + pick + "» ماجابش صفحة جديدة — هجرب غيره");
                    if (!hand.back()) break;
                    atResults = true;
                    continue;
                }
                continue;
            }
            steps.add("وقفت في «" + seen.title + "»: مفيش لينك أمشي منه ومش قادر أرجع");
            break;
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            if (i > 0) sb.append(" ← ");
            sb.append(path.get(i));
        }
        // what the pages said, then the way it went: titles alone are a table of contents, not an answer
        String answer = path.isEmpty() ? "مالقيتش صفحة أبدأ منها"
                : Deep.walked(path, pages, claims);
        if (brain != null) {
            brain.add(new BrainStep(chain, step, System.currentTimeMillis(), "", "").his(goal).version(ver)
                    .read(answer).outcome(pages > 1 ? BrainStep.CONFIRMED : BrainStep.FAILED, ""));
            brain.trim();
        }
        return new Result(answer, pages, claims.size(), Deep.DEEP, steps);
    }

    /** «في الصفحة دي: «...»», or nothing at all when no page was read yet - an empty name is not a page. */
    static String onPage(String title) {
        return title == null || title.length() == 0 ? "" : " في الصفحة دي: «" + title + "»";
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
            // the answer arrives when it arrives: read after each short step and stop as soon as there is something,
            // instead of one blind 45-second sleep with the screen standing still (his rule, 15 December)
            Hand.Seen after = null;
            List<Deep.Claim> here = new ArrayList<Deep.Claim>();
            long answerStart = System.currentTimeMillis();
            for (int wait = 0; wait < 8; wait++) {
                hand.settle(Limits.ANSWER_STEP_MS);
                Hand.Seen now = hand.read();
                if (now != null) {
                    after = now;
                    here = Deep.claims(now.text, "مساعد بحث", goal);
                    if (!here.isEmpty()) break;
                }
                if (Limits.standard().over(answerStart, Limits.ANSWER_MS)) break;
            }
            if (after == null) break;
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
