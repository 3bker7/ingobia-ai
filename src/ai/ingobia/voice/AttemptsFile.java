package ai.ingobia.voice;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;

/**
 * The attempt counters, kept in the app's own folder so they survive a restart. One short line, written whole
 * every time it changes: a half-written line is impossible, and a damaged one is ignored rather than guessed.
 */
public final class AttemptsFile implements Attempts.Saver {

    private static final String NAME = "attempts.txt";
    private final File file;

    public AttemptsFile(Context c) {
        file = new File(c.getFilesDir(), NAME);
    }

    @Override public void save(String line) {
        if (line == null) return;
        FileOutputStream out = null;
        try {
            File tmp = new File(file.getParentFile(), NAME + ".new");
            out = new FileOutputStream(tmp);
            out.write(line.getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
            out.close();
            out = null;
            if (!tmp.renameTo(file)) {
                // a rename that fails must not lose the old numbers: copy over, then drop the temp
                FileOutputStream direct = new FileOutputStream(file);
                direct.write(line.getBytes("UTF-8"));
                direct.close();
                tmp.delete();
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (out != null) out.close(); } catch (Throwable ignored) { }
        }
    }

    @Override public String load() {
        RandomAccessFile f = null;
        try {
            if (!file.isFile()) return null;
            f = new RandomAccessFile(file, "r");
            byte[] b = new byte[(int) Math.min(f.length(), 512)];
            f.readFully(b);
            return new String(b, "UTF-8");
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (f != null) f.close(); } catch (Throwable ignored) { }
        }
    }
}
