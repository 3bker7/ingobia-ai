package ai.ingobia.voice;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;

/**
 * What he told the app to keep, on his phone only, written the safe way: the new copy is written beside the old one
 * and swapped in, so a killed process or a full disk leaves the last good copy whole.
 *
 * <p>Null from {@link #load} is not the same as an empty store: an unreadable file must be answered for, never
 * reported as «مفيش حاجة محفوظة» when his words are sitting on the disk.
 */
public final class FactsFile {

    private static final String NAME = "facts.tsv";

    private FactsFile() { }

    public static Facts load(Context c) {
        File f = new File(c.getFilesDir(), NAME);
        if (!f.exists()) return new Facts();
        try { return Facts.decode(Io.readText(f)); } catch (Throwable t) { return null; }
    }

    /**
     * Deletes everything he told the app to keep. Returns how many facts were erased, or -1 when the file is still
     * there - the caller says that instead of reporting an erase that did not happen.
     */
    public static int wipe(Context c) {
        Facts f = load(c);
        int n = f == null ? 0 : f.facts.size();
        File file = new File(c.getFilesDir(), NAME);
        if (!file.exists()) return n;
        return file.delete() ? n : -1;
    }

    public static boolean save(Context c, Facts facts) {
        File f = new File(c.getFilesDir(), NAME);
        File tmp = new File(f.getParentFile(), NAME + ".new");
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(tmp);
            out.write(facts.encode().getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
            out.close();
            out = null;
            if (tmp.renameTo(f)) return true;
            if (f.exists() && !f.delete()) return false;
            return tmp.renameTo(f);
        } catch (Throwable t) {
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Throwable ignored) { }
        }
    }
}
