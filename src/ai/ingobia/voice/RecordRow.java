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

    private RecordRow(String raw, String kind, long piastres, String category, String when, boolean edited,
                      String source, long at) {
        this.raw = raw;
        this.kind = kind == null ? "" : kind;
        this.piastres = piastres;
        this.category = category == null ? "" : category;
        this.when = when == null ? "" : when;
        this.edited = edited;
        this.source = source == null ? "" : source;
        this.at = at;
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
        return new RecordRow(line, f[0].trim(), piastres, f[2], f[3], "1".equals(f[4].trim()), f[5], at);
    }

    /** The same record with the two things he can correct changed, and marked as corrected by him. */
    public RecordRow with(long piastres, String category) {
        RecordRow r = new RecordRow("", kind, piastres, category, when, true, source, at);
        return new RecordRow(r.line(), kind, piastres, category, when, true, source, at);
    }

    /** The line this record is stored as, in the same shape the store wrote it. */
    public String line() {
        return kind + "\t" + piastres + "\t" + fix(category) + "\t" + fix(when) + "\t" + (edited ? "1" : "0")
                + "\t" + fix(source) + "\t" + at;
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
