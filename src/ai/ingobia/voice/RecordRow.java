package ai.ingobia.voice;

/**
 * One stored record, read back from the line the store wrote.
 *
 * The line is the record: kind, piastres, his word for it, when, whether he edited it, the sentence he said, and
 * the moment it was saved. Everything here is about reading that line and writing it back unchanged except the
 * two things he is allowed to correct, so a correction never loses the sentence it came from.
 */
public final class RecordRow {

    public final String raw;
    public final String kind;
    public final long piastres;
    public final String category;
    public final String when;
    public final boolean edited;
    public final String source;
    public final long at;
    /**
     * The Ingobia section this record belongs to: محفظتي for a movement, فواتيري for a bill, أقساطي for an
     * installment. Rows written before this column existed derive it from the kind, so an old row and a new row
     * of the same kind land in the same section.
     */
    public final String section;

    private RecordRow(String raw, String kind, long piastres, String category, String when, boolean edited,
                      String source, long at, String section) {
        this.raw = raw;
        this.kind = kind == null ? "" : kind;
        this.piastres = piastres;
        this.category = category == null ? "" : category;
        this.when = when == null ? "" : when;
        this.edited = edited;
        this.source = source == null ? "" : source;
        this.at = at;
        this.section = section == null || section.length() == 0 ? of(kind) : section;
    }

    /**
     * The section a kind belongs to, in the words Ingobia uses for its own sections.
     *
     * The comparison used to be against upper case only, while the store writes the kind in lower case
     * (Records.BILL is "bill"). So every row written before the section column existed - which is what this
     * fallback is for - put a bill in «محفظتي»: a bill he still owes, sitting in the wallet as money he spent.
     * The case is what it is; both spellings are read now.
     */
    public static String of(String kind) {
        if (kind == null) return "محفظتي";
        String k = kind.trim().toUpperCase(java.util.Locale.ROOT);
        if ("BILL".equals(k) || "فاتورة".equals(kind.trim())) return "فواتيري";
        if ("INSTALLMENT".equals(k) || "قسط".equals(kind.trim())) return "أقساطي";
        if ("EXPENSE".equals(k) || "مصروف".equals(kind.trim())) return "محفظتي";
        // a type nobody recognises is not money he spent: it goes to its own place and says so. Putting it in
        // «محفظتي» would be the same mistake as the case bug, in a smaller size - a row we do not understand
        // sitting under the heading that means "money that left my pocket".
        String shown = fix(kind);
        Diagnostics.add("records", "نوع مش معروف", "", 0, "skip", shown.length() > 24 ? "long" : shown);
        return Sections2.UNKNOWN;
    }

    /** The row, or null when the line is not one: a line with a missing column is not half-read. */
    public static RecordRow parse(String line) {
        if (line == null) return null;
        String[] f = line.split("\t", -1);
        if (f.length < 6) return null;
        long piastres;
        try { piastres = Long.parseLong(f[1].trim()); } catch (Throwable t) { return null; }
        long at = 0;
        if (f.length > 6) { try { at = Long.parseLong(f[6].trim()); } catch (Throwable ignored) { at = 0; } }
        String section = f.length > 7 ? f[7].trim() : "";
        return new RecordRow(line, f[0].trim(), piastres, f[2], f[3], "1".equals(f[4].trim()), f[5], at, section);
    }

    /** The same record with the two things he can correct changed, and marked as corrected by him. */
    public RecordRow with(long piastres, String category) {
        RecordRow r = new RecordRow("", kind, piastres, category, when, true, source, at, section);
        return new RecordRow(r.line(), kind, piastres, category, when, true, source, at, section);
    }

    /** The same record under another kind: a bill he paid becomes the expense that left. */
    public RecordRow withKind(String kind) {
        RecordRow r = new RecordRow("", kind, piastres, category, when, true, source, at, section);
        return new RecordRow(r.line(), kind, piastres, category, when, true, source, at, section);
    }

    /** The same record with the day corrected: «امبارح مش النهاردة». */
    public RecordRow withWhen(String when) {
        String w = when == null ? "" : when;
        RecordRow r = new RecordRow("", kind, piastres, category, w, true, source, at, section);
        return new RecordRow(r.line(), kind, piastres, category, w, true, source, at, section);
    }

    /** The line this record is stored as, in the same shape the store wrote it. */
    public String line() {
        String base = kind + "\t" + piastres + "\t" + fix(category) + "\t" + fix(when) + "\t" + (edited ? "1" : "0")
                + "\t" + fix(source) + "\t" + at;
        // a row whose section is the one its kind already means is written exactly as it was before this column
        // existed, so an old row reads back byte for byte and only a section he chose is spelled out
        return section.equals(of(kind)) ? base : base + "\t" + fix(section);
    }

    /** «٢٥ جنيه مواصلات» — what he reads on the edit screen, in his numerals and his word. */
    public String text() {
        String money = piastres > 0 ? Records.money(piastres) + " جنيه " : "المبلغ لسه ";
        return money + category;
    }

    private static String fix(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').trim();
    }
}
