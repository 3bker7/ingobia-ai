package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * The presses that led nowhere, remembered.
 *
 * <p>Measured on 15 December: three runs on the same news site reached the same two pages and stopped at the same
 * press, and the link store did not change between them. A loop that repeats the same dead press tomorrow is not
 * learning anything, however much it wrote down.
 *
 * <p>So a press that leaves the page where it was is written here, with the page it was pressed on, and the next run
 * does not press it again. It is a small, exact memory: two words and a page title, no guesses about why.
 */
public final class DeadEnds {

    private final File file;
    private final List<String> keys = new ArrayList<String>();
    private int damaged = 0;

    public DeadEnds(File f) {
        file = f;
        load();
    }

    public int size() { return keys.size(); }

    /** How many lines could not be read back. A damaged line is counted, never invented into a memory. */
    public int damaged() { return damaged; }

    /** The key a page and a label make together. */
    static String key(String page, String label) {
        String p = page == null ? "" : page.trim();
        String l = label == null ? "" : label.trim();
        return p + "\t" + l;
    }

    public boolean known(String page, String label) {
        String k = key(page, label);
        for (int i = 0; i < keys.size(); i++) if (keys.get(i).equals(k)) return true;
        return false;
    }

    /** Remember that this press, on this page, led nowhere. False when it could not be written. */
    public boolean add(String page, String label) {
        String k = key(page, label);
        if (known(page, label)) return true;
        keys.add(k);
        return save();
    }

    private void load() {
        if (file == null || !file.isFile()) return;
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.trim().length() == 0) continue;
                if (line.indexOf('\t') < 0) { damaged++; continue; }
                keys.add(line);
            }
        } catch (Exception e) {
            damaged = Math.max(1, damaged);
        } finally {
            if (r != null) try { r.close(); } catch (Exception ignored) { }
        }
    }

    private boolean save() {
        if (file == null) return false;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < keys.size(); i++) sb.append(keys.get(i)).append('\n');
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
