package ai.ingobia.voice;

/**
 * The whole log, kept in one place so the page behind the header and the lines at the bottom of the
 * settings screen can never disagree. Newest line first. It lives in memory for as long as the app
 * process does, and it is seeded once from the on-disk trail so what happened while no screen was open
 * is still there.
 *
 * No Android code in here on purpose: the buffer and its cap are testable off a phone.
 */
public final class LogBook {

    /** Enough history to see a pattern, few enough that nothing becomes a document. */
    public static final int MAX_LINES = 400;

    private static final StringBuilder MEM = new StringBuilder();

    private LogBook() { }

    public static void add(String line) {
        if (line == null) return;
        String one = line.replace('\n', ' ').trim();
        if (one.length() == 0) return;
        synchronized (MEM) {
            MEM.insert(0, one + "\n");
            int lines = countLines(MEM);
            while (lines > MAX_LINES) {
                int last = MEM.lastIndexOf("\n", MEM.length() - 2);
                if (last < 0) { MEM.setLength(0); break; }
                MEM.setLength(last + 1);
                lines--;
            }
        }
    }

    /** The trail from disk, used only when nothing has been added in this process yet. */
    public static void seed(String trail) {
        if (trail == null || trail.trim().length() == 0) return;
        synchronized (MEM) {
            if (MEM.length() > 0) return;
            MEM.append(trail.trim()).append('\n');
        }
    }

    public static String text() {
        synchronized (MEM) { return MEM.toString().trim(); }
    }

    public static int size() {
        synchronized (MEM) { return countLines(MEM); }
    }

    public static void clear() {
        synchronized (MEM) { MEM.setLength(0); }
    }

    private static int countLines(CharSequence s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '\n') n++;
        return n;
    }
}
