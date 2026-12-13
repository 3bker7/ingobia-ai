package ai.ingobia.voice;

/**
 * The changes that would need grammar, refused instead of made.
 *
 * <p>Measured 13 December 2026, on the shipped sets: «صيدلية قريبة» came out as «صيدليه قريب», and «ممكن تبحثلي»
 * came out as «ممكن ابحثلي». Both are the corrector changing a word he said into a different word he did not say,
 * and neither is a spelling mistake: the first is a feminine form replaced by its masculine, the second is the
 * person of the verb moved from "you" to "me". We have no grammar knowledge, and the honest rule for a change that
 * needs grammar is to refuse it rather than to make it, even when the sentence scores better afterwards.
 *
 * <p>Two shapes, and each one is a whole word moving inside its own paradigm, which is why they can be named
 * without any grammar: a trailing feminine ه that is added or dropped («قريبه» against «قريب»), and two words that
 * differ in nothing but their first letter when that letter is a person prefix («تبحثلي» against «ابحثلي»).
 *
 * <p>What is deliberately not covered: a substitution at the feminine position («الكاميره» against «الكاميرا»).
 * That is a spelling error in a loanword, the letters are different rather than dropped, and refusing it would
 * lose a repair that is right. The line is drawn at the word being shortened or lengthened into another
 * inflection, not at the last letter changing.
 *
 * <p>Pure, and no table of grammar: two rules over the letters, so a difference in behaviour is a change in the
 * code rather than in a list.
 */
public final class Inflection {

    /** The four letters an Egyptian present-tense verb starts with for its person: أنا، أنت، هو، نحن. */
    static final String PERSON = "\u0627\u062A\u064A\u0646";

    /** The folded feminine marker: norm() turns ة into ه before anything here sees it. */
    static final String FEMININE = "\u0647";

    private Inflection() { }

    /** Why this change must not be made, or "" when it may be. */
    public static String why(String heard, String fixed) {
        if (heard == null || fixed == null || heard.equals(fixed)) return "";
        if (heard.equals(fixed + FEMININE) || fixed.equals(heard + FEMININE)) {
            return "the ending moves across the feminine ه, which is the same word in another gender";
        }
        if (heard.length() == fixed.length() && heard.length() > 1
                && heard.substring(1).equals(fixed.substring(1))
                && PERSON.indexOf(heard.charAt(0)) >= 0 && PERSON.indexOf(fixed.charAt(0)) >= 0) {
            return "the person of the verb moves (" + heard.charAt(0) + " to " + fixed.charAt(0) + ")";
        }
        return "";
    }

    /** Everything in one call, for the places that only want the answer. */
    public static boolean refuses(String heard, String fixed) { return why(heard, fixed).length() > 0; }
}
