package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * What the app came to know, on disk, so it is still there tomorrow.
 *
 * <p>His complaint about the old environment was exact: it is lost after a day. So this is not a log that lives in
 * memory until the process dies - every record is appended to a file, the bytes are forced to the disk before the
 * append is called done, and a restart reads the same records back.
 *
 * <p>Two rules it inherits from the notes and the relations, because they were learned the hard way today:
 * <b>a write that did not land must not look like it did</b> (append returns false), and <b>a damaged line is
 * counted, not invented</b> - one bad line costs one record, never the file.
 *
 * <p>It is capped: the newest {@link #MAX} records are kept, because a phone's storage is not the web and a file
 * that grows forever eventually stops being written at all. The cap is applied by rewriting the file through a
 * sibling and a swap, never by editing it in place.
 */
public final class BrainLog {

    /** How many records are kept. Enough for weeks of browsing, small enough to read in a second. */
    public static final int MAX = 4000;

    private final File file;
    private int damaged = 0;

    public BrainLog(File f) {
        file = f;
    }

    /** Append one record. False when the bytes are not on the disk. */
    public boolean add(BrainStep step) {
        if (file == null || step == null) return false;
        FileOutputStream out = null;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) return false;
            out = new FileOutputStream(file, true);
            out.write((step.json() + "\n").getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) { }
        }
    }

    /** Every record on disk, oldest first. Damaged lines are counted and skipped, never guessed at. */
    public List<String> read() {
        List<String> out = new ArrayList<String>();
        damaged = 0;
        if (file == null || !file.isFile()) return out;
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.trim().length() == 0) continue;
                if (line.startsWith("{") && line.endsWith("}")) out.add(line);
                else damaged++;
            }
        } catch (Exception e) {
            damaged = Math.max(1, damaged);
            return out;
        } finally {
            if (r != null) try { r.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    public int damaged() { return damaged; }

    public int count() { return read().size(); }

    /** Keep the newest {@link #MAX} records. Written through a sibling and swapped, so a failure leaves the old file. */
    public boolean trim() {
        List<String> lines = read();
        if (lines.size() <= MAX) return true;
        List<String> keep = lines.subList(lines.size() - MAX, lines.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < keep.size(); i++) sb.append(keep.get(i)).append('\n');
        File tmp = new File(file.getAbsolutePath() + ".new");
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(tmp);
            out.write(sb.toString().getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
            out.close();
            out = null;
            if (!tmp.renameTo(file)) {
                if (!file.delete() || !tmp.renameTo(file)) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) { }
            if (tmp.isFile()) tmp.delete();
        }
    }

    /** How many records say a given thing, for the questions that only a whole file can answer. */
    public int countKind(String kind) {
        int n = 0;
        List<String> lines = read();
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).contains("\"kind\":\"" + kind + "\"")) n++;
        }
        return n;
    }
}
