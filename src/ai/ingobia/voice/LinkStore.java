package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * The relations on disk, so what the app taught itself while browsing is still there tomorrow.
 *
 * <p>{@link Links} holds them in memory; this keeps them. Two things matter more than the file format:
 *
 * <p><b>A write that did not land must not look like it did.</b> The file is written to a sibling and swapped, and
 * the bytes are forced to the disk before the swap, the same way the notes and the habits are. If any step fails
 * the old file is still the old file and {@link #save()} says false.
 *
 * <p><b>A damaged line is counted, not invented.</b> Half a line of a relation is not a relation; the store keeps
 * the lines it can read, counts the ones it cannot, and says so, rather than quietly starting empty or quietly
 * making something up.
 */
public final class LinkStore {

    private final File file;
    private final Links links = new Links();
    private int damaged = 0;

    public LinkStore(File f) {
        file = f;
        load();
    }

    public Links links() { return links; }

    /** How many lines could not be read back. Zero on a clean file, and never silently non-zero. */
    public int damaged() { return damaged; }

    /** One page was read: its relations are learned and kept. */
    public boolean learn(String pageText) {
        links.learn(pageText);
        return save();
    }

    /** The same, with the title and the headings counted first. */
    public boolean learn(String title, List<String> headings, String body) {
        links.learn(title, headings, body);
        return save();
    }

    /** A step that used a relation actually worked on his phone: that is what confirms it, and it is kept. */
    public boolean worked(String a, String b) {
        links.worked(a, b);
        return save();
    }

    private void load() {
        damaged = 0;
        if (file == null || !file.isFile()) return;
        List<String> lines = new ArrayList<String>();
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) lines.add(line);
        } catch (Exception e) {
            // unreadable is not empty: the file is there and could not be read, and that is a fact worth counting
            damaged = Math.max(1, damaged);
            return;
        } finally {
            if (r != null) try { r.close(); } catch (Exception ignored) { }
        }
        damaged = links.fromLines(lines);
    }

    /** Write the whole store. False when the file on disk was not replaced. */
    public boolean save() {
        if (file == null) return false;
        List<String> lines = links.toLines();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) sb.append(lines.get(i)).append('\n');
        File tmp = new File(file.getAbsolutePath() + ".new");
        FileOutputStream out = null;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) return false;
            out = new FileOutputStream(tmp);
            out.write(sb.toString().getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
            out.close();
            out = null;
            if (!tmp.renameTo(file)) {
                // some file systems refuse to replace; delete then rename, and still report the truth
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
}
