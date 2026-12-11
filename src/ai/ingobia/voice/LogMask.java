package ai.ingobia.voice;

/**
 * The transcript line is the most useful thing in a report and the most private thing in a log: he
 * forwards «كل اللوج» to me, and the sentence he dictated may be a message to someone. So the copied
 * log keeps the shape of the command and drops the free text after a send or status verb. The screen
 * still shows the whole sentence.
 */
public final class LogMask {

    private LogMask() { }

    /** Where the dictated body starts, in the order the parser uses them. */
    private static final String[] BODY = {
            "بتقول فيها", "بتقول", "بتبعت", "رسالة", "حالة", "قول", "بتكتب", "مكتوب فيها"
    };

    /** True when the line is a transcript of what he said, so its tail is his words, not ours. */
    private static boolean isTranscript(String line) {
        return line.startsWith("الصوت سمع:") || line.startsWith("سمعت:") || line.contains("سمعت: ");
    }

    /** The line as it may leave the phone: the command shape survives, the dictated body becomes «…». */
    public static String mask(String line) {
        if (line == null || line.length() == 0) return line;
        if (!isTranscript(line)) return line;
        int at = -1;
        int len = 0;
        for (int i = 0; i < BODY.length; i++) {
            int k = line.indexOf(BODY[i]);
            if (k >= 0 && (at < 0 || k < at)) { at = k; len = BODY[i].length(); }
        }
        if (at < 0) return line;
        return line.substring(0, at + len) + "…";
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
