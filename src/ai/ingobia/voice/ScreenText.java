package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The words on the screen, in the order a person reads them, for the reader to try before any engine.
 *
 * This is the first rung of the bill ladder: if the amount is already written on the screen, nothing needs to be
 * downloaded and nothing needs to be photographed. The same walk the app already does before a tap produces the
 * nodes, and this turns them into the text BillText reads.
 *
 * Three rules, because a screen is not a document:
 *  - reading order, not tree order: top to bottom, then left to right, so "الإجمالي" stays next to its number;
 *  - a password field is never read, and neither is a node the screen says is hidden;
 *  - a line repeated back to back is one line (headers and list cells repeat a lot).
 *
 * It is only ever called because he asked for it. Nothing here reads a screen on its own.
 */
public final class ScreenText {

    /** Enough words to mean something; below this the screen is called empty rather than guessed at. */
    public static final int MIN_CHARS = 3;

    private ScreenText() { }

    /** Does this sentence ask to read what is on the screen? */
    public static boolean asks(String heard) {
        String s = ArabicText.normText(heard == null ? "" : heard);
        if (s.length() == 0) return false;
        if (s.contains("اقرا اللي علي الشاشه") || s.contains("اقرالي اللي علي الشاشه")) return true;
        if (s.contains("اقرا الشاشه") || s.contains("اقرا الفاتوره") || s.contains("اقرا الورقه")) return true;
        if (s.contains("read the screen") || s.contains("read the bill")) return true;
        return false;
    }

    /** The text on the screen, one line per readable node, in the order he would read it. */
    public static String of(Screen screen) {
        if (screen == null || screen.nodes == null) return "";
        List<Screen.Node> read = new ArrayList<Screen.Node>();
        for (Screen.Node n : screen.nodes) {
            if (n == null || n.password || !n.visible) continue;
            String w = n.label();
            if (w == null || w.trim().length() == 0) continue;
            read.add(n);
        }
        // top to bottom, then left to right; a node with no height still sorts by its top edge
        java.util.Collections.sort(read, new java.util.Comparator<Screen.Node>() {
            public int compare(Screen.Node a, Screen.Node b) {
                int byTop = a.top - b.top;
                if (Math.abs(byTop) > 8) return byTop;
                return a.left - b.left;
            }
        });
        /* A row of the screen is one line of text: «الإجمالي» و«240.50» جنب بعض على نفس السطر لازم يفضلوا
           جنب بعض، وإلا القارئ يشوف رقم لوحده ومالقاش إجمالي. */
        StringBuilder out = new StringBuilder();
        String last = "";
        int rowTop = Integer.MIN_VALUE;
        for (Screen.Node n : read) {
            String w = n.label().trim().replace('\n', ' ');
            boolean sameRow = rowTop != Integer.MIN_VALUE && Math.abs(n.top - rowTop) <= 8;
            if (sameRow && w.equals(last)) continue;
            if (sameRow) out.append(' ');
            else if (out.length() > 0) out.append('\n');
            out.append(w);
            if (!sameRow) rowTop = n.top;
            last = w;
        }
        return out.toString();
    }

    /** Is there enough here for a reader to work with? */
    public static boolean enough(String text) {
        return text != null && text.replaceAll("\\s", "").length() >= MIN_CHARS;
    }
}
