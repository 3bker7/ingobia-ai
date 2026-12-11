package ai.ingobia.voice;

/**
 * The three ways a message can end, as three different sentences. Only the first one claims it left the
 * phone; a message that was typed but not sent, and one where the send button was never found, each say
 * what actually happened so he knows whether to press send himself.
 */
public final class SendWords {

    private SendWords() { }

    /** Said only after the box was checked and the message is gone. */
    public static String sentTo(String name) {
        String who = name == null || name.trim().length() == 0 ? "الرقم ده" : name.trim();
        return "اتبعتت لـ«" + who + "»";
    }

    /** Typed in the box, but the send could not be pressed or could not be proven. */
    public static final String TYPED_NOT_SENT = "كتبت الرسالة بس ماقدرتش أبعت — ابعت من هناك";

    /** Typed, but no send button was found at all. */
    public static final String NO_SEND_BUTTON =
            "مش لاقي زرار الإرسال في واتساب — الرسالة لسه في الخانة، ابعت من هناك";

    /** True when the sentence is one that must never claim the message left. */
    public static boolean claimsSent(String line) {
        return line != null && line.startsWith("اتبعتت");
    }
}
