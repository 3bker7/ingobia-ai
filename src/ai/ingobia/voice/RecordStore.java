package ai.ingobia.voice;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

/**
 * Where a saved record actually goes: one line per record, appended to the app's own file.
 *
 * Append, not rewrite: a record that was written is never rewritten by the next press, and a failure to
 * write one row cannot damage the rows already there. The file is the app's private storage, so no other
 * app reads it and nothing leaves the phone.
 *
 * A row is exactly what Records.row(i) makes: kind, piastres, his word for it, when, edited, and the
 * sentence he said. The reader that shows them back to him is not written yet; this is the writing half.
 */
public final class RecordStore {

    static final String FILE = "records.tsv";

    private RecordStore() { }

    /** The store the confirmation screen writes through. */
    public static Records.Store of(final Context c) {
        return new Records.Store() {
            public boolean write(String row) { return append(c, row); }
        };
    }

    /** Every row the store holds, oldest first. An empty list when there is nothing yet. */
    public static java.util.List<String> read(Context c) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        if (c == null) return out;
        try {
            java.io.File f = new File(c.getFilesDir(), FILE);
            if (!f.isFile()) return out;
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(new java.io.FileInputStream(f), StandardCharsets.UTF_8));
            try {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.trim().length() > 0) out.add(line);
                }
            } finally {
                r.close();
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /**
     * Replaces one stored row with its corrected form, matched on the row itself rather than a position.
     *
     * The list he sees is newest first and the file is oldest first, so a position is exactly the kind of number
     * that goes wrong between the screen and the file. The row he pressed is the row that changes, and a row that
     * is no longer there changes nothing.
     */
    public static boolean replace(Context c, String oldLine, String newLine) {
        return replace(file(c), oldLine, newLine);
    }

    /** Removes one stored row, matched the same way. False, and nothing removed, when it is not there. */
    public static boolean drop(Context c, String line) {
        return drop(file(c), line);
    }

    static java.io.File file(Context c) {
        return c == null ? null : new File(c.getFilesDir(), FILE);
    }

    static boolean replace(java.io.File f, String oldLine, String newLine) {
        return RecordFile.replace(f, oldLine, newLine);
    }

    static boolean drop(java.io.File f, String line) {
        return RecordFile.drop(f, line);
    }

    static java.util.List<String> lines(java.io.File f) {
        return RecordFile.lines(f);
    }

    static boolean rewrite(java.io.File f, java.util.List<String> rows) {
        return RecordFile.rewrite(f, rows);
    }

    /**
     * Writes the document and returns the file, or null when it could not be written.
     *
     * It lands in the app's own external folder, which is the one place this app may write without asking him for
     * anything. Where Ingobia looks for a file it imports is Ingobia's own decision, so the folder both apps can
     * see is part of the import work, not of this one.
     */
    public static java.io.File export(android.content.Context c, long now) {
        if (c == null) return null;
        java.io.File dir = c.getExternalFilesDir("exports");
        if (dir == null) dir = c.getFilesDir();
        if (dir == null) return null;
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) return null;
            java.io.File f = new java.io.File(dir, RecordExport.fileName(now));
            java.io.FileOutputStream out = new java.io.FileOutputStream(f, false);
            try {
                out.write(RecordExport.toJson(read(c), now).getBytes("UTF-8"));
            } finally { out.close(); }
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    /** One row, appended and flushed. False when it could not be written, and then nothing was written. */
    static boolean append(Context c, String row) {
        if (c == null || row == null || row.length() == 0) return false;
        FileOutputStream out = null;
        try {
            File f = new File(c.getFilesDir(), FILE);
            out = new FileOutputStream(f, true);
            OutputStreamWriter w = new OutputStreamWriter(out, StandardCharsets.UTF_8);
            w.write(row.replace('\n', ' ').replace('\t', ' ').replace('\\', '/'));
            w.write('\n');
            w.flush();
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (out != null) { try { out.close(); } catch (Throwable ignored) { } }
        }
    }
}
