package ai.ingobia.voice;

/**
 * «لأ» said straight after a command that went wrong. That one word is the only correction the app needs
 * to hear: it means the last thing it did was not what he wanted, and whatever it learned from that
 * command must lose.
 *
 * A correction may carry the right request in the same breath («لأ، افتح الفيسبوك»), and then that request
 * is run as an ordinary command with the ordinary confirmation in front of it. Nothing here acts.
 */
public final class Correction {

    /** The words that mean "that was wrong", as he would actually say them. */
    private static final String[] WORDS = {
            "لأ", "لا", "لأ مش ده", "مش ده", "مش كده", "مش صح", "غلط", "مش قصدي", "قصدي"
    };

    private Correction() { }

    public static final class Said {
        public final boolean correction;
        public final String rest;      // what he said after the correction word, or ""
        Said(boolean correction, String rest) {
            this.correction = correction;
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
                return new Said(true, rest);
            }
        }
        return new Said(false, "");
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
}
