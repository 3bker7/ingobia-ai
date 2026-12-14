package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What kind of mistake a (heard, corrected) pair is, and whether this engine could ever reach it.
 *
 * <p>Why this exists: the corrector knows how to repair some shapes and not others, and until the shapes are
 * named and counted, every fix and every miss is the same anecdote. Plan row 54 asks for the kinds ranked by
 * how often they occur, each one marked reachable or not, so a kind we cannot reach is labelled rather than
 * half-fixed. This class is the naming half: it reads the pair and says which kind it is.
 *
 * <p>It is built only from what the engine already computes. There is no second model, no network call and no
 * grammar table: the answer comes from the shipped lexicon ({@link TextEngine#count}), the fold
 * ({@link TextEngine#fold}), the bounded distance ({@link TextEngine#dist}), the affix test
 * ({@link TextEngine#affixed}), the proclitic list ({@link TextEngine#isProclitic}) and the protection rules
 * ({@link Protect}). Reach is decided from the engine's own constants, so the label cannot drift away from what
 * the code does without the constants changing.
 *
 * <p>Two different questions are answered separately, and mixing them is how this kind of report goes wrong:
 *
 * <ul>
 *   <li><b>Reach</b> is a property of the kind: a spelling change is a thing the lexicon and the distance can
 *       reach, a word chosen wrongly in a grammatical sentence is not. It does not depend on this sentence.</li>
 *   <li><b>inRules</b> is a property of the instance: whether the engine's own conditions would allow this
 *       particular change. A spelling mistake can be in reach as a kind and still be blocked here, for instance
 *       when the corpus already carries the misspelling as a word of its own with a count of four. The engine
 *       then keeps it, correctly by its own rules and wrongly by the user's.</li>
 * </ul>
 *
 * <p>Nothing here corrects anything. It reads two sentences and returns a label.
 */
public final class Mistake {

    /** The kinds of human mistake this app meets. The order is the order the report lists them in. */
    public enum Kind {
        /** The same sentence: nothing happened. */
        NOTHING,
        /** The same words spelled differently: ة/ه, أ/ا, ى/ي, tatweel. Not a mistake at all. */
        NORMALISED,
        /** One letter substituted, inserted or dropped inside a word. */
        SPELLING_LETTER,
        /** Two neighbouring letters swapped. */
        SPELLING_TRANSPOSE,
        /** One written token that should have been two words. */
        SPLIT,
        /** Two written tokens that should have been one word. */
        GLUE,
        /** The boundary moved across a clitic: «لمحمود» and «ل محمود», «الواتساب» and «ال واتساب». */
        CLITIC,
        /** A real word in place of the real word: a dialect variant, or a homophone the engine knows both of. */
        WORD_CHOICE,
        /** A whole word dropped or added, with everything else in order. */
        WORD_MISSING,
        /** The same words in a different order. */
        WORD_ORDER,
        /** A number said as words where a digit was meant, or the other way round. */
        NUMBER_FORM,
        /** A name, a number, a negation or a recipient that was changed. This must never happen. */
        PROTECTED_TOUCHED,
        /** A change this classifier cannot place. Reported as such rather than forced into a kind. */
        UNEXPLAINED
    }

    /** Whether the engine can reach this kind at all. A kind out of reach is a correct answer, not a gap. */
    public enum Reach {
        /** Nothing to do: the pair is the same sentence, or the same words spelled differently. */
        NOTHING_TO_FIX,
        /** Reachable with the word lists, the fold and the bounded distance we already ship. */
        IN_REACH,
        /** Needs grammar: agreement, a chosen word, a missing word, an order. We have no grammar. */
        NEEDS_GRAMMAR,
        /** Reachable only by a different component (the number reader), not by the corrector. */
        NEEDS_ANOTHER_TOOL,
        /** The engine must leave this alone. A change here is a defect, not a fix. */
        MUST_NOT_TOUCH,
        /** This classifier could not place it. */
        UNCLASSIFIED
    }

    /** One classified change: what kind, how far it can be reached, and what the engine's own rules say. */
    public static final class Finding {
        public final Kind kind;
        public final Reach reach;
        /** Token index where the two sentences first differ. */
        public final int at;
        /** What was heard there, as one string (a span may be two tokens). */
        public final String heard;
        /** What the correction has there. */
        public final String fixed;
        /** Whether the engine's own conditions would allow this change, as the engine computes them. */
        public final boolean inRules;
        /** One line with the numbers behind {@link #inRules}, or the reason the kind is out of reach. */
        public final String why;

        Finding(Kind kind, int at, String heard, String fixed, boolean inRules, String why) {
            this.kind = kind;
            this.reach = reachOf(kind);
            this.at = at;
            this.heard = heard == null ? "" : heard;
            this.fixed = fixed == null ? "" : fixed;
            this.inRules = inRules;
            this.why = why == null ? "" : why;
        }

        public String line() {
            return kind + " (" + reach + ") at " + at + ": «" + heard + "» -> «" + fixed + "»"
                    + (inRules ? " · engine rules allow it" : " · engine rules refuse it") + " · " + why;
        }
    }

    private Mistake() { }

    /** The reach of a kind, decided once here so every caller gets the same answer. */
    public static Reach reachOf(Kind k) {
        if (k == null) return Reach.UNCLASSIFIED;
        switch (k) {
            case NOTHING:
            case NORMALISED:
                return Reach.NOTHING_TO_FIX;
            case SPELLING_LETTER:
            case SPELLING_TRANSPOSE:
            case SPLIT:
            case GLUE:
            case CLITIC:
                return Reach.IN_REACH;
            case WORD_CHOICE:
            case WORD_MISSING:
            case WORD_ORDER:
                return Reach.NEEDS_GRAMMAR;
            case NUMBER_FORM:
                return Reach.NEEDS_ANOTHER_TOOL;
            case PROTECTED_TOUCHED:
                return Reach.MUST_NOT_TOUCH;
            default:
                return Reach.UNCLASSIFIED;
        }
    }

    /** Classify one pair. {@code engine} may be null, in which case the reach rules cannot be checked. */
    public static Finding classify(String heard, String corrected, TextEngine engine, DeviceWords device) {
        String h = IngobiaModel.norm(heard == null ? "" : heard);
        String c = IngobiaModel.norm(corrected == null ? "" : corrected);
        if (h.equals(c)) {
            boolean spelledDifferently = heard != null && corrected != null
                    && !heard.trim().equals(corrected.trim());
            return new Finding(spelledDifferently ? Kind.NORMALISED : Kind.NOTHING, 0, h, c, false,
                    spelledDifferently
                            ? "the same words spelled differently (ة/ه, أ/ا, ى/ي, tatweel): the fold already covers it"
                            : "the same sentence");
        }
        String[] hs = h.length() == 0 ? new String[0] : h.split(" ");
        String[] cs = c.length() == 0 ? new String[0] : c.split(" ");
        int n = Math.min(hs.length, cs.length);
        int i = 0;
        while (i < n && hs[i].equals(cs[i])) i++;
        if (i == n) {
            // one sentence is the other plus whole words at the end: a word dropped or added
            String extra = hs.length > cs.length ? hs[i] : cs[i];
            return new Finding(Kind.WORD_MISSING, i, hs.length > cs.length ? extra : "", 
                    cs.length > hs.length ? extra : "", false,
                    "a whole word " + (hs.length > cs.length ? "dropped" : "added") + " at the end; needs syntax");
        }

        String hw = hs[i], cw = cs[i];

        // a protected token changed: this is never a fix, whatever the reason
        if (device != null || engine != null) {
            String why = Protect.why(hs, i, device);
            if (why.length() > 0) {
                return new Finding(Kind.PROTECTED_TOUCHED, i, hw, cw, false,
                        "the two sides differ on a token protected as «" + why
                                + "»: no correction may touch it");
            }
        }

        // one token became two, or two became one
        if (i + 1 < cs.length && hw.equals(cs[i] + cs[i + 1])) {
            boolean clitic = TextEngine.isProclitic(cs[i]) || TextEngine.isProclitic(cs[i + 1]);
            return split(clitic ? Kind.CLITIC : Kind.SPLIT, i, hw, cs[i], cs[i + 1], engine);
        }
        if (i + 1 < hs.length && cw.equals(hs[i] + hs[i + 1])) {
            boolean clitic = TextEngine.isProclitic(hs[i]) || TextEngine.isProclitic(hs[i + 1]);
            return glue(clitic ? Kind.CLITIC : Kind.GLUE, i, hs[i], hs[i + 1], cw, engine);
        }

        // the same words in another order, before the one-token rules can call two of them a word choice
        if (sameWords(hs, cs)) {
            return new Finding(Kind.WORD_ORDER, i, hw, cw, false,
                    "the same words in another order; needs syntax");
        }

        // a number said as words against a digit
        if (Protect.number(hw) != Protect.number(cw)) {
            return new Finding(Kind.NUMBER_FORM, i, hw, cw, false,
                    "a numeral on one side and a word on the other; the corrector has no numeral reader");
        }

        // one token against one token
        int d = TextEngine.dist(hw, cw, 3);
        boolean hKnown = engine != null && engine.count(hw) >= TextEngine.MIN;
        boolean cKnown = engine != null && engine.count(cw) >= TextEngine.MIN;

        if (d == 1 && transposed(hw, cw)) {
            return spelling(Kind.SPELLING_TRANSPOSE, i, hw, cw, d, engine);
        }
        if (d == 1) {
            return spelling(Kind.SPELLING_LETTER, i, hw, cw, d, engine);
        }
        if (d == 2 && !(hKnown && cKnown)) {
            // letter damage, even when it is further than the engine can reach: the kind is still spelling
            return spelling(Kind.SPELLING_LETTER, i, hw, cw, d, engine);
        }

        // a whole word missing or added, checked before the word-choice rules: if skipping one token makes the
        // rest of the sentence line up exactly, that is stronger evidence than two tokens looking different
        if (i + 1 < hs.length && aligns(hs, i + 1, cs, i)) {
            return new Finding(Kind.WORD_MISSING, i, hw, "", false,
                    "a whole word dropped; needs syntax to know it is missing");
        }
        if (i + 1 < cs.length && aligns(hs, i, cs, i + 1)) {
            return new Finding(Kind.WORD_MISSING, i, "", cw, false,
                    "a whole word added; needs syntax to know it does not belong");
        }

        if (hKnown && cKnown) {
            return new Finding(Kind.WORD_CHOICE, i, hw, cw, false,
                    "both are words the corpus knows (" + engine.count(hw) + " and " + engine.count(cw)
                            + "); choosing between them needs meaning, not spelling");
        }
        if (d <= 3) {
            return new Finding(Kind.WORD_CHOICE, i, hw, cw, false,
                    "distance " + d + " between two whole words; a rewrite at that distance is a different word");
        }
        return new Finding(Kind.UNEXPLAINED, i, hw, cw, false,
                "no shape in this classifier accounts for this pair");
    }

    /** One token that should have been two. Reachable when the engine's own split conditions hold. */
    private static Finding split(Kind kind, int at, String whole, String a, String b, TextEngine engine) {
        if (engine == null) {
            return new Finding(kind, at, whole, a + " " + b, false, "no engine to check against");
        }
        int ca = engine.count(a), cb = engine.count(b);
        boolean lenOk = whole.length() >= 5;               // TextEngine.splitToken's floor
        // the split bar moved on 13 December: both halves must be words this app would use, not a fragment
        boolean halvesKnown = ca >= TextEngine.MIN_REWRITE_COUNT && cb >= TextEngine.MIN_REWRITE_COUNT
                && a.length() >= 3 && b.length() >= 3;
        boolean notAffixed = !engine.affixed(whole);       // an affixed form is recognition, not a repair
        boolean unknown = engine.count(whole) < TextEngine.MIN;   // a token the corpus knows is never split
        boolean inRules = lenOk && halvesKnown && notAffixed && unknown;
        String why = "length " + whole.length() + (lenOk ? " (>=5)" : " (<5, never split)")
                + ", halves " + ca + "/" + cb + (halvesKnown ? "" : " (one half is not a word)")
                + (unknown ? "" : ", the corpus has the glued form as a word (count " + engine.count(whole)
                        + "), so it is kept")
                + (notAffixed ? "" : ", the whole token reads as an affixed word")
                + (weakHalf(a, b, ca, cb) ? ", and one half is rare: this split is suspicious" : "");
        return new Finding(kind, at, whole, a + " " + b, inRules, why);
    }

    /** Two tokens that should have been one. */
    private static Finding glue(Kind kind, int at, String a, String b, String whole, TextEngine engine) {
        if (engine == null) {
            return new Finding(kind, at, a + " " + b, whole, false, "no engine to check against");
        }
        int ca = engine.count(a), cb = engine.count(b), cw = engine.count(whole);
        boolean bothUnknown = ca < TextEngine.MIN && cb < TextEngine.MIN;   // a known token is never joined
        boolean joinedKnown = cw >= TextEngine.MIN;
        boolean inRules = bothUnknown && joinedKnown && a.length() >= 2 && b.length() >= 2;
        String why = "halves " + ca + "/" + cb + (bothUnknown ? " (both unknown)" : " (one half is a word already)")
                + ", joined " + cw + (joinedKnown ? "" : " (the join is not a word)");
        return new Finding(kind, at, a + " " + b, whole, inRules, why);
    }

    /**
     * One letter, or two neighbours swapped, inside a word.
     *
     * <p>The reach here follows the engine's own mechanism rather than a general idea of spelling: candidates
     * come from a deletion index over the hot tier, plus exact edit-1 variants for tokens of {@link
     * TextEngine#SHORT} characters or fewer. That asymmetry decides what a long token can and cannot be
     * repaired from, and it is why the four letter shapes below are not equally reachable.
     */
    private static Finding spelling(Kind kind, int at, String heard, String fixed, int d, TextEngine engine) {
        if (engine == null) {
            return new Finding(kind, at, heard, fixed, false, "no engine to check against");
        }
        int hc = engine.count(heard), cc = engine.count(fixed);
        boolean known = hc >= TextEngine.MIN;            // a token the corpus knows is never rewritten
        boolean affixed = engine.affixed(heard);
        boolean lenOk = heard.length() >= TextEngine.MIN && heard.length() <= TextEngine.LONG;
        boolean shortTok = heard.length() <= TextEngine.SHORT;
        int max = heard.length() <= 3 ? 1 : (shortTok ? 2 : 1);
        boolean distOk = d <= max;
        boolean common = cc >= TextEngine.MIN_REWRITE_COUNT;   // the bar that stops a rare word winning
        boolean foldDiffers = !TextEngine.fold(heard).equals(TextEngine.fold(fixed));
        // a long token is only ever reached through the deletion index: a substitution and a dropped letter
        // share a deletion key with the intended word, an added letter and a swap do not
        boolean shapeOk = shortTok || heard.length() <= fixed.length();
        boolean inRules = !known && !affixed && lenOk && distOk && common && foldDiffers && shapeOk;
        StringBuilder why = new StringBuilder();
        why.append("distance ").append(d);
        why.append(", heard count ").append(hc);
        if (known) {
            why.append(" (the corpus already knows the heard word, so the engine never rewrites it)");
        }
        if (affixed) why.append(", reads as an affixed word");
        if (!lenOk) why.append(", length ").append(heard.length()).append(" outside ").append(TextEngine.MIN)
                .append('-').append(TextEngine.LONG);
        if (!distOk) why.append(", too many edits for a token of ").append(heard.length());
        if (!shapeOk) why.append(", an added letter in a long token: the deletion index only reaches words "
                + "that are longer than what was heard");
        if (!common) why.append(", the corrected word has count ").append(cc).append(" < ")
                .append(TextEngine.MIN_REWRITE_COUNT);
        if (!foldDiffers) why.append(", the two fold to the same word");
        return new Finding(kind, at, heard, fixed, inRules, why.toString());
    }

    /** A swapped neighbouring pair, which is one edit and a recogniser's most common slip inside a word. */
    static boolean transposed(String a, String b) {
        if (a.length() != b.length()) return false;
        int first = -1, second = -1;
        for (int i = 0; i < a.length(); i++) {
            if (a.charAt(i) == b.charAt(i)) continue;
            if (first < 0) first = i; else if (second < 0) second = i; else return false;
        }
        return first >= 0 && second == first + 1 && a.charAt(first) == b.charAt(second)
                && a.charAt(second) == b.charAt(first);
    }

    /** Whether the two token lists line up from the given positions to the end. */
    static boolean aligns(String[] hs, int i, String[] cs, int j) {
        while (i < hs.length && j < cs.length) {
            if (!hs[i].equals(cs[j])) return false;
            i++;
            j++;
        }
        return i == hs.length && j == cs.length;
    }

    /** Whether the two lists hold the same tokens in some order. */
    static boolean sameWords(String[] hs, String[] cs) {
        if (hs.length != cs.length) return false;
        String[] a = hs.clone(), b = cs.clone();
        Arrays.sort(a);
        Arrays.sort(b);
        for (int i = 0; i < a.length; i++) if (!a[i].equals(b[i])) return false;
        return true;
    }

    /**
     * Whether a split rests on a half the corpus barely has, or on a bare proclitic. The engine's own bar is a
     * count of three, and a split through «الف» + «سبوك» passes it; this is the flag that says the split was
     * allowed and is still not a word.
     */
    private static boolean weakHalf(String a, String b, int ca, int cb) {
        if (a.length() <= 3 && TextEngine.isProclitic(a)) return true;
        if (b.length() <= 3 && TextEngine.isProclitic(b)) return true;
        return ca < TextEngine.MIN_REWRITE_COUNT || cb < TextEngine.MIN_REWRITE_COUNT;
    }

    /** How many of each kind, in the order the kinds are declared. */
    public static Map<Kind, Integer> tally(List<Finding> findings) {
        Map<Kind, Integer> m = new LinkedHashMap<Kind, Integer>();
        for (Kind k : Kind.values()) m.put(k, Integer.valueOf(0));
        for (Finding f : findings) {
            Integer n = m.get(f.kind);
            m.put(f.kind, Integer.valueOf(n == null ? 1 : n.intValue() + 1));
        }
        return m;
    }

    /** The kinds present, most frequent first, ties in declaration order. For the report's ranking. */
    public static List<Kind> ranked(Map<Kind, Integer> tally) {
        List<Kind> out = new ArrayList<Kind>();
        for (Map.Entry<Kind, Integer> e : tally.entrySet()) {
            if (e.getValue().intValue() == 0) continue;
            int at = out.size();
            for (int i = 0; i < out.size(); i++) {
                if (tally.get(e.getKey()).intValue() > tally.get(out.get(i)).intValue()) { at = i; break; }
            }
            out.add(at, e.getKey());
        }
        return out;
    }
}
