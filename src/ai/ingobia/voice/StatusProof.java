package ai.ingobia.voice;

import java.util.List;

/**
 * Whether a status was actually posted, from the screen rather than from the composer closing.
 *
 * The flow used to call it a success when the editor disappeared after the send press. The editor disappearing
 * proves the composer closed, and nothing more: he could have gone back, WhatsApp could have closed the sheet
 * for its own reasons, and the status may never have been published. A navigation that worked is not an
 * operation that happened.
 *
 * So the proof is a mark that only a posted status leaves: a "just now" stamp next to his own status, in Arabic
 * or English. When the screen cannot be read at all, the answer is UNREADABLE, which is its own state and is
 * never reported as success.
 */
public final class StatusProof {

    public static final int VERIFIED = 0;
    public static final int ABSENT = 1;
    public static final int UNREADABLE = 2;

    private static final String[] JUST_NOW = {
            "الآن", "منذ لحظات", "لحظات", "منذ دقيقة", "دقيقة", "just now", "now"
    };

    public static final String SAID_UNKNOWN = "مش متأكد إن الحالة اتنشرت — بص في واتساب";

    private StatusProof() { }

    /** @param labels the text of the nodes after the send press, or null when the screen could not be read */
    public static int prove(List<String> labels) {
        if (labels == null) return UNREADABLE;
        for (int i = 0; i < labels.size(); i++) {
            String l = labels.get(i);
            if (l == null) continue;
            String low = l.toLowerCase(java.util.Locale.ROOT).trim();
            if (low.length() == 0) continue;
            for (int k = 0; k < JUST_NOW.length; k++) {
                String mark = JUST_NOW[k];
                if (low.indexOf(mark.toLowerCase(java.util.Locale.ROOT)) >= 0) return VERIFIED;
            }
        }
        return ABSENT;
    }

    public static String said(int verdict) {
        if (verdict == VERIFIED) return "الحالة اتنشرت";
        if (verdict == ABSENT) return "مشفتش الحالة بعد ما بعتّها — بص في واتساب";
        return SAID_UNKNOWN;
    }

    public static boolean isSuccess(int verdict) {
        return verdict == VERIFIED;
    }

    public static String code(int verdict) {
        if (verdict == VERIFIED) return "verified";
        if (verdict == ABSENT) return "absent";
        return "unreadable";
    }
}
