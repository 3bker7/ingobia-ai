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
        for (int i = 0; i < COMMAND_WORDS.length; i++) {
            String w = ArabicText.normText(COMMAND_WORDS[i]);
            for (int j = 0; j < tok.length; j++) {
                // a whole word, never a piece of one: «بتتكلم» contains «كلم» and is a state, not an order,
                // and replacing it with «مفيش مكالمة» took away the one thing he needed to hear
                if (tok[j].equals(w)) return true;
            }
        }
        return false;
    }

    /** Whatever comes out of here is what the phone will say out loud. */
    public static String safe(String text) {
        if (text == null || text.trim().length() == 0) return "تمام";
        if (!looksLikeCommand(text)) return text.trim();
        String n = ArabicText.normText(text);
        if (n.contains("اتصل") || n.contains("كلم") || n.contains("call")) return "مفيش مكالمة";
        if (n.contains("افتح") || n.contains("شغل") || n.contains("open") || n.contains("play")) return "مفيش حاجة اتفتحت";
        if (n.contains("ابعت") || n.contains("send")) return "مفيش رسالة اتبعتت";
        return "مش فاهم";
    }
}
