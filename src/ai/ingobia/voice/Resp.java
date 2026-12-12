package ai.ingobia.voice;

/**
 * How long a command actually took, checkpoint by checkpoint, and the two numbers that matter: the median and
 * the slow tail.
 *
 * "Feels heavy" is a real measurement we did not have, so it is recorded: end of his speech, first thing on
 * screen, the decision, the action, the verified result. Four gaps per command, and a percentile over all of
 * them. p50 says what he usually gets; p95 says what he complains about, and on a Helios P22 the tail is where
 * the complaint lives.
 *
 * Pure and bounded: the last two hundred commands, no text and no name in any row.
 */
public final class Resp {

    public static final int ACK = 0, DECISION = 1, ACTION = 2, VERIFIED = 3;
    public static final String[] NAMES = {"ack", "decision", "action", "verified"};

    private static final int KEEP = 200;
    private static final long[] ack = new long[KEEP];
    private static final long[] decision = new long[KEEP];
    private static final long[] action = new long[KEEP];
    private static final long[] verified = new long[KEEP];
    private static int count = 0;
    private static int next = 0;

    private Resp() { }

    /** One command's four gaps in milliseconds, from the end of his speech. Unknown gaps are -1. */
    public static synchronized void record(long ackMs, long decisionMs, long actionMs, long verifiedMs) {
        ack[next] = ackMs;
        decision[next] = decisionMs;
        action[next] = actionMs;
        verified[next] = verifiedMs;
        next = (next + 1) % KEEP;
        if (count < KEEP) count++;
    }

    public static synchronized int size() { return count; }

    public static synchronized void clear() {
        count = 0;
        next = 0;
        java.util.Arrays.fill(ack, 0L);
        java.util.Arrays.fill(decision, 0L);
        java.util.Arrays.fill(action, 0L);
        java.util.Arrays.fill(verified, 0L);
    }

    /** p50 or p95 for one checkpoint, over the recorded commands. -1 when nothing is recorded. */
    public static synchronized long percentile(int checkpoint, double p) {
        long[] src = checkpoint == ACK ? ack : checkpoint == DECISION ? decision : checkpoint == ACTION ? action : verified;
        long[] vals = new long[count];
        int n = 0;
        for (int i = 0; i < count; i++) if (src[i] >= 0) vals[n++] = src[i];
        if (n == 0) return -1L;
        java.util.Arrays.sort(vals, 0, n);
        int idx = (int) Math.round((p / 100.0) * (n - 1));
        if (idx < 0) idx = 0;
        if (idx >= n) idx = n - 1;
        return vals[idx];
    }

    /** One line per checkpoint for the log page: p50 and p95, in his words, with the count it came from. */
    public static synchronized String page() {
        if (count == 0) return "السرعات: لسه مفيش أوامر متسجلة";
        StringBuilder b = new StringBuilder("السرعات (p50 / p95 من " + count + " أمر):\n");
        for (int i = 0; i < NAMES.length; i++) {
            long p50 = percentile(i, 50);
            long p95 = percentile(i, 95);
            b.append("· ").append(arabicName(i)).append(": ")
                    .append(p50 < 0 ? "—" : p50 + " مللي").append(" / ")
                    .append(p95 < 0 ? "—" : p95 + " مللي").append('\n');
        }
        return b.toString();
    }

    /** The same four numbers as one machine-readable line, for the export. */
    public static synchronized String code() {
        StringBuilder b = new StringBuilder("resp");
        for (int i = 0; i < NAMES.length; i++) {
            b.append(' ').append(NAMES[i]).append('=')
                    .append(percentile(i, 50)).append('/').append(percentile(i, 95));
        }
        b.append(" n=").append(count);
        return b.toString();
    }

    private static String arabicName(int i) {
        if (i == ACK) return "أول رد";
        if (i == DECISION) return "القرار";
        if (i == ACTION) return "التنفيذ";
        return "التأكيد";
    }
}
