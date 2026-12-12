package ai.ingobia.voice;

/**
 * «لأ» said straight after a command that went wrong. That one word is the only correction the app needs
 * to hear: it means the last thing it did was not what he wanted, and whatever it learned from that
 * command must lose.
 *
 * A correction may carry the right request in the same breath («لأ، افتح الفيسبوك»), and then that request
 * is run as an ordinary command with the ordinary confirmation in front of it. Nothing here acts.
 *
 * One thing it must never do: read a refusal as a correction. «لا تكلم محمود» is him saying no to something,
 * and reading the «لا» as a correction and the rest as the next command offered to call the man he had just
 * refused to call, while unlearning the command before it. So «لا» and «لأ» are corrections only when they
 * stand alone or are followed by a break he dictated («لأ، …»); with words running straight on, the sentence is
 * a refusal: nothing unlearns, nothing runs, and nothing appears for him to confirm.
 */
public final class Correction {

    /** The words that mean "that was wrong", as he would actually say them. */
    private static final String[] WORDS = {
            // «لأ مش ده» is not listed: «لأ» matches first and a negation with words running on is a refusal, so
            // the longer phrase could never fire. «مش ده» alone still corrects. See CORRECTION-RESIDUALS.md.
            "لأ", "لا", "مش ده", "مش كده", "مش صح", "غلط", "مش قصدي", "قصدي"
    };

    /** The two words that are also how he says "don't". A negation is never a correction when words follow. */
    private static final String[] NEGATIONS = { "لا", "لأ" };

    private Correction() { }

    public static final class Said {
        public final boolean correction;
        /** True when he said no and meant it: nothing unlearns, nothing runs. */
        public final boolean refusal;
        public final String rest;      // what he said after the correction word, or ""
        Said(boolean correction, String rest) { this(correction, false, rest); }
        Said(boolean correction, boolean refusal, String rest) {
            this.correction = correction;
            this.refusal = refusal;
            this.rest = rest == null ? "" : rest;
        }
    }

    /** True when the whole sentence is only a correction, with nothing to run afterwards. */
    public static Said parse(String said) {
        String raw = said == null ? "" : said.trim();
        if (raw.length() == 0) return new Said(false, "");
        String norm = NameSlot.norm(Normalize.of(raw));
        for (int i = 0; i < WORDS.length; i++) {
            String w = NameSlot.norm(Normalize.of(WORDS[i]));
            if (w.length() == 0) continue;
            if (norm.equals(w)) return new Said(true, "");
            if (norm.startsWith(w + " ") || norm.startsWith(w + "،")) {
                // the correction may be one word or two («مش ده»): strip exactly as many as it has
                String rest = stripWords(raw, w.split(" ").length);
                if (isNegation(w) && !breakAfter(raw, WORDS[i])) {
                    // «لا تكلم محمود» runs straight on, so the word is his no and not a correction
                    return new Said(false, true, "");
                }
                return new Said(true, rest);
            }
        }
        return new Said(false, "");
    }

    private static boolean isNegation(String folded) {
        for (int i = 0; i < NEGATIONS.length; i++) {
            if (NameSlot.norm(Normalize.of(NEGATIONS[i])).equals(folded)) return true;
        }
        return false;
    }

    /**
     * True when a break he dictated follows the word, «لأ، افتح الفيسبوك». That is the one case where a
     * negation word is read as a correction: he closed the sentence before saying what he wants instead.
     */
    private static boolean breakAfter(String raw, String word) {
        String s = raw == null ? "" : raw.trim();
        String w = word == null ? "" : word.trim();
        if (w.length() == 0 || !s.startsWith(w)) return false;
        int i = w.length();
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        if (i >= s.length()) return false;
        char c = s.charAt(i);
        return c == '\u060c' || c == ',' || c == ';' || c == '\u061b';
    }

    /** The sentence without the correction words at its front, however many of them there are. */
    private static String stripWords(String raw, int count) {
        String s = raw.trim();
        int i = 0;
        for (int n = 0; n < count; n++) {
            while (i < s.length() && !Character.isWhitespace(s.charAt(i)) && s.charAt(i) != '،' && s.charAt(i) != ',') i++;
            while (i < s.length() && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == '،' || s.charAt(i) == ',')) i++;
        }
        return s.substring(i).trim();
    }

    /** What he hears when a correction lands and there is nothing to run afterwards. */
    public static String learnedLine() {
        return "تمام — شلت اللي اتعلمته غلط";
    }

    /** What he hears when he said no: it says what did not happen, and asks nothing of him. */
    public static String refusedLine() {
        return "تمام — مش هعمل حاجة";
    }
}
