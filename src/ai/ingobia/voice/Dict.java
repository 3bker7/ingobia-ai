package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The starting dictionary: rows gathered from the internet, each one a PROPOSAL with its confidence
 * attached, and the rules that keep a proposal from becoming an action.
 *
 * Two rules carry the whole design. A row that came from a model's recall may never drive an action, at
 * any point: it can only hint at where to look. And a capture on the phone outranks any row: it confirms
 * a row when the text and the node kind match, contradicts it when they differ, and a row contradicted
 * twice is dropped.
 *
 * The format is the tab separated table: kind, app, Arabic label, English label, node hint, source,
 * confidence. A header row is skipped when the first cell says "kind".
 */
public final class Dict {

    /** What the row is about. */
    public static final String LABEL = "label", DEEPLINK = "deeplink", TREE = "tree", OEM = "oem";

    /** How much it is trusted. Only DOCUMENTED may open anything. */
    public static final String DOCUMENTED = "documented", CATALOGUE = "catalogue", RECALL = "recall";

    /** A row contradicted this many times is dropped. */
    public static final int DROP_AFTER = 2;

    public static final class Row {
        public final String kind, app, ar, en, hint, source, confidence;
        public int confirms, contradictions;
        public Row(String kind, String app, String ar, String en, String hint, String source, String confidence) {
            this.kind = low(kind);
            this.app = app == null ? "" : app.trim();
            this.ar = ar == null ? "" : ar.trim();
            this.en = en == null ? "" : en.trim();
            this.hint = hint == null ? "" : hint.trim();
            this.source = source == null ? "" : source.trim();
            this.confidence = low(confidence);
        }
        public boolean dropped() { return contradictions >= DROP_AFTER; }
        public boolean documented() { return DOCUMENTED.equals(confidence) || CATALOGUE.equals(confidence); }
        public String key() { return kind + "|" + low(app) + "|" + NameSlot.norm(Normalize.of(ar)) + "|" + low(en); }
        public String toString() { return app + " " + kind + " «" + (ar.length() > 0 ? ar : en) + "» [" + confidence + "]"; }
    }

    public final List<Row> rows = new ArrayList<Row>();

    private Dict() { }

    public static Dict parse(String tsv) {
        Dict d = new Dict();
        if (tsv == null) return d;
        String[] lines = tsv.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.trim().length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 7) continue;
            if (i == 0 && low(f[0]).equals("kind")) continue;      // the header
            d.rows.add(new Row(f[0], f[1], f[2], f[3], f[4], f[5], f[6]));
        }
        return d;
    }

    /**
     * Whether this row may open a screen or drive a tap. Only a documented or catalogued deep link may, and
     * never a model's recall, whatever it says about itself.
     */
    public static boolean mayDriveAction(Row r) {
        if (r == null || r.dropped()) return false;
        if (RECALL.equals(r.confidence)) return false;
        if (!r.documented()) return false;
        return DEEPLINK.equals(r.kind);
    }

    /** A row may hint at where to look on a screen, at any confidence: it never presses anything itself. */
    public static boolean mayHint(Row r) {
        return r != null && !r.dropped() && LABEL.equals(r.kind) && (r.ar.length() > 0 || r.en.length() > 0);
    }

    /**
     * A capture is the authority. It confirms the row when the screen says the same thing with the same
     * kind, and contradicts it when it says something else. Two contradictions drop the row.
     */
    public static void observe(Row r, String capturedLabel, String capturedKind) {
        if (r == null) return;
        String want = NameSlot.norm(Normalize.of(r.ar.length() > 0 ? r.ar : r.en));
        String got = NameSlot.norm(Normalize.of(capturedLabel == null ? "" : capturedLabel));
        boolean sameText = want.length() > 0 && (got.equals(want) || got.contains(want) || want.contains(got));
        boolean sameKind = capturedKind == null || capturedKind.length() == 0
                || (LABEL.equals(r.kind) ? "CLICK".equals(capturedKind) || "EDIT".equals(capturedKind) : true);
        if (sameText && sameKind) r.confirms++;
        else r.contradictions++;
    }

    /** The rows worth carrying into the app: everything not dropped. */
    public List<Row> live() {
        List<Row> out = new ArrayList<Row>();
        for (int i = 0; i < rows.size(); i++) if (!rows.get(i).dropped()) out.add(rows.get(i));
        return out;
    }

    /** A short line for the log, so what the dictionary contributes is visible rather than assumed. */
    public String describe() {
        int doc = 0, rec = 0, dropped = 0;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (r.dropped()) dropped++;
            else if (r.documented()) doc++;
            else rec++;
        }
        return "القاموس: " + rows.size() + " صف، " + doc + " موثّق، " + rec + " من ذاكرة موديل، " + dropped + " اترفض";
    }

    private static String low(String s) { return s == null ? "" : s.trim().toLowerCase(java.util.Locale.ROOT); }
}
