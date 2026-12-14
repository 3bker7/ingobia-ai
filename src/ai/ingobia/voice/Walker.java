package ai.ingobia.voice;

import java.util.List;

/**
 * One step of walking the web: where to go next, and why, or the sentence that stops it.
 *
 * <p>{@link Walk} decides about a screen the app has a map for: it knows the destination signature and the steps
 * that were walked before. This one is for a screen nobody mapped - a web page seen for the first time - where
 * there is no map and no signature, only what is on the page and what he asked for. The pieces existed and none of
 * them moved: {@link PageView} says what is on the screen, {@link StepPlan} refuses a step that is not possible or
 * not safe, {@link StepProof} says whether the step did anything, {@link Tour} refuses to count a page it did not
 * arrive at. This is the one that chooses, with a rule rather than a hunch: the next control is the one whose words
 * the goal shares. No such control is not a guess, it is a stop with a sentence naming what was looked for.
 *
 * <p>Search is the same shape. When nothing on the screen leads where he wants, the field is where a person would
 * go, so the goal itself is typed into it - and on the next screen the same rule picks the result.
 *
 * <p>What this class never does: press something dangerous, press something unknown on his behalf, or take two
 * steps at once. The gate still decides safety; this only decides order.
 */
public final class Walker {

    private Walker() { }

    /** Words that say what to do rather than what to look for: they are never the thing being matched. */
    static final String[] INSTRUCTION = {"افتح", "اقرا", "اقرأ", "روح", "دور", "دوّر", "هات", "وريني",
            "عن", "في", "على", "الى", "إلى", "من", "مع", "open", "read", "go", "find", "about", "the"};

    /** One step: either a step that was accepted, or the sentence explaining why nothing moved. */
    public static final class Out {
        public final StepPlan.Out step;
        public final String said;
        public final boolean go;
        Out(StepPlan.Out step, String said, boolean go) {
            this.step = step;
            this.said = said == null ? "" : said;
            this.go = go;
        }
    }

    /**
     * The next step toward the goal.
     *
     * @param goal  what he asked for, in his words
     * @param nodes the screen as {@link PageView} sees it
     * @param pkg   the app in front, which is what lets the gate call a link in a page navigation
     */
    public static Out next(String goal, List<SafetyGate.Node> nodes, String pkg) {
        return next(goal, nodes, pkg, null);
    }

