package ai.ingobia.voice;

import java.util.List;

/**
 * The records as one document Ingobia can be handed.
 *
 * The store here is Ingobia AI's own, shaped the way his sections are shaped: every record carries the section it
 * belongs to (محفظتي، فواتيري، أقساطي), so a record means the same thing here and there. This class is the other
 * half of that: the file that carries them across. It is written now, before anything can import it, because a
 * file nobody can read yet is still the thing the import will be built against.
 *
 * What it is not: an import. Reading this document into the Ingobia app is a change in that app, not here.
 */
public final class RecordExport {

    /** The format's own version, so an importer can refuse a file it does not know instead of half-reading it. */
    public static final int VERSION = 1;

    private RecordExport() { }

    /** The file name the export is saved under, dated the way he reads dates. */
    public static String fileName(long now) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(now);
        String y = String.valueOf(c.get(java.util.Calendar.YEAR));
        String m = two(c.get(java.util.Calendar.MONTH) + 1);
        String d = two(c.get(java.util.Calendar.DAY_OF_MONTH));
        return "ingobia-ai-records-" + y + m + d + ".json";
    }

    /**
     * The document: a version, the source app, and one object per record with everything a reader needs to put it
     * in the right section and to tell what he said from what was changed. A row that cannot be read is skipped
     * and counted, never invented.
     */
    public static String toJson(List<String> rows, long now) {
        int skipped = 0;
        StringBuilder items = new StringBuilder();
        int written = 0;
        for (int i = 0; rows != null && i < rows.size(); i++) {
            RecordRow r = RecordRow.parse(rows.get(i));
            if (r == null) { skipped++; continue; }
            if (written > 0) items.append(',');
            items.append("\n    {");
            items.append("\"id\":").append(q(id(r.raw)));
            items.append(",\"section\":").append(q(r.section));
            items.append(",\"kind\":").append(q(r.kind));
            items.append(",\"amount_piastres\":").append(r.piastres);
            items.append(",\"category\":").append(q(r.category));
            items.append(",\"when\":").append(q(r.when));
            items.append(",\"edited\":").append(r.edited);
            items.append(",\"source\":").append(q(r.source));
            items.append(",\"saved_at\":").append(r.at);
            items.append('}');
            written++;
        }
        return "{\n  \"format\":\"ingobia-records\""
                + ",\n  \"version\":" + VERSION
                + ",\n  \"from\":\"ingobia-ai\""
                + ",\n  \"exported_at\":" + now
                + ",\n  \"count\":" + written
                + ",\n  \"skipped\":" + skipped
                + ",\n  \"records\":[" + items + "\n  ]\n}\n";
    }

    /**
     * Where the file goes, decided by what the phone lets this app do without asking him for a permission.
     *
     * From Android 10 the public Downloads collection takes this app's own files with no permission at all, and
     * the document picker can see them, so that is where it goes. Below that, writing to the public Downloads
     * folder needs a storage permission this app does not ask for, and the app's own external folder is still
     * reachable from the phone's file manager, so the file stays there. The rule is a function of the phone's
     * version alone, so it can be checked without a phone.
     */
    public enum Where { DOWNLOADS, APP_FOLDER }

    /** The first Android version whose Downloads collection takes this app's files with no permission. */
    public static final int DOWNLOADS_FROM_SDK = 29;

    public static Where whereFor(int sdkInt) {
        return sdkInt >= DOWNLOADS_FROM_SDK ? Where.DOWNLOADS : Where.APP_FOLDER;
    }

    /**
     * The one place the document's bytes are produced, so both routes write exactly the same thing: the
     * Downloads entry and the app folder differ in where they point, never in what he gets. Returns the number
     * of bytes written.
     */
    public static int write(java.io.OutputStream out, List<String> rows, long now) throws java.io.IOException {
        byte[] bytes = toJson(rows, now).getBytes("UTF-8");
        out.write(bytes);
        out.flush();
        return bytes.length;
    }

    /** A stable id for one record: its own content, hashed, so the same row exports to the same id twice. */
    static String id(String raw) {
        long h = 0xcbf29ce484222325L;
        String s = raw == null ? "" : raw;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= 0x100000001b3L;
        }
        String hex = Long.toHexString(h);
        while (hex.length() < 16) hex = "0" + hex;
        return hex;
    }

    private static String two(int v) { return v < 10 ? "0" + v : String.valueOf(v); }

    /** JSON for one string: the characters that would break the document are escaped, control chars go. */
    static String q(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') sb.append("\\\"");
            else if (c == '\\') sb.append("\\\\");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else if (c < 0x20) sb.append(' ');
            else sb.append(c);
        }
        return sb.append('"').toString();
    }
}
