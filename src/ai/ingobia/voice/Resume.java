package ai.ingobia.voice;

/**
 * Reading the headers that decide whether a half-downloaded file still belongs to the file on the
 * server. A resumed download that glues two different versions together makes a broken model, so the
 * total size from «Content-Range» has to agree with the size we know.
 */
public final class Resume {

    private Resume() { }

    /** Total size out of «Content-Range: bytes 100-999/32152673», or -1 when the server does not say. */
    public static long total(String contentRange) {
        if (contentRange == null) return -1L;
        int slash = contentRange.lastIndexOf('/');
        if (slash < 0 || slash + 1 >= contentRange.length()) return -1L;
        String tail = contentRange.substring(slash + 1).trim();
        if (tail.length() == 0 || tail.equals("*")) return -1L;
        try {
            long v = Long.parseLong(tail);
            return v > 0 ? v : -1L;
        } catch (Throwable t) {
            return -1L;
        }
    }

    /** False when the server's total says the file changed under us. An unknown total is not a mismatch. */
    public static boolean sameFile(long remoteTotal, long expected) {
        return remoteTotal <= 0 || remoteTotal == expected;
    }

    /** Progress total: the size the server sent, or the size we know when it sent none (-1). */
    public static long totalForProgress(long contentLength, long already, long expected) {
        if (contentLength > 0) return already + contentLength;
        return expected > 0 ? expected : 1L;
    }
}
