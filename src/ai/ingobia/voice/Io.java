package ai.ingobia.voice;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;

/**
 * The two small things this app used to borrow from newer Android by accident.
 *
 * String.join and java.nio.file.Files arrived in Android 8 (API 26), while this app says it runs on Android 7.
 * On his phone (Android 9) both would have worked, which is exactly why they were worth finding: a crash on a
 * phone we never see is the worst kind of bug, and the page would have promised a version that could not run.
 */
public final class Io {

    private Io() { }

    /** A file's text, or "" when it cannot be read. Never throws: a missing file is not a crash. */
    public static String readText(File f) {
        if (f == null || !f.exists()) return "";
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return "";
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
        }
    }

    /** The same as String.join, without needing Android 8. */
    public static String join(String sep, String[] parts) {
        if (parts == null || parts.length == 0) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(sep);
            sb.append(parts[i] == null ? "" : parts[i]);
        }
        return sb.toString();
    }

    /** The same, for a list. */
    public static String join(String sep, List<String> parts) {
        if (parts == null || parts.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(parts.get(i) == null ? "" : parts.get(i));
        }
        return sb.toString();
    }
}
