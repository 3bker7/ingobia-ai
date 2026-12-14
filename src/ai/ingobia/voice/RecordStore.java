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
     * Where a written export ended up, so the screen can tell him the truth about where to look.
     *
     * `uri` is set when the file went into the phone's Downloads collection (Android 10 and later), `file` when
     * it went into the app's own folder (Android 9 and below). `inDownloads` is what the sentence he hears is
     * built from.
     */
    public static final class Export {
        public final String name;
        public final android.net.Uri uri;
        public final File file;
        public final boolean inDownloads;

        Export(String name, android.net.Uri uri, File file, boolean inDownloads) {
            this.name = name;
            this.uri = uri;
            this.file = file;
            this.inDownloads = inDownloads;
        }
    }

    /**
     * Writes the document where he can actually reach it, and says where that was.
     *
     * Android 10 and later: the phone's own Downloads collection, through MediaStore, which needs no permission
     * and is the folder the document picker opens by default. That is the difference that matters: the app's
     * own folder sits under Android/data, which the picker cannot open from Android 11 on, so an export written
     * there looked like a broken import on any newer phone. Android 9 and below: the app's external folder,
     * which is still reachable there and needs no permission either.
     *
     * Nothing is invented on failure: a null result means nothing was written.
     */
    public static Export export(android.content.Context c, long now) {
        if (c == null) return null;
        String name = RecordExport.fileName(now);
        java.util.List<String> rows = read(c);
        if (RecordExport.whereFor(android.os.Build.VERSION.SDK_INT) == RecordExport.Where.DOWNLOADS) {
            Export viaStore = exportToDownloads(c, name, rows, now);
            if (viaStore != null) return viaStore;
        }
        return exportToAppFolder(c, name, rows, now);
    }

    /** The public Downloads collection: no permission, and the picker sees it. Null when it could not be written. */
    private static Export exportToDownloads(android.content.Context c, String name,
                                            java.util.List<String> rows, long now) {
        android.net.Uri uri = null;
        try {
            android.content.ContentValues v = new android.content.ContentValues();
            v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/json");
            v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS);
            uri = c.getContentResolver().insert(
                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri == null) return null;
            java.io.OutputStream out = c.getContentResolver().openOutputStream(uri);
            if (out == null) { c.getContentResolver().delete(uri, null, null); return null; }
            try {
                RecordExport.write(out, rows, now);
            } finally { out.close(); }
            return new Export(name, uri, null, true);
        } catch (Throwable t) {
            if (uri != null) { try { c.getContentResolver().delete(uri, null, null); } catch (Throwable ignored) { } }
            return null;
        }
    }

    /** The app's own external folder, for the phones where that is still reachable from the file manager. */
    private static Export exportToAppFolder(android.content.Context c, String name,
                                            java.util.List<String> rows, long now) {
        File dir = c.getExternalFilesDir("exports");
        if (dir == null) dir = c.getFilesDir();
        if (dir == null) return null;
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) return null;
            File f = new File(dir, name);
            java.io.FileOutputStream out = new java.io.FileOutputStream(f, false);
            try {
                RecordExport.write(out, rows, now);
            } finally { out.close(); }
            return new Export(name, null, f, false);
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
            w.write(RecordFile.oneLine(row));
            w.write('\n');
            w.flush();
            // forced to the disk before this returns true, because the screen says «اتسجلت» on this true and a
            // phone that dies a second later took the row with it. WriteAhead does the same and says why.
            out.getFD().sync();
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (out != null) { try { out.close(); } catch (Throwable ignored) { } }
        }
    }
}
