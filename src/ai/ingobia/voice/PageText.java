package ai.ingobia.voice;

import java.util.List;

/**
 * The words on the screen, as one piece of text the mind can read and a claim can be checked against.
 *
 * <p>Two jobs, and the second is the reason this is separate from {@link PageView}. The mind needs the page's
 * own words to know what it is looking at. {@link Tour} needs a text that a claim's source can be found in, so
 * «where in the page did you read that» is a question with an answer rather than a courtesy.
 *
 * <p>What is taken: the text of things that are not buttons and not fields. A button's label is an action, not a
 * sentence, and mixing the two makes the page read like a list of commands. What is dropped is counted, because a
 * page whose text was mostly dropped is a page the mind is reading blind, and it should know that.
 */
public final class PageText {

    private PageText() { }

    /** How much of the page is carried. Enough to read, small enough to send. */
    public static final int MAX = 1800;

    public static String of(List<SafetyGate.Node> nodes) {
        return of(nodes, MAX);
    }

    public static String of(List<SafetyGate.Node> nodes, int max) {
        if (nodes == null || nodes.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        String last = "";
        int dropped = 0;
        for (int i = 0; i < nodes.size(); i++) {
            SafetyGate.Node n = nodes.get(i);
            if (n == null || !n.visible) continue;
            if (n.clickable || n.editable) continue;          // an action, not a sentence
            String t = PageView.clean(n.label);
            if (t.length() == 0) t = PageView.clean(n.desc);
            if (t.length() == 0) { dropped++; continue; }
            if (t.equals(last)) continue;                     // the same line repeated is the same line
            if (sb.length() + t.length() + 1 > max) { dropped++; continue; }
            if (sb.length() > 0) sb.append(' ');
            sb.append(t);
            last = t;
        }
        String out = sb.toString().trim();
        if (out.length() == 0) return "";
        return dropped > 0 ? out + " …" : out;
    }

    /** Whether a claim's source is actually in the page: the difference between reading and sounding right. */
    public static boolean has(String pageText, String phrase) {
        if (pageText == null || phrase == null) return false;
        String p = phrase.trim();
        if (p.length() == 0) return false;
        return pageText.contains(p);
    }
}
