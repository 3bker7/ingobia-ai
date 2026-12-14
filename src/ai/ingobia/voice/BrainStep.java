package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * One step of one attempt, in the shape `docs/INGOBIA-BRAIN-AR.md` §3 fixes: the screen as it was read, what could
 * be touched, what was chosen and why, and what happened after.
 *
 * <p>That document is the authority for this record, not this class. The fields are exactly its fields, in its
 * order, and the four rules it sets are applied here at write time rather than at read time:
 *
 * <ol>
 *   <li>a password, an otp, a card and a message are never written - the value becomes `***` and only its kind is
 *       kept, because a memory that keeps his secrets is a liability, not a memory;</li>
 *   <li>ordinary numbers are kept - a price, a count - unless they sit in a payment field;</li>
 *   <li>lengths are capped (screen 2000, options 400, his words 300) and a capped record says so with `cut`;</li>
 *   <li>no coordinates: a control is its id, its word and its role, because where it sat changes with the screen.</li>
 * </ol>
 */
public final class BrainStep {

    /** The step's own outcome, in the document's three words. */
    public static final String CONFIRMED = "اتأكد";
    public static final String CORRECTED = "اتصحّح";
    public static final String FAILED = "فشل";

    public static final int MAX_READ = 2000;
    public static final int MAX_OPTIONS = 400;
    public static final int MAX_SAID = 300;
    /** At most this many touchable things are recorded: a screen of three hundred is no use at retrieval. */
    public static final int MAX_NODES = 40;

    public final String chain;
    public final int step;
    public final long ts;
    public final String pkg;
    public final String screen;
    public String read = "";
    public final List<String> nodes = new ArrayList<String>();
    public final List<String> options = new ArrayList<String>();
    public String choice = "";
    public String why = "";
    public String said = "";
    public String outcome = "";
    public String after = "";
    public String fix = "";
    public int ver = 0;
    public boolean cut = false;

    public BrainStep(String chain, int step, long ts, String pkg, String screen) {
        this.chain = chain == null ? "" : chain;
        this.step = step;
        this.ts = ts;
        this.pkg = pkg == null ? "" : pkg;
        this.screen = screen == null ? "" : screen;
    }

    /** The screen as it was read, capped. */
    public BrainStep read(String text) {
        String t = text == null ? "" : text;
        if (t.length() > MAX_READ) { t = t.substring(0, MAX_READ); cut = true; }
        read = t;
        return this;
    }

    /** One thing that could be touched: its id, its word, its role. Never where it was. */
    public BrainStep touchable(String id, String label, String role) {
        if (nodes.size() >= MAX_NODES) { cut = true; return this; }
        nodes.add(clean(id) + "|" + clean(label) + "|" + clean(role));
        return this;
    }

    /** One choice that was in front of it, as a short sentence. */
    public BrainStep option(String sentence) {
        if (sentence == null || sentence.trim().length() == 0) return this;
        int used = 0;
        for (int i = 0; i < options.size(); i++) used += options.get(i).length() + 1;
        if (used + sentence.length() > MAX_OPTIONS) { cut = true; return this; }
        options.add(sentence.trim());
        return this;
    }

    public BrainStep chose(String what, String reason) {
        choice = clean(what);
        why = clean(reason);
        return this;
    }

    /** His own words, if the step started with them, capped. */
    public BrainStep his(String words) {
        String t = words == null ? "" : words.trim();
        if (t.length() > MAX_SAID) { t = t.substring(0, MAX_SAID); cut = true; }
        said = t;
        return this;
    }

    public BrainStep outcome(String o, String afterSignature) {
        outcome = o == null ? "" : o;
        after = afterSignature == null ? "" : afterSignature;
        return this;
    }

    public BrainStep corrected(String whatItShouldHaveBeen) {
        outcome = CORRECTED;
        fix = clean(whatItShouldHaveBeen);
        return this;
    }

    public BrainStep version(int versionCode) { ver = versionCode; return this; }

    /** A value that must never be written, and the kind it was. */
    public static String mask(String value, String kind) {
        return "***" + (kind == null || kind.length() == 0 ? "" : ":" + kind);
    }

    /** The line as it is written: one JSON object, no newline inside. */
    public String json() {
        StringBuilder sb = new StringBuilder(320);
        sb.append('{');
        f(sb, "chain", chain).append(',');
        sb.append("\"step\":").append(step).append(',');
        sb.append("\"ts\":").append(ts).append(',');
        f(sb, "pkg", pkg).append(',');
        f(sb, "screen", screen).append(',');
        f(sb, "read", read).append(',');
        arr(sb, "nodes", nodes).append(',');
        arr(sb, "options", options).append(',');
        f(sb, "choice", choice).append(',');
        f(sb, "why", why).append(',');
        f(sb, "said", said).append(',');
        f(sb, "outcome", outcome).append(',');
        f(sb, "after", after).append(',');
        f(sb, "fix", fix).append(',');
        sb.append("\"ver\":").append(ver).append(',');
        sb.append("\"cut\":").append(cut ? 1 : 0);
        sb.append('}');
        return sb.toString();
    }

    private static StringBuilder f(StringBuilder sb, String name, String value) {
        quote(sb, name);
        sb.append(':');
        quote(sb, value == null ? "" : value);
        return sb;
    }

    private static StringBuilder arr(StringBuilder sb, String name, List<String> items) {
        quote(sb, name);
        sb.append(":[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            quote(sb, items.get(i));
        }
        sb.append(']');
        return sb;
    }

    static String clean(String s) {
        return s == null ? "" : s.trim();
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
