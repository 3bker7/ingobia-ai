package ai.ingobia.voice;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/** Byte-for-byte backup and atomic replacement of the reminders file. No Android dependency. */
public final class ReminderFile {
    private ReminderFile() { }

    public static byte[] read(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] block = new byte[8192];
            for (int n; (n = in.read(block)) != -1; ) out.write(block, 0, n);
            return out.toByteArray();
        }
    }

    public static String strictText(byte[] raw) throws IOException {
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw)).toString();
    }

    public static void replace(File f, byte[] bytes) throws IOException {
        File tmp = new File(f.getAbsolutePath() + ".tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(tmp, false)) {
                out.write(bytes);
                out.getFD().sync();
            }
            if (!tmp.renameTo(f)) throw new IOException("could not replace reminders file");
        } finally {
            if (tmp.exists()) tmp.delete();
        }
    }

    /** Keep the previous snapshot available even after a successful migration. */
    public static void backup(File active, byte[] original) throws IOException {
        File backup = new File(active.getAbsolutePath() + ".before-alarm-id");
        if (backup.exists() && java.util.Arrays.equals(read(backup), original)) return;
        if (backup.exists()) {
            int n = 2;
            do {
                backup = new File(active.getAbsolutePath() + ".before-alarm-id." + n++);
                if (backup.exists() && java.util.Arrays.equals(read(backup), original)) return;
            } while (backup.exists());
        }
        replace(backup, original);
    }

    /** Save the exact bytes before interpreting a legacy or malformed file. */
    public static String prepare(File active) throws IOException {
        if (!active.exists()) return "";
        byte[] raw = read(active);
        String text;
        try { text = strictText(raw); }
        catch (IOException broken) { backup(active, raw); throw broken; }
        if (!valid(text)) {
            backup(active, raw);
            throw new IOException("invalid reminders list");
        }
        for (String line : text.split("\\r?\\n", -1)) {
            if (line.isEmpty()) continue;
            String[] p = line.split("\\t", -1);
            if (p.length < 4 || p[3].isEmpty()) { backup(active, raw); break; }
        }
        return text;
    }

    /** Do not silently skip malformed rows during a migration or a write. */
    public static boolean valid(String text) {
        java.util.Set<String> ids = new java.util.HashSet<String>();
        for (String line : text.split("\\r?\\n", -1)) {
            if (line.isEmpty()) continue;
            String[] p = line.split("\\t", -1);
            if (p.length < 2 || p.length > 4) return false;
            try { if (Long.parseLong(p[0].trim()) <= 0) return false; }
            catch (NumberFormatException e) { return false; }
            if (p.length >= 3 && !p[2].isEmpty() && !p[2].matches("[HDWMN]:[1-9][0-9]*")) return false;
            if (p.length == 4 && !p[3].isEmpty()
                    && (!p[3].matches("[a-zA-Z0-9-]+") || !ids.add(p[3]))) return false;
        }
        return true;
    }
}