    /**
     * The same, with what the pages themselves taught it.
     *
     * <p>When no control shares a word with the request, the relations are asked - and they may only <em>rank</em>.
     * A relation that is heavy enough picks a link that shares no word with the request, which is the step the
     * chooser cannot make on words alone; it still goes through the gate, and a link the gate calls unknown still
     * waits for his press. Below {@link Links#MIN} sightings nothing is chosen and the stop stands.
     */
    public static Out next(String goal, List<SafetyGate.Node> nodes, String pkg, Links links) {
        String want = norm(goal);
        if (want.length() == 0) return stop("مش عارف رايح فين — قولّي أفتح إيه");
        if (nodes == null || nodes.isEmpty()) return stop("الشاشة فاضية — مفيش حاجة أتحرك بيها");

        SafetyGate.Node best = null;
        int bestScore = 0;
        SafetyGate.Node unknown = null;
        for (int i = 0; i < nodes.size(); i++) {
            SafetyGate.Node n = nodes.get(i);
            if (n == null || !n.visible || !n.clickable || n.editable) continue;
            int score = share(want, norm(n.label) + " " + norm(n.desc));
            if (score == 0) continue;
            int risk = SafetyGate.risk(n, pkg);
            if (risk == SafetyGate.R3) continue;            // dangerous: not by itself, and not as a guess
            if (risk == SafetyGate.R2) {                     // unknown: only his press may do it
                if (unknown == null) unknown = n;
                continue;
            }
            if (score > bestScore) { best = n; bestScore = score; }
        }
        if (best != null) {
            // overlap is the weaker evidence: a control whose words overlap the request loses to one the pages
            // actually relate, because a word in common is a guess and a count is a record
            if (links != null) {
                SafetyGate.Node related = null;
                int relatedCount = 0;
                for (int i = 0; i < nodes.size(); i++) {
                    SafetyGate.Node n = nodes.get(i);
                    if (n == null || !n.visible || !n.clickable || n.editable) continue;
                    if (SafetyGate.risk(n, pkg) != SafetyGate.R1) continue;
                    int c = links.relate(goal, n.label + " " + n.desc);
                    if (c >= Links.MIN && c > relatedCount) { related = n; relatedCount = c; }
                }
                if (related != null && links.relate(goal, best.label) < Links.MIN) {
                    Links.Match m = links.match(goal, related.label);
                    String why = m.stemmed ? Links.saysStem(m.a, m.b, m.count)
                            : Links.says(goal.trim(), related.label, relatedCount);
                    StepPlan.Out out = StepPlan.press(related.label, why, nodes, pkg);
                    if (out.ok) return new Out(out, out.said, true);
                }
            }
            StepPlan.Out out = StepPlan.press(best.label, "الكلام اللي عليه هو اللي طالبته: " + goal.trim(), nodes, pkg);
            if (!out.ok) return stop(out.said);
            return new Out(out, out.said, true);
        }

        // nothing shares a word with the request: ask what the pages said about it
        if (links != null) {
            SafetyGate.Node related = null;
            int relatedCount = 0;
            for (int i = 0; i < nodes.size(); i++) {
                SafetyGate.Node n = nodes.get(i);
                if (n == null || !n.visible || !n.clickable || n.editable) continue;
                if (SafetyGate.risk(n, pkg) != SafetyGate.R1) continue;   // a relation ranks; it never authorises
                int c = links.relate(goal, n.label + " " + n.desc);
                if (c >= Links.MIN && c > relatedCount) { related = n; relatedCount = c; }
            }
            if (related != null) {
                Links.Match m = links.match(goal, related.label);
                String why = m.stemmed ? Links.saysStem(m.a, m.b, m.count)
                        : Links.says(goal.trim(), related.label, relatedCount);
                StepPlan.Out out = StepPlan.press(related.label, why, nodes, pkg);
                if (out.ok) return new Out(out, out.said, true);
            }
        }

        // nothing leads there: the field is where a person would go
        for (int i = 0; i < nodes.size(); i++) {
            SafetyGate.Node n = nodes.get(i);
            if (n == null || !n.visible || !n.editable) continue;
            String typed = n.desc == null ? "" : n.desc;
            if (norm(typed).equals(want)) continue;          // already there: typing it again moves nothing
            StepPlan.Out out = StepPlan.type(n.label, goal.trim(),
                    "مفيش حاجة على الشاشة بتودّي هناك — بدوّر في الخانة", nodes, pkg);
            if (out.ok) return new Out(out, out.said, true);
        }

        if (unknown != null) {
            return stop("محتاج ضغطتك انت على «" + unknown.label + "» — مش متأكد إنه آمن");
        }
        return stop("مفيش حاجة على الشاشة بتودّي لـ«" + goal.trim() + "»");
    }

    /** How many of the goal's own words appear in the control's words. Instruction words do not count. */
    static int share(String want, String have) {
        if (have.length() == 0) return 0;
        String[] words = have.split(" ");
        String[] parts = want.split(" ");
        int score = 0;
        for (int i = 0; i < parts.length; i++) {
            String w = parts[i];
            if (w.length() < 2 || isInstruction(w)) continue;
            boolean hit = false;
            for (int j = 0; j < words.length && !hit; j++) {
                String h = words[j];
                if (h.length() == 0) continue;
                if (h.equals(w)) { hit = true; break; }
                // the same word wearing a prefix is the same word: «بيتعلم» has to find «تعلم». A stem match is a
                // word match, not a relation - it says the two are the same word, not that the pages saw them
                // together. Compared word to word, never as a substring: «كام» lives inside «تكامل», and matching
                // it there made a football question pick «تكامل أنظمة الذكاء الاصطناعي».
                String a = Links.stem(w);
                String b = Links.stem(h);
                if (a.length() >= 3 && a.equals(b)) hit = true;
            }
            if (hit) score++;
        }
        return score;
    }

    static boolean isInstruction(String w) {
        for (int i = 0; i < INSTRUCTION.length; i++) if (INSTRUCTION[i].equals(w)) return true;
        return false;
    }

    static String norm(String s) {
        if (s == null) return "";
        return NameSlot.norm(Normalize.of(s)).toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    static Out stop(String said) {
        return new Out(null, said, false);
    }
}
