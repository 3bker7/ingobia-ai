package ai.ingobia.voice;

import java.io.File;

/**
 * The rules behind every pack failure, as plain Java so each one is tested without a phone:
 * how much room is needed, when a download resumes and when it must start over, what a real zip
 * answer looks like, which paths may be unpacked, and where the model folder is.
 * The messages here are the exact words the owner hears.
 */
public final class PackRules {

    public static final long ZIP_BYTES = 104351896L;
    public static final long UNPACKED_BYTES = 288L * 1024L * 1024L;

    public static final String MSG_NO_SPACE = "المساحة مش كفاية — محتاج " + (neededBytes() / (1024L * 1024L)) + " ميجا فاضية";
    public static final String MSG_BAD_FILE = "الحزمة ناقصة أو بايظة — نزّلها تاني";
    public static final String MSG_NO_NET = "مفيش نت — الحزمة محتاجة تنزيل";
    /** The connection dropped in the middle. His internet is fine; the download is not. */
    public static final String MSG_DROPPED = "التنزيل اتقطع — جرّب تاني، بيكمّل من نفس المكان";
    public static final String MSG_SERVER = "السيرفر مش بيرد — جرّب بعد شوية";
    public static final String MSG_MIC_OFF = "إذن المايك مقفول — افتح الإعدادات واسمحله";
    public static final String MSG_KILLED = "النظام وقف السماع — بيرجع لوحده";
    public static final String MSG_MEMORY = "الرام خلصت — جربت تاني مرة واحدة";
    public static final String MSG_LEARN_AGAIN = "الشاشة اتغيرت — علّمني الطريق من جديد";

    public static final int APPEND = 1;
    public static final int RESTART = 2;
    public static final int FAIL = 3;

    private PackRules() { }

    /** Parts, the joined file and the unpacked model all exist at the same time, so this is the peak. */
    /**
     * The room the download needs at its worst moment. A part is deleted only after the joined file has
     * absorbed it, so the moment when both exist is real: the parts and the joined file together are one
     * zip's worth twice over, plus the unpacked model. 5.37 asked for less than this; a download that dies at
     * the join for want of 60 MB costs him the whole thing, so the ask is the true peak and the message he
     * hears carries the same number.
     */
    public static long neededBytes() { return ZIP_BYTES * 2L + UNPACKED_BYTES; }

    /** An unknown size (the phone would not say) is not treated as a failure. */
    public static boolean enoughSpace(long freeBytes) { return freeBytes < 0 || freeBytes >= neededBytes(); }

    /** What to do with a part we already have some of, given the server's answer. */
    public static int resume(long have, int code) {
        if (code == 206) return have > 0 ? APPEND : RESTART;
        if (code == 200) return RESTART;          // the whole file came: appending would double it
        if (code == 416) return RESTART;          // our offset is past the end: the file changed
        return FAIL;                              // 404, 500, a captive portal login page …
    }

    /** A real part is a binary of the size we expect; an HTML page or a short body is not the pack. */
    public static boolean acceptZip(String contentType, long contentLength, long expected) {
        if (contentType != null) {
            String t = contentType.toLowerCase(java.util.Locale.ROOT);
            if (t.indexOf("html") >= 0 || t.indexOf("text/") == 0 || t.indexOf("json") >= 0) return false;
        }
        return contentLength == expected;
    }

    /** No entry may land outside the folder it is unpacked into. */
    public static boolean inside(String rootCanonical, String candidateCanonical) {
        if (rootCanonical == null || candidateCanonical == null) return false;
        String root = rootCanonical.endsWith(File.separator) ? rootCanonical : rootCanonical + File.separator;
        return candidateCanonical.startsWith(root);
    }

    /** A folder with the config, the decoding graph and the acoustic model — the three that must be there. */
    public static boolean looksLikeModel(File d) {
        return d != null && d.isDirectory()
                && new File(d, "conf/model.conf").isFile()
                && new File(d, "graph").isDirectory()
                && new File(d, "am").isDirectory();
    }

    /** Finds the model folder wherever the zip put it: the root name is never assumed. */
    public static File findModel(File root, int depth) {
        if (root == null || !root.isDirectory() || depth > 3) return null;
        if (looksLikeModel(root)) return root;
        File[] kids = root.listFiles();
        if (kids == null) return null;
        for (int i = 0; i < kids.length; i++) {
            if (!kids[i].isDirectory()) continue;
            File hit = findModel(kids[i], depth + 1);
            if (hit != null) return hit;
        }
        return null;
    }

    /** The line the owner hears about the pack, or "" when there is nothing wrong. */
    public static String packProblem(boolean ready, String wantSha, String gotSha) {
        if (ready) return "";
        if (gotSha != null && gotSha.length() > 0 && !gotSha.equals(wantSha)) return MSG_BAD_FILE;
        return MSG_NO_NET;
    }

    /** After the system kills the service the listening comes back on its own, if he had it on. */
    public static boolean shouldRestartListening(boolean userWantsListening, boolean serviceAlive) {
        return userWantsListening && !serviceAlive;
    }

    /** One retry after running out of memory, then a plain message. Never a loop. */
    public static boolean shouldRetryAfterMemory(int attemptsSoFar) { return attemptsSoFar < 1; }

    /** The download as it is written on the card: the measured parts, rounded down, never the wish. */
    public static final String MB_LINE = "١٠٤ ميجا";

    /** What it occupies on the phone after it is unpacked, in the same words. */
    public static final String ON_PHONE_LINE = "٣٠٢ ميجا";

    /** Free space the install needs while it is happening: the parts, the unpack, and room to move. */
    public static final String NEEDS_FREE_LINE = "٥١٠ ميجا";
}
