package ai.ingobia.voice;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * The words the recogniser is allowed to hear, in the JSON the engine wants. A short list of the
 * owner's own commands is what makes the small model accurate: it cannot wander into a word that
 * was never offered. Plain Java, tested off the device.
 */
public final class Grammar {

    /** «[unk]» lets the engine answer "none of these" instead of forcing the nearest command. */
    public static final String UNKNOWN = "[unk]";

    private Grammar() { }

    /** The grammar JSON, or null when there is nothing to offer (the engine must then not open). */
    public static String json(List<String> phrases) {
        if (phrases == null) return null;
        LinkedHashSet<String> keep = new LinkedHashSet<String>();
        for (int i = 0; i < phrases.size(); i++) {
            String p = clean(phrases.get(i));
            if (p.length() > 0) keep.add(p);
        }
        if (keep.isEmpty()) return null;
        StringBuilder sb = new StringBuilder("[");
        for (String p : keep) {
            if (sb.length() > 1) sb.append(',');
            sb.append('"').append(escape(p)).append('"');
        }
        sb.append(",\"").append(UNKNOWN).append("\"]");
        return sb.toString();
    }

    /** One space between words, no tabs or control characters, trimmed. */
    public static String clean(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        boolean space = false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch < 0x20 || ch == 0x7f) { space = sb.length() > 0; continue; }
            if (ch == ' ' || ch == '\u00a0') { space = sb.length() > 0; continue; }
            if (space) { sb.append(' '); space = false; }
            sb.append(ch);
        }
        return sb.toString();
    }

    static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else sb.append(c);
        }
        return sb.toString();
    }
}
