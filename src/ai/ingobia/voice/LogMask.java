package ai.ingobia.voice;

/**
 * What he copies out of the log leaves the phone, so the sentence he spoke never goes with it. The trail
 * keeps the full sentence for diagnosis, and the copied log shows its length and the command it produced
 * instead: «الصوت سمع: 34 حرفًا → WA_MESSAGE». The screen he reads always shows the whole sentence.
 * Nothing here tries to recognise the body by its words, so no phrasing can slip past it.
 */
public final class LogMask {

    private LogMask() { }

    private static final String HEARD = "الصوت سمع: ";
    private static final String TYPED = "كتبت: ";
    private static final String SEP = " · ";

    /** «الصوت سمع: 34 حرفًا → WA_MESSAGE»: the shape of the command, never the words. */
    public static String mask(String line) {
        if (line == null || line.length() == 0) return line;
        if (line.startsWith(HEARD)) return summary(line.substring(HEARD.length()), HEARD);
        if (line.startsWith(TYPED)) return summary(line.substring(TYPED.length()), TYPED);
        return line;
    }

    private static String summary(String rest, String prefix) {
        String type = "";
        int at = rest.lastIndexOf(SEP);
        if (at >= 0) {
            type = rest.substring(at + SEP.length()).trim();
            rest = rest.substring(0, at);
        }
        String text = rest.trim();
        StringBuilder sb = new StringBuilder(prefix).append(text.length()).append(" حرفًا");
        if (type.length() > 0) sb.append(" → ").append(type);
        return sb.toString();
    }

    /** Every line of a log, masked where it must be, unchanged where it must not. */
    public static String maskAll(String all) {
        if (all == null || all.length() == 0) return all;
        String[] lines = all.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append('\n');
            sb.append(mask(lines[i]));
        }
        return sb.toString();
    }
}
