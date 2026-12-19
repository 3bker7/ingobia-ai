package ai.ingobia.voice;

/**
 * «اقرا الملاحظات» and «اقرا آخر رسالة»: a request to read something back, not a request to write or to send.
 *
 * <p>Owner's seventh set, U14 and U07 (19 December): «اقرا الملاحظات» was written down as a note with those words in it, and
 * «اقرا آخر رسالة» asked «أبعت لمين». Reading something back is the opposite of both, and it is the one thing an old man
 * asks for when he cannot see the screen.
 *
 * <p>Whole words only, and the verb has to be a reading verb: «اكتب ملاحظة» stays a note, «ابعت رسالة» stays a message.
 */
public final class ReadOut {

    public static final String NOTES = "NOTES", MESSAGE = "MESSAGE", REPLY = "REPLY";

    private ReadOut() { }

    static final String[] VERBS = {"اقرا", "اقرأ", "اقرالي", "اقرألي", "اقرأها", "اقراها", "قوللي", "قوليلي", "قرا"};
    static final String[] NOTE_WORDS = {"الملاحظات", "ملاحظات", "ملاحظاتي", "النوتة", "نوتة", "المذكرات", "مذكراتي"};
    static final String[] MESSAGE_WORDS = {"الرسالة", "رسالة", "الرسايل", "الرسائل", "المسجات", "مسجات", "المسج",
        "الرسالة الاخيرة", "الرسالة الأخيرة"};

    /** {@link #NOTES}, {@link #MESSAGE}, or "" when the sentence is not a request to read something back. */
    public static String what(String said) {
        String[] w = words(said);
        if (w.length == 0) return "";
        // «رد على ماما» is answered by the app's own line before the reading verbs are looked at
        if (has(w, new String[]{"رد", "ردي", "ردى", "جاوب", "جاوبي"}) && has(w, new String[]{"على", "علي"})) return REPLY;
        if (!has(w, VERBS)) return "";
        boolean notes = has(w, NOTE_WORDS);
        boolean msg = has(w, MESSAGE_WORDS);
        if (notes && !msg) return NOTES;
        if (msg && !notes) return MESSAGE;
        if (notes && msg) return NOTES;   // «اقرا ملاحظات آخر رسالة» is still the notes
        return "";
    }

    /** What the app says when it cannot read a message: the truth, not a question about who to send to. */
    public static String cannotReadMessage() {
        return "مش بقدر أقرا الرسايل لوحدي — افتحلي واتساب وأنا أقرا اللي على الشاشة";
    }

    /** What the app says when he asks it to answer a message by itself. */
    public static String cannotReply() {
        return "مش بقدر أرد على الرسايل لوحدي — افتحلي واتساب وأنا أرد";
    }

    static String[] words(String s) {
        String n = NameSlot.norm(Normalize.of(s));
        return n.length() == 0 ? new String[0] : n.split("\\s+");
    }

    static boolean has(String[] w, String[] list) {
        for (int i = 0; i < w.length; i++) {
            String b = w[i].startsWith("ال") && w[i].length() > 3 ? w[i].substring(2) : w[i];
            for (int j = 0; j < list.length; j++) {
                String t = NameSlot.norm(Normalize.of(list[j]));
                if (w[i].equals(t) || b.equals(t)) return true;
            }
        }
        return false;
    }
}
