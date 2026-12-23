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

    /**
     * The optional ninth column: what makes this row a MONTHLY SCHEDULE rather than a debt (main, 23 December).
     * «monthly:10» means "this is the description of an installment that comes down on day 10, once a month";
     * «copy:<name>:<amount>:<month>» marks the month row a schedule produced, so generating twice in one month
     * cannot write the same debt twice. Empty on every ordinary row, and an old row without the column is an
     * ordinary row - which is what keeps every stored line readable.
     */
    public final String repeat;

    private RecordRow(String raw, String kind, long piastres, String category, String when, boolean edited,
                      String source, long at, String section) {
        this(raw, kind, piastres, category, when, edited, source, at, section, "");
    }

    private RecordRow(String raw, String kind, long piastres, String category, String when, boolean edited,
                      String source, long at, String section, String repeat) {
        this.raw = raw;
        this.kind = kind == null ? "" : kind;
        this.piastres = piastres;
        this.category = category == null ? "" : category;
        this.when = when == null ? "" : when;
        this.edited = edited;
        this.source = source == null ? "" : source;
        this.at = at;
        this.section = section == null || section.length() == 0 ? of(kind) : section;
        this.repeat = repeat == null ? "" : repeat;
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
        String repeat = f.length > 8 ? f[8].trim() : "";
        return new RecordRow(line, f[0].trim(), piastres, f[2], f[3], "1".equals(f[4].trim()), f[5], at, section, repeat);
    }

    /** The same record with the two things he can correct changed, and marked as corrected by him. */
    public RecordRow with(long piastres, String category) {
        RecordRow r = new RecordRow("", kind, piastres, category, when, true, source, at, section);
        return new RecordRow(r.line(), kind, piastres, category, when, true, source, at, section, repeat);
    }

    /** The same record under another kind: a bill he paid becomes the expense that left. */
    public RecordRow withKind(String kind) {
        RecordRow r = new RecordRow("", kind, piastres, category, when, true, source, at, section, repeat);
        return new RecordRow(r.line(), kind, piastres, category, when, true, source, at, section, repeat);
    }

    /** The same record with the day corrected: «امبارح مش النهاردة». */
    public RecordRow withWhen(String when) {
        String w = when == null ? "" : when;
        RecordRow r = new RecordRow("", kind, piastres, category, w, true, source, at, section, repeat);
        return new RecordRow(r.line(), kind, piastres, category, w, true, source, at, section, repeat);
    }

    /** A row built from its parts, the way the store writes one: used by the monthly schedule when it makes a month. */
    public static RecordRow of(String kind, long piastres, String category, String when, String source, String repeat) {
        RecordRow r = new RecordRow("", kind, piastres, category, when, false, source, 0, of(kind), repeat);
        return new RecordRow(r.line(), kind, piastres, category, when, false, source, 0, r.section, r.repeat);
    }

    /** The same record marked as a monthly schedule, or with the month key that says it was already made. */
    public RecordRow withRepeat(String marker) {
        String m = marker == null ? "" : marker;
        RecordRow r = new RecordRow("", kind, piastres, category, when, edited, source, at, section, m);
        return new RecordRow(r.line(), kind, piastres, category, when, edited, source, at, section, m);
    }

    /** The line this record is stored as, in the same shape the store wrote it. */
    public String line() {
        String base = kind + "\t" + piastres + "\t" + fix(category) + "\t" + fix(when) + "\t" + (edited ? "1" : "0")
                + "\t" + fix(source) + "\t" + at;
        // a row whose section is the one its kind already means is written exactly as it was before this column
        // existed, so an old row reads back byte for byte and only a section he chose is spelled out
        String row = section.equals(of(kind)) ? base : base + "\t" + fix(section);
        // the marker is only written when it is there, so every row from before this column reads back unchanged.
        // It needs the section column in front of it even when the section is the default one, or the marker would
        // land in the section's place and be read back as a section name.
        if (repeat.length() > 0) {
            if (row.equals(base)) row = base + "\t" + fix(section);
            row = row + "\t" + fix(repeat);
        }
        return row;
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
