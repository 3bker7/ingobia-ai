package ai.ingobia.voice;

/**
 * The memory on disk, as a snapshot plus a log of what changed since.
 *
 * <p>Ahmed's app is for people who will not wait. Until 22 December every turn rewrote the whole memory file:
 * {@code Maps.writeMemory} truncated it and wrote every record again, and {@code HeardStore.save} walked every
 * sentence it had ever heard first. On a slow phone with a memory a month old that is a turn that takes seconds, and
 * row 575 on 8.93 sat 37 seconds with nothing to show (22 December).
 *
 * <p>So a turn appends one line. The snapshot is rewritten only when the log has grown past {@link #COMPACT_AT}, and
 * that rewrite is one pass over a file that is already in memory. Reading merges the two, newest answer winning,
 * exactly as {@link Memory} does in memory.
 */
public final class MemoryFile {

    /** How many log lines are allowed before the snapshot is rewritten once. */
    public static final int COMPACT_AT = 200;

    private MemoryFile() { }

    /** One record as it goes on disk: kind, key, value, time. Tabs and newlines inside a value become spaces. */
    public static String record(String kind, String key, String value, long at) {
        return clean(kind) + "\t" + clean(key) + "\t" + clean(value) + "\t" + at;
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim();
    }

    /** How many records a piece of text holds. A blank line is not a record. */
    public static int lines(String text) {
        if (text == null || text.length() == 0) return 0;
        int n = 0;
        String[] f = text.split("\n");
        for (int i = 0; i < f.length; i++) if (f[i].trim().length() > 0) n++;
        return n;
    }

    /** True when the log is long enough that the next write should fold it into the snapshot. */
    public static boolean needsCompact(String log) {
        return lines(log) >= COMPACT_AT;
    }

    /**
     * The snapshot with the log applied on top: the newest answer for a key wins, and a malformed line is dropped
     * rather than trusted. This is the only place the two files are put together.
     */
    public static String merge(String snapshot, String log) {
        Memory m = Memory.load(snapshot == null ? "" : snapshot);
        if (log != null && log.length() > 0) {
            String[] rows = log.split("\n");
            for (int i = 0; i < rows.length; i++) {
                String row = rows[i];
                if (row == null || row.trim().length() == 0) continue;
                String[] f = row.split("\t");
                if (f.length != 4) continue;
                long at = 0;
                try { at = Long.parseLong(f[3].trim()); } catch (Throwable ignored) { continue; }
                m.correct(f[0], f[1], f[2], at);
            }
        }
        return m.save();
    }
}
