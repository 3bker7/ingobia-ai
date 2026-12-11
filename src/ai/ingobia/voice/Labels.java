package ai.ingobia.voice;

/**
 * Matching a button on someone else's screen. WhatsApp writes «حالة», «الحالة ٣» and «أضف إلى الحالة»
 * for the same thing, so the match is word by word: the article is stripped, counters and punctuation
 * are dropped, and a word one letter off still counts. A sentence that merely mentions the word does not.
 */
public final class Labels {

    private Labels() { }

    static String fold(String raw) {
        if (raw == null) return "";
        return ArabicText.normText(raw).replaceAll("[0-9]+", " ").replaceAll("\\s+", " ").trim();
    }

    private static String bare(String word) {
        return word.startsWith("ال") && word.length() > 3 ? word.substring(2) : word;
    }

    /** One letter off a short word, two off a longer one: «حالات» still means «حالة». */
    static boolean close(String a, String b) {
        if (a.equals(b)) return true;
        int d = ArabicText.lev(a, b);
        int max = Math.max(a.length(), b.length());
        if (max <= 4) return d <= 1;
        if (max <= 7) return d <= 2;
        return d <= 3;
    }

    public static boolean hit(String raw, String[] wanted) {
        if (raw == null || wanted == null) return false;
        String folded = fold(raw);
        if (folded.length() == 0) return false;
        String[] words = folded.split(" ");
        String padded = " " + folded + " ";
        for (int i = 0; i < wanted.length; i++) {
            String c = fold(wanted[i]);
            if (c.length() == 0) continue;
            if (c.indexOf(' ') >= 0) {
                if (padded.contains(" " + c + " ")) return true;   // a whole phrase, matched as a phrase
                continue;
            }
            String cb = bare(c);
            for (int k = 0; k < words.length; k++) {
                String wb = bare(words[k]);
                if (wb.equals(cb)) return true;
                if (wb.length() >= 3 && cb.length() >= 3 && close(wb, cb)) return true;
            }
        }
        return false;
    }
}
