package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One pass in front of the classifier, and it needs no model: what he is asking for is the text from the
 * LAST request verb onwards, not the whole sentence.
 *
 * An old man does not say one short command. He says «يا ابني أنا عايز أروح عند بنتي النهاردة الصبح بدري
 * افتحلي الواتساب» and he corrects himself halfway with «لا لا» and «قصدي». Classifying the whole sentence
 * buries the request; classifying the tail finds it.
 *
 * The rule is the model agent's, ported as it was measured, and it fires in exactly two cases:
 *   - a correction marker is present («لا لا»، «لأ خلاص»، «مش كده»، «استنى»، «قصدي»), then the last clause
 *     after the last marker is the request; or
 *   - the sentence is nine words or longer AND carries a request verb, then the tail from the last request
 *     verb is the request.
 * A tail shorter than two words is not used: one word alone is too little to classify.
 *
 * Measured with the model on the sets it was trained away from: elderly speech 48 to 92.67, a sentence with a
 * correction in it 22 to 95.67, and every other set up slightly too. It changes nothing else: the sentence he
 * hears back, the log and the confirmation are still the whole thing he said.
 */
public final class Hybrid {

    /**
     * No regex flags, for the same reason EthicsRules has none: Pattern.UNICODE_CHARACTER_CLASS is 256, Android's
     * libcore rejects it ("Unsupported flags: 256"), and a static initializer that throws takes the class with it —
     * on the sentence path, from a desktop-green build (gate review, 21 December). The Unicode whitespace Python's
     * \s means is spelled out in WS instead.
     */
    private static final String WS = "[\\s\u00A0\u1680\u2000-\u200A\u202F\u205F\u3000]";
    private static final int FLAGS = 0;

    /** A request verb: the words that make a sentence a request for something rather than talk about it. */
    static final Pattern VERB = Pattern.compile(
            "(افتح|افتحلي|شغل|شغللي|كلم|كلملي|اتصل|رن|ابعت|ابعتلي|قول|قولي|دور|دورلي|ابحث|فكرني|ذكرني|نبهني"
                    + "|صحيلي|ضيف|اكتب|سجل|احسب|كام|علي|وطي|انشر|مؤقت|هات|وريني|فتح|نادي)",
            FLAGS);

    /** He is correcting himself: everything before this is not what he wants. */
    static final Pattern CORR = Pattern.compile("(لا لا|لأ خلاص|مش كده|استنى|قصدي)" + WS + "*،?" + WS + "*", FLAGS);

    /** Nine words is where the measurement says the whole sentence stops being the request. */
    public static final int LONG_WORDS = 9;

    private Hybrid() { }

    /** What the classifier should read. Never empty: when nothing fires it is the sentence itself. */
    public static String of(String sentence) {
        if (sentence == null) return "";
        if (!fired(sentence)) return sentence;
        String tail = lastVerb(sentence);
        return tail.length() == 0 ? sentence : tail;
    }

    /** Whether the rule changed anything, so the trail can say so instead of the change being silent. */
    public static boolean fired(String sentence) {
        if (sentence == null) return false;
        if (CORR.matcher(sentence).find()) return true;
        return VERB.matcher(sentence).find() && words(sentence) >= LONG_WORDS;
    }

    static int words(String s) {
        String t = s.trim();
        if (t.length() == 0) return 0;
        return t.split("\\s+").length;
    }

    /** The last clause after a correction marker, or the whole sentence when there is no marker. */
    static String lastClause(String s) {
        Matcher m = CORR.matcher(s);
        List<String> parts = new ArrayList<String>();
        int at = 0;
        while (m.find()) {
            String piece = s.substring(at, m.start());
            if (piece.trim().length() > 0) parts.add(piece.trim());
            at = m.end();
        }
        String last = s.substring(at);
        if (last.trim().length() > 0) parts.add(last.trim());
        return parts.isEmpty() ? s.trim() : parts.get(parts.size() - 1);
    }

    /** From the last request verb to the end, unless that leaves fewer than two words. */
    static String lastVerb(String s) {
        String clause = lastClause(s);
        Matcher m = VERB.matcher(clause);
        int start = -1;
        while (m.find()) start = m.start();
        if (start < 0) return clause;
        String tail = clause.substring(start).trim();
        return words(tail) >= 2 ? tail : clause;
    }
}
