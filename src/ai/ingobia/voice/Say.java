package ai.ingobia.voice;

/**
 * The app may only ever speak states, never an instruction. If a sentence contains a command verb
 * it is replaced before it reaches the speaker, so the microphone can never pick up an order.
 */
public final class Say {

    private static final String[] COMMAND_WORDS = {
            "اتصل", "كلم", "افتح", "ابعت", "شغل", "انشر", "دور", "ابحث", "قول", "رن",
            "call", "open", "send", "play", "search", "say"
    };

    private Say() { }

    public static boolean looksLikeCommand(String text) {
        if (text == null) return false;
        String n = ArabicText.normText(text);
        String[] tok = n.split("\\s+");
        if (tok.length == 0) return false;
        // an order starts with the verb. A sentence that reports what happened carries the verb in the middle -
        // «كتبت الرسالة بس ماقدرتش أبعت — ابعت من هناك» - and it was being replaced with «مش متأكد من اللي اتقال»
        // before it reached the speaker, so he heard that nothing happened and could not tell the message was
        // written and not sent (owner's review of every screen, 19 December). The microphone can only pick up an
        // order, and an order is what starts with one.
        String first = tok[0];
        for (int i = 0; i < COMMAND_WORDS.length; i++) {
            String w = ArabicText.normText(COMMAND_WORDS[i]);
            // a whole word, never a piece of one: «بتتكلم» contains «كلم» and is a state, not an order
            if (first.equals(w)) return true;
        }
        return false;
    }

    /** Whatever comes out of here is what the phone will say out loud. */
    public static String safe(String text) {
        if (text == null || text.trim().length() == 0) return "تمام";
        if (!looksLikeCommand(text)) return text.trim();
        String n = ArabicText.normText(text);
        // NOTE, 14 December: the three sentences here used to be «مفيش مكالمة», «مفيش حاجة اتفتحت» and «مفيش
        // رسالة اتبعتت» - each one an outcome this function never checked. Nothing reaches it today, so the
        // design stays; the words do not assert what we do not know. When this does start firing, the caller
        // that knows the outcome should be the one that speaks it.
        if (n.contains("اتصل") || n.contains("كلم") || n.contains("call")
                || n.contains("افتح") || n.contains("شغل") || n.contains("open") || n.contains("play")
                || n.contains("ابعت") || n.contains("send")) return "مش متأكد من اللي اتقال — مش هعمل حاجة";
        return "مش فاهم";
    }
}
