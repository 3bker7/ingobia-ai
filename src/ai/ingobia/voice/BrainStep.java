package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * One thing that happened, in the shape the brain remembers it: the screen as it was read, the choices that were in
 * front of it, the one it took, and what happened after.
 *
 * <p>His rule, 14 December 21:52: every thing it comes to know is written to the brain, and the web is the memory.
 * A record is written for the reading and for the choice, not only for the answer, because an answer without the
 * page it came from is the thing he cannot check.
 *
 * <p>This class only builds the line. Keeping it on disk, atomically and across restarts, is {@link BrainLog}'s job.
 * The line is one JSON object, so a damaged line costs one record and never the file.
 */
public final class BrainStep {

    /** What kind of moment this is. */
    public static final String READ = "READ";       // a screen was read
    public static final String CHOOSE = "CHOOSE";   // a step was chosen, with what was in front of it
    public static final String ACT = "ACT";         // a press or a typing was attempted
    public static final String RESULT = "RESULT";   // what the screen said afterwards
    public static final String ANSWER = "ANSWER";   // what was gathered and what was said

    public final long at;
    public final String kind;
    public final String page;
    public final String url;
    public final List<String> choices = new ArrayList<String>();
    public String chosen = "";
    public String proof = "";
    public String note = "";

    public BrainStep(long at, String kind, String page, String url) {
        this.at = at;
        this.kind = kind == null ? "" : kind;
        this.page = page == null ? "" : page;
        this.url = url == null ? "" : url;
    }

    public BrainStep chosen(String c) { chosen = c == null ? "" : c; return this; }
    public BrainStep proof(String p) { proof = p == null ? "" : p; return this; }
    public BrainStep note(String n) { note = n == null ? "" : n; return this; }

    /** One thing that was in front of it, and the count behind it when there was one. */
    public BrainStep choice(String label, int count) {
        choices.add(count > 0 ? label + " (" + count + ")" : label);
        return this;
    }

    /** The line as it is written: one JSON object, no newline inside. */
    public String json() {
        StringBuilder sb = new StringBuilder(160);
        sb.append('{');
        field(sb, "at", String.valueOf(at)).append(',');
        field(sb, "kind", kind).append(',');
        field(sb, "page", page).append(',');
        field(sb, "url", url).append(',');
        sb.append("\"choices\":[");
        for (int i = 0; i < choices.size(); i++) {
            if (i > 0) sb.append(',');
            quote(sb, choices.get(i));
        }
        sb.append("],");
        field(sb, "chosen", chosen).append(',');
        field(sb, "proof", proof).append(',');
        field(sb, "note", note);
        sb.append('}');
        return sb.toString();
    }

    private static StringBuilder field(StringBuilder sb, String name, String value) {
        quote(sb, name);
        sb.append(':');
        quote(sb, value == null ? "" : value);
        return sb;
    }

    static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
            else sb.append(c);
        }
        sb.append('"');
    }
}
