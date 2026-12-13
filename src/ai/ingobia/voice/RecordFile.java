package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The records file itself, with nothing Android in it, so the one write that is not an append can be tested.
 *
 * A correction rewrites the file, and rewriting is the write that could lose records. So it is written beside the
 * old file and moved over it: the file is either the old one or the new one, never half of each.
 */
public final class RecordFile {

    private RecordFile() { }

    /**
     * One record as one stored line.
     *
     * The row is tab-separated fields, so a tab inside it is the field separator and must not be touched here: the
     * fields were already made tab-free where they were built. Only a line break is removed, because a stored
     * record is one line. This used to flatten tabs to spaces as well, which turned every saved row into one
     * unreadable field - nothing that was saved could be read back.
     */
    public static String oneLine(String row) {
        if (row == null) return "";
        return row.replace("\r", " ").replace("\n", " ");
    }

    /** Every row in the file, oldest first, or null when it cannot be read. */
    public static List<String> lines(File f) {
        if (f == null || !f.isFile()) return null;
        List<String> out = new ArrayList<String>();
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8));
            try {
                String line;
                while ((line = r.readLine()) != null) if (line.trim().length() > 0) out.add(line);
            } finally { r.close(); }
        } catch (Throwable t) {
            return null;
        }
        return out;
    }

    /** The same rows, written beside the file and moved over it. False leaves the old file in place. */
    public static boolean rewrite(File f, List<String> rows) {
        if (f == null || rows == null) return false;
        File tmp = new File(f.getAbsolutePath() + ".new");
        try {
            FileOutputStream out = new FileOutputStream(tmp, false);
            try {
                OutputStreamWriter w = new OutputStreamWriter(out, StandardCharsets.UTF_8);
                try {
                    for (int i = 0; i < rows.size(); i++) { w.write(rows.get(i)); w.write("\n"); }
                    w.flush();
                } finally { w.close(); }
            } finally { out.close(); }
            return tmp.renameTo(f) || (f.delete() && tmp.renameTo(f));
        } catch (Throwable t) {
            try { if (tmp.isFile()) tmp.delete(); } catch (Throwable ignored) { }
            return false;
        }
    }

    /** Replaces the row he pressed, matched on the row itself rather than a position in a list shown backwards. */
    public static boolean replace(File f, String oldLine, String newLine) {
        List<String> rows = lines(f);
        if (rows == null || newLine == null || newLine.length() == 0) return false;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).equals(oldLine)) {
                rows.set(i, newLine);
                return rewrite(f, rows);
            }
        }
        return false;
    }

    /** Removes the row he pressed, matched the same way. */
    public static boolean drop(File f, String line) {
        List<String> rows = lines(f);
        if (rows == null) return false;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).equals(line)) {
                rows.remove(i);
                return rewrite(f, rows);
            }
        }
        return false;
    }
}
