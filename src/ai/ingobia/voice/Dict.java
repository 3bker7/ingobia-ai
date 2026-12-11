package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The starting dictionary: rows gathered from the internet, each one a PROPOSAL with its confidence
 * attached, and the rules that keep a proposal from becoming an action.
 *
 * The table is tab separated with the header
 * kind, app, key, value_ar, value_en, node_hint, source, confidence, note.
 *
 * Authority follows the confidence, and nothing else does:
 * - documented may open a screen;
 * - community may open one too, but only until a capture on this phone disagrees with it, and then it
 *   stops opening anything;
 * - model may never open anything, ever. It may only hint at where to look.
 * A row contradicted twice is dropped, whatever its confidence. A capture is always the authority.
 */
public final class Dict {

    public static final String LABEL = "label", DEEPLINK = "deeplink", HIDES_TREE = "hides_tree", OEM_PATH = "oem_path";
    public static final String DOCUMENTED = "documented", COMMUNITY = "community", MODEL = "model";

    /** A row contradicted this many times is dropped entirely. */
    public static final int DROP_AFTER = 2;

    public static final class Row {
        public final String kind, app, key, ar, en, hint, source, confidence, note;
        public int confirms, contradictions;

        public Row(String kind, String app, String key, String ar, String en, String hint,
                   String source, String confidence, String note) {
            this.kind = low(kind);
            this.app = clean(app);
            this.key = clean(key);
            this.ar = clean(ar);
            this.en = clean(en);
            this.hint = clean(hint);
            this.source = clean(source);
            this.confidence = low(confidence);
            this.note = clean(note);
        }

        public boolean dropped() { return contradictions >= DROP_AFTER; }
        public boolean isModel() { return MODEL.equals(confidence); }
        public boolean isCommunity() { return COMMUNITY.equals(confidence); }
        public boolean isDocumented() { return DOCUMENTED.equals(confidence); }
        /** A dash, or nothing, means the row carries no hint. */
        public boolean hasHint() { return hint.length() > 0 && !hint.equals("-"); }
        public String label() { return ar.length() > 0 ? ar : en; }
        public String toString() { return app + " " + kind + " «" + label() + "» [" + confidence + "]"; }
    }

    public final List<Row> rows = new ArrayList<Row>();
    public int rejected;

    private Dict() { }

    public static Dict parse(String tsv) {
        Dict d = new Dict();
        if (tsv == null) return d;
        String[] lines = tsv.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.trim().length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (i == 0 && low(f[0]).equals("kind")) continue;          // the header
            if (f.length < 9) { d.rejected++; continue; }              // a short row is not a row
            String kind = low(f[0]);
            if (!(LABEL.equals(kind) || DEEPLINK.equals(kind) || HIDES_TREE.equals(kind) || OEM_PATH.equals(kind))) {
                d.rejected++;
                continue;
            }
            d.rows.add(new Row(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8]));
        }
        return d;
    }

    /**
     * Whether this row may open a screen or drive a tap. Documented opens; community opens only while no
     * capture has contradicted it; model never opens anything. Only a deep link is an opening at all.
     */
    public static boolean mayDriveAction(Row r) {
        if (r == null || r.dropped() || !DEEPLINK.equals(r.kind)) return false;
        if (r.isDocumented()) return true;
        if (r.isCommunity()) return r.contradictions == 0;
        return false;                                                   // model, or anything unknown
    }

    /** A row may hint at where to look on a screen, at any confidence: it never presses anything itself. */
    public static boolean mayHint(Row r) {
        return r != null && !r.dropped() && LABEL.equals(r.kind) && r.label().length() > 0;
    }

    /**
     * What the log line says for something this row opened, with the source kept on it so a wrong entry can
     * be traced back to where it came from.
     */
    public static String openedLine(Row r) {
        if (r == null) return "";
        return "من القاموس: " + r.app + " «" + r.label() + "» — " + r.confidence
                + (r.source.length() > 0 ? " · " + r.source : "");
    }

    /**
     * A capture is the authority. It confirms the row when the screen says the same thing with the same
     * kind, and contradicts it when it says something else. A contradiction stops a community row opening
     * anything at once, and two of them drop the row.
     */
    public static void observe(Row r, String capturedLabel, String capturedKind) {
        if (r == null) return;
        String want = NameSlot.norm(Normalize.of(r.label()));
        String got = NameSlot.norm(Normalize.of(capturedLabel == null ? "" : capturedLabel));
        boolean sameText = want.length() > 0 && (got.equals(want) || got.contains(want) || want.contains(got));
        boolean sameKind = capturedKind == null || capturedKind.length() == 0
                || (LABEL.equals(r.kind) ? "CLICK".equals(capturedKind) || "EDIT".equals(capturedKind) : true);
        if (sameText && sameKind) r.confirms++;
        else r.contradictions++;
    }

    /** Everything not dropped. */
    public List<Row> live() {
        List<Row> out = new ArrayList<Row>();
        for (int i = 0; i < rows.size(); i++) if (!rows.get(i).dropped()) out.add(rows.get(i));
        return out;
    }

    public int countKind(String kind) {
        int n = 0;
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).kind.equals(kind)) n++;
        return n;
    }

    public int countConfidence(String confidence) {
        int n = 0;
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).confidence.equals(confidence)) n++;
        return n;
    }

    /** How many rows could open something right now, and how many can only hint. */
    public int canOpen() {
        int n = 0;
        for (int i = 0; i < rows.size(); i++) if (mayDriveAction(rows.get(i))) n++;
        return n;
    }

    public int hintsOnly() {
        int n = 0;
        for (int i = 0; i < rows.size(); i++) if (mayHint(rows.get(i)) && !mayDriveAction(rows.get(i))) n++;
        return n;
    }

    /** The line the log carries, so what the dictionary contributes is visible rather than assumed. */
    public String describe() {
        return "القاموس: " + rows.size() + " صف (" + rejected + " مرفوض) — "
                + countConfidence(DOCUMENTED) + " موثّق، " + countConfidence(COMMUNITY) + " مجتمع، "
                + countConfidence(MODEL) + " من ذاكرة موديل — بيفتح " + canOpen() + "، بيساعد بس " + hintsOnly();
    }

    private static String clean(String s) { return s == null ? "" : s.trim().replace('\r', ' '); }
    private static String low(String s) { return s == null ? "" : s.trim().toLowerCase(java.util.Locale.ROOT); }
}
