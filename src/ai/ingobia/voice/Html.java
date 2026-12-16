package ai.ingobia.voice;

/**
 * Taking the markup out of a page's text, so what he hears is the page's words and not its code.
 *
 * <p>Measured on the live web, 17 December: the loop read five real pages and the answer came back with
 * {@code class="mw-reflink-text"} and a raw JSON blob in the middle of an Arabic sentence. The old rule was a
 * regex that ended a tag at the first {@code >}, and a page whose attribute holds a {@code >} inside quotes kept
 * half a tag in the text. This walks the string instead: a tag ends at the first {@code >} that is not inside a
 * quote, and the common entities are turned back into the characters they stand for.
 */
public final class Html {

    private Html() { }

    /** The page's text with tags, comments and entities taken out. Never null. */
    public static String strip(String html) {
        if (html == null || html.length() == 0) return "";
        String s = dropBlocks(html);
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c != '<') { out.append(c); i++; continue; }
            int end = tagEnd(s, i);
            if (end < 0) { out.append(c); i++; continue; }   // a stray '<' is text, not the start of a tag
            out.append(' ');
            i = end + 1;
        }
        return entities(out.toString());
    }

    /** Scripts, styles and comments go entirely, including their contents. */
    private static String dropBlocks(String s) {
        String t = s.replaceAll("(?is)<script.*?</script>", " ");
        t = t.replaceAll("(?is)<style.*?</style>", " ");
        t = t.replaceAll("(?is)<!--.*?-->", " ");
        return t;
    }

    /** The index of the '>' that closes the tag starting at {@code start}, or -1 when there is none. */
    static int tagEnd(String s, int start) {
        char quote = 0;
        for (int i = start + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == quote) quote = 0;
                continue;
            }
            if (c == '"' || c == '\'') { quote = c; continue; }
            if (c == '>') return i;
            // a tag never runs past a blank line: that is text again, and swallowing it would eat the page
            if (c == '\n' && i + 1 < s.length() && s.charAt(i + 1) == '\n') return -1;
        }
        return -1;
    }

    /** The handful of entities that actually show up in Arabic and English pages. */
    static String entities(String s) {
        String t = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&mdash;", "—").replace("&ndash;", "–").replace("&hellip;", "…");
        // numeric entities: &#160; and &#x200F;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < t.length()) {
            if (t.charAt(i) == '&' && i + 2 < t.length() && t.charAt(i + 1) == '#') {
                int semi = t.indexOf(';', i);
                if (semi > i && semi - i <= 10) {
                    String num = t.substring(i + 2, semi);
                    try {
                        int code = num.startsWith("x") || num.startsWith("X")
                                ? Integer.parseInt(num.substring(1), 16) : Integer.parseInt(num);
                        out.appendCodePoint(code);
                        i = semi + 1;
                        continue;
                    } catch (Throwable ignored) { }
                }
            }
            out.append(t.charAt(i));
            i++;
        }
        return out.toString().replace('\u00A0', ' ');
    }
}
