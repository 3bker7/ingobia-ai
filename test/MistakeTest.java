import ai.ingobia.voice.Mistake;
import ai.ingobia.voice.TextEngine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Row 54: the kinds of human mistake, each one labelled with what it is and whether this engine can reach it.
 *
 * <p>Every case is a pair: what the recogniser handed over, and what he meant. The label is the kind a person
 * would give the pair, not what the engine happened to do with it. Two questions are answered separately and
 * the test asserts both:
 *
 * <ul>
 *   <li>does the classifier name the same kind a person would, and does it put that kind on the right side of
 *       the line (in reach, needs grammar, needs another tool, must not be touched)?</li>
 *   <li>does the engine actually fix it? That number is printed, not asserted: a kind out of reach is a correct
 *       answer, and a fix we do not make is data about the field rather than a test failure.</li>
 * </ul>
 *
 * <p>The last block prints the ranking and the two ways {@link Mistake.Finding#inRules} can disagree with the
 * engine, so the classifier's own error is visible in the same run as the numbers it produces.
 */
public class MistakeTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    /** heard, what he meant, the kind, the reach. */
    static final String[][] CASES = {
            // 1-8: correct sentences. The corrector must not touch them, and there is nothing to classify.
            {"افتح واتساب", "افتح واتساب", "NOTHING", "NOTHING_TO_FIX"},
            {"كلم محمود", "كلم محمود", "NOTHING", "NOTHING_TO_FIX"},
            {"ابعت واتس لمحمود يقول انا في الطريق", "ابعت واتس لمحمود يقول انا في الطريق", "NOTHING", "NOTHING_TO_FIX"},
            {"انشر حاله صلي علي النبي", "انشر حاله صلي علي النبي", "NOTHING", "NOTHING_TO_FIX"},
            {"شغل اغنيه نور", "شغل اغنيه نور", "NOTHING", "NOTHING_TO_FIX"},
            {"فكرني بكره الصبح", "فكرني بكره الصبح", "NOTHING", "NOTHING_TO_FIX"},
            {"احسب خمسه وعشرين في اربعه", "احسب خمسه وعشرين في اربعه", "NOTHING", "NOTHING_TO_FIX"},
            {"اتصل علي ماما", "اتصل علي ماما", "NOTHING", "NOTHING_TO_FIX"},
            // 9-12: the same words spelled differently. The fold already covers these, so nothing is missing.
            {"شغل اغنيه نور", "شغل اغنية نور", "NORMALISED", "NOTHING_TO_FIX"},
            {"انشر حالة صلي على النبي", "انشر حاله صلي علي النبي", "NORMALISED", "NOTHING_TO_FIX"},
            {"كلم محمـود", "كلم محمود", "NORMALISED", "NOTHING_TO_FIX"},
            {"افتح الخرايط", "افتح الخرائط", "NORMALISED", "NOTHING_TO_FIX"},
            // 13-22: one letter inside a word.
            {"افتح الكاميره", "افتح الكاميرا", "SPELLING_LETTER", "IN_REACH"},
            {"شغل انستقرام", "شغل انستجرام", "SPELLING_LETTER", "IN_REACH"},
            {"افتح فسبوك", "افتح فيسبوك", "SPELLING_LETTER", "IN_REACH"},
            {"افتح وتساب", "افتح واتساب", "SPELLING_LETTER", "IN_REACH"},
            {"افتح واتسب", "افتح واتساب", "SPELLING_LETTER", "IN_REACH"},
            {"افتح فيسبك", "افتح فيسبوك", "SPELLING_LETTER", "IN_REACH"},
            {"افتح يوتوب", "افتح يوتيوب", "SPELLING_LETTER", "IN_REACH"},
            {"افتح واتسابب", "افتح واتساب", "SPELLING_LETTER", "IN_REACH"},
            {"ابعت واتس محمود", "ابعت واتس لمحمود", "PROTECTED_TOUCHED", "MUST_NOT_TOUCH"},
            {"شغل اغنيه نر", "شغل اغنيه نور", "SPELLING_LETTER", "IN_REACH"},
            // 23-25: two neighbours swapped.
            {"افتح يوتويب", "افتح يوتيوب", "SPELLING_TRANSPOSE", "IN_REACH"},
            {"شغل اغينه نور", "شغل اغنيه نور", "SPELLING_TRANSPOSE", "IN_REACH"},
            {"افتح واتاسب", "افتح واتساب", "SPELLING_TRANSPOSE", "IN_REACH"},
            // 26-30: one written token that should have been two words.
            {"شغلاغنيه", "شغل اغنيه", "SPLIT", "IN_REACH"},
            {"افتحفيسبوك", "افتح فيسبوك", "SPLIT", "IN_REACH"},
            {"ابعتواتس لمحمود", "ابعت واتس لمحمود", "SPLIT", "IN_REACH"},
            {"كلممحمود", "كلم محمود", "SPLIT", "IN_REACH"},
            {"افتحواتساب", "افتح واتساب", "SPLIT", "IN_REACH"},
            // 31-33: two written tokens that should have been one word.
            {"فيس بوك", "فيسبوك", "GLUE", "IN_REACH"},
            {"واتس اب", "واتساب", "GLUE", "IN_REACH"},
            {"افتح يوتي وب", "افتح يوتيوب", "GLUE", "IN_REACH"},
            // 34-36: the boundary moved across a clitic.
            {"ابعت واتس ل محمود", "ابعت واتس لمحمود", "CLITIC", "IN_REACH"},
            {"افتح ال واتساب", "افتح الواتساب", "CLITIC", "IN_REACH"},
            {"شغل ال اغنيه", "شغل الاغنيه", "CLITIC", "IN_REACH"},
            // 37-38: a different word where the right one was meant.
            {"افتح الفيس", "افتح فيسبوك", "WORD_CHOICE", "NEEDS_GRAMMAR"},
            {"افتح الواتس", "افتح واتساب", "WORD_CHOICE", "NEEDS_GRAMMAR"},
            // 39-41: a whole word missing or added.
            {"ابعت واتس لمحمود يقول في الطريق", "ابعت واتس لمحمود يقول انا في الطريق", "WORD_MISSING", "NEEDS_GRAMMAR"},
            {"ابعت واتس لمحمود يقول انا كمان في الطريق", "ابعت واتس لمحمود يقول انا في الطريق", "WORD_MISSING", "NEEDS_GRAMMAR"},
            {"افتح واتساب كلم محمود", "افتح واتساب", "WORD_MISSING", "NEEDS_GRAMMAR"},
            // 42-43: the same words in another order.
            {"محمود كلم", "كلم محمود", "WORD_ORDER", "NEEDS_GRAMMAR"},
            {"واتساب افتح", "افتح واتساب", "WORD_ORDER", "NEEDS_GRAMMAR"},
            // 44-45: a number said as words against a digit.
            {"احسب خمسه وعشرين في اربعه", "احسب 25 في 4", "NUMBER_FORM", "NEEDS_ANOTHER_TOOL"},
            {"نبهني الساعه سته", "نبهني الساعه 6", "NUMBER_FORM", "NEEDS_ANOTHER_TOOL"},
            // 46-48: a name, a number or a recipient that changed. No correction may do this.
            {"كلم محمور", "كلم محمود", "PROTECTED_TOUCHED", "MUST_NOT_TOUCH"},
            {"طفي النور 10", "طفي النور 12", "PROTECTED_TOUCHED", "MUST_NOT_TOUCH"},
            {"كلم محمد", "كلم محمود", "PROTECTED_TOUCHED", "MUST_NOT_TOUCH"},
            // 49-50: two mistakes in one span, which this classifier does not name.
            {"افتحاليوتيب", "افتح يوتيب", "UNEXPLAINED", "UNCLASSIFIED"},
            {"شغلالواتساب", "شغل واتساب", "UNEXPLAINED", "UNCLASSIFIED"}
    };

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        List<Mistake.Finding> findings = new ArrayList<Mistake.Finding>();
        List<Boolean> fixedList = new ArrayList<Boolean>();
        Map<String, int[]> perKind = new LinkedHashMap<String, int[]>();   // {cases, fixed, predicted}
        int fixed = 0, predicted = 0, over = 0, under = 0;

        for (int k = 0; k < CASES.length; k++) {
            String heard = CASES[k][0], want = CASES[k][1];
            Mistake.Finding f = Mistake.classify(heard, want, e, null);
            String out = e.correct(heard);
            boolean ok = out.equals(want);
            if (ok) fixed++;

            t(f.kind.name().equals(CASES[k][2]),
                    "kind " + CASES[k][2] + ": «" + heard + "» (got " + f.kind + ")");
            t(f.reach.name().equals(CASES[k][3]),
                    "reach " + CASES[k][3] + ": «" + heard + "» (got " + f.reach + ")");
            t(f.reach == Mistake.reachOf(f.kind), "reach is the one place it is decided: " + f.kind);
            if (f.kind == Mistake.Kind.NOTHING || f.kind == Mistake.Kind.NORMALISED) {
                t(out.equals(heard), "a correct sentence is never rewritten: «" + heard + "»");
            }
            if (f.kind == Mistake.Kind.PROTECTED_TOUCHED) {
                t(f.reach == Mistake.Reach.MUST_NOT_TOUCH, "a protected token is never a correction target");
            }
            boolean changeExpected = f.kind != Mistake.Kind.NOTHING && f.kind != Mistake.Kind.NORMALISED;
            if (f.inRules) predicted++;
            if (changeExpected && f.inRules && !ok) over++;
            if (changeExpected && !f.inRules && ok) under++;

            int[] row = perKind.get(f.kind.name());
            if (row == null) { row = new int[3]; perKind.put(f.kind.name(), row); }
            row[0]++;
            if (ok) row[1]++;
            if (f.inRules) row[2]++;
            findings.add(f);
            fixedList.add(Boolean.valueOf(ok));
        }

        t(CASES.length >= 40, "at least forty sentences with deliberate errors: " + CASES.length);
        t(over + under <= 3, "the classifier's own prediction is close to the engine: over " + over
                + ", under " + under + " of " + predicted + " predicted");

        // the ranking, which is the number row 54 asked for
        System.out.println();
        System.out.println("KIND                         CASES  FIXED  RULES-SAY-YES  REACH");
        List<Mistake.Kind> order = new ArrayList<Mistake.Kind>();
        for (String name : perKind.keySet()) order.add(Mistake.Kind.valueOf(name));
        for (int i = 0; i < order.size(); i++) {
            for (int j = i + 1; j < order.size(); j++) {
                if (perKind.get(order.get(j).name())[0] > perKind.get(order.get(i).name())[0]) {
                    Mistake.Kind tmp = order.get(i);
                    order.set(i, order.get(j));
                    order.set(j, tmp);
                }
            }
        }
        int inReachCases = 0, inReachFixed = 0, grammarCases = 0, grammarFixed = 0;
        for (Mistake.Kind kind : order) {
            int[] row = perKind.get(kind.name());
            System.out.println(String.format("%-28s %5d  %5d  %13d  %s",
                    kind, row[0], row[1], row[2], Mistake.reachOf(kind)));
            if (Mistake.reachOf(kind) == Mistake.Reach.IN_REACH) { inReachCases += row[0]; inReachFixed += row[1]; }
            if (Mistake.reachOf(kind) == Mistake.Reach.NEEDS_GRAMMAR
                    || Mistake.reachOf(kind) == Mistake.Reach.NEEDS_ANOTHER_TOOL) {
                grammarCases += row[0];
                grammarFixed += row[1];
            }
        }
        System.out.println();
        System.out.println("in reach:  " + inReachFixed + " of " + inReachCases + " fixed");
        System.out.println("out of reach (grammar or another tool): " + grammarFixed + " of " + grammarCases + " fixed");
        System.out.println("all cases: " + fixed + " of " + CASES.length + " fixed");

        // why the in-reach cases were still not fixed: the engine's own gates, counted rather than described
        Map<String, Integer> blocked = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < findings.size(); i++) {
            Mistake.Finding f = findings.get(i);
            if (f.reach != Mistake.Reach.IN_REACH || fixedList.get(i).booleanValue()) continue;
            String reason;
            if (f.why.indexOf("already knows the heard word") >= 0) reason = "the corpus already has what was heard as a word";
            else if (f.why.indexOf("glued form") >= 0) reason = "the corpus has the glued form as a word";
            else if (f.why.indexOf("one half is a word already") >= 0) reason = "the join would swallow a word the corpus knows";
            else if (f.why.indexOf("< 50") >= 0) reason = "the replacement is too rare for the bar";
            else if (f.why.indexOf("added letter") >= 0) reason = "an added letter in a long token: the index cannot see it";
            else if (f.why.indexOf("not a word") >= 0) reason = "one half of the split is not a word";
            else if (f.why.indexOf("outside") >= 0) reason = "the token is too short or too long to touch";
            else reason = "the sentence score refused a legal change";
            Integer n = blocked.get(reason);
            blocked.put(reason, Integer.valueOf(n == null ? 1 : n.intValue() + 1));
        }
        System.out.println();
        System.out.println("why an in-reach case was still not fixed:");
        for (Map.Entry<String, Integer> en : blocked.entrySet()) {
            System.out.println("  " + en.getValue() + "  " + en.getKey());
        }
        System.out.println();
        t(inReachCases > 0 && inReachFixed > 0, "the in-reach kinds are the ones the engine actually fixes");
        t(grammarFixed == 0, "nothing out of reach is fixed by the corrector: " + grammarFixed);

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
