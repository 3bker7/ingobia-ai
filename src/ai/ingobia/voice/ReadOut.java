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

    public static final String NOTES = "NOTES", MESSAGE = "MESSAGE", REPLY = "REPLY", DELETE = "DELETE";

    private ReadOut() { }

    static final String[] VERBS = {"اقرا", "اقرأ", "اقرالي", "اقرألي", "اقرأها", "اقراها", "قوللي", "قوليلي", "قرا",
            // «وريني الملاحظات» and «اعرض الملاحظات» are the same request as «اقرا الملاحظات», and the app asked
            // «أفتح إيه؟» while the reading path sat right there (swept 20 December, every note verb)
            "وريني", "ورينى", "ورينيهالي", "اعرض", "أعرض", "عرض"};
    static final String[] NOTE_WORDS = {"الملاحظات", "ملاحظات", "ملاحظاتي", "النوتة", "نوتة", "المذكرات", "مذكراتي",
            // the singular: «اقرا آخر ملاحظة» was written down as a note whose text was the sentence itself
            "ملاحظة", "ملاحظه", "ملحظه", "الملاحظة", "الملاحظه", "ملاحظتى", "ملاحظتي", "آخر ملاحظة", "اخر ملاحظه"};

    /** The verbs that ask to write something down: a sentence with one of these is a note, never a reading. */
    static final String[] WRITE = {"اكتب", "اكتبلي", "اكتبلى", "اكتبهالي", "سجل", "سجللي", "سجلها", "دون", "دوّن",
            "دونلي", "دوّنلي", "احفظ", "احفظها", "ضيف", "خلي"};
    static final String[] MESSAGE_WORDS = {"الرسالة", "رسالة", "الرسايل", "الرسائل", "المسجات", "مسجات", "المسج",
        "الرسالة الاخيرة", "الرسالة الأخيرة"};

    /** {@link #NOTES}, {@link #MESSAGE}, or "" when the sentence is not a request to read something back. */
    public static String what(String said) {
        String[] w = words(said);
        if (w.length == 0) return "";
        // «رد على ماما» is answered by the app's own line before the reading verbs are looked at
        if (has(w, new String[]{"رد", "ردي", "ردى", "جاوب", "جاوبي"}) && has(w, new String[]{"على", "علي"})) return REPLY;
        boolean notes = has(w, NOTE_WORDS);
        boolean write = has(w, WRITE);
        // a place inside a program is not a reading: «وريني رسالة خاصة في الواتساب» opens WhatsApp at the message,
        // and the reading path answered «مش بقدر أقرا الرسايل» (found 20 December when the suite ran the row)
        for (int i = 0; i < w.length; i++) if (KnownApps.exact(w[i])) return "";
        boolean del = notes && has(w, new String[]{"امسح", "أمسح", "مسح", "شيل", "احذف", "أحذف", "الغي", "ألغي"});
        if (del && !write) return DELETE;
        if (!has(w, VERBS)) {
            // «آخر ملاحظة» and «الملاحظات» on their own are a request to read, and they were saved as notes whose
            // text was the sentence (swept 20 December). A write verb keeps it a note: «اكتب ملاحظة» still asks.
            return notes && !write ? NOTES : "";
        }
        boolean msg = has(w, MESSAGE_WORDS);
        // «امسح آخر ملاحظة» is not a reading and not a note to save: the store has no delete, and the honest answer
        // is that it does not (swept 20 December, every note verb)
        if (notes && !msg && has(w, new String[]{"امسح", "أمسح", "مسح", "شيل", "احذف", "أحذف", "الغي", "ألغي"}))
            return DELETE;
        if (notes && !msg) return NOTES;
        if (msg && !notes) return MESSAGE;
        if (notes && msg) return NOTES;   // «اقرا ملاحظات آخر رسالة» is still the notes
        return "";
    }

    /** What the app says when he asks it to delete a note: it cannot, and it says so instead of reading one out. */
    public static String cannotDeleteNote() {
        return "مش بعرف أمسح ملاحظة — الملاحظات بتتزاد وبتتقرا بس";
    }

    /**
     * Whether the sentence opens with a verb that asks to read something out. Used as a guard on the notes path:
     * a reading request must never end up as a note, whatever the classifier called it.
     */
    public static boolean readLead(String said) {
        String[] w = words(said);
        if (w.length == 0) return false;
        return has(w, new String[]{"اقرا", "اقرأ", "اقرالي", "اقرألي", "قوللي", "قرا", "وريني", "ورينى",
                "اعرض", "أعرض", "شوف"});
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
