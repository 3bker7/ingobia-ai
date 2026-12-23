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

    /**
     * What the app says to a sentence about a message that has already gone (main, 23 December): «بعته لسارة إنّي مش
     * هاجي امبارح». An acknowledgement, not a refusal and not a claim - the app does not store sent messages, so
     * «سجلت» would be a lie, and «مش بعرف أعملها» is a refusal to something that was not a request. Two words that
     * close the loop, and no question on the end: he said a sentence and finished it.
     */
    public static final String NOTHING_TO_DO = "تمام، مفيش حاجة محتاجة تتعمل.";

    /** True when the sentence is one that must never claim the message left. */
    public static boolean claimsSent(String line) {
        return line != null && line.startsWith("اتبعتت");
    }
}
