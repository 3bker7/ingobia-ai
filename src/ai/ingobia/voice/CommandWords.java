package ai.ingobia.voice;

/**
 * The words the app answers to, which a correction may not replace.
 *
 * <p>Owner's rule, 18 December, after the blind set: «أي كلمة أمر معروفة ممنوع المصحح يغيّرها، وأي تغيير بيغيّر معنى
 * جملة أمر ممنوع». The corrector read «كرر» as «كفر» and «الغي» as «الي», and `Better` judged the swap an improvement
 * because the replacement is a word the corpus knows - so a command became a sentence about disbelief before anything
 * read it.
 *
 * <p>This is the list of words that carry an order. It is deliberately the app's own vocabulary, not a dictionary: a
 * word here is one the app acts on, and a correction that removes it has changed what he asked for.
 */
public final class CommandWords {

    private CommandWords() { }

    /** The verbs of the five families and the control words around them. */
    static final String[] WORDS = {
        "افتح", "افتحلي", "شغل", "شغلي", "شغللي", "اقفل", "قفل", "طفي", "اطفي", "ولع", "شيل", "امسح", "الغي",
        "ألغي", "الغى", "ألغى", "كرر", "كررلي", "عيد", "أعد", "اعد", "كلم", "كلمني", "اتصل", "رن", "رنلي",
        "ابعت", "ابعث", "ارسل", "أرسل", "قول", "قولي", "قوللي", "بلغ", "نبه", "نبهني", "صحيني", "صحيلي",
        "فكر", "فكرني", "ذكرني", "سجل", "سجلها", "اكتب", "اكتبلي", "احسب", "احسبلي", "دور", "دورلي", "ابحث",
        // «زود» و«نزل» are the volume verbs, and «خلي/سيب» are «خلي الواتساب مفتوح»: all four are orders the app acts
        // on, so they stay. «علي» was a mistake - it is a person's name, and having it here forbade the corrector from
        // writing «على» (owner's review, 18 December). «قيس/افصل/وصل» were never orders and are gone too.
        "ابحثلي", "وريني", "شوف", "حط", "حطلي", "ضيف", "ضيفلي", "زود", "نزل", "وطي", "سيب", "خلي",
        "خليها", "سيبها", "اصحي", "أصحى"
    };

    /** True when this word is an order the app acts on. */
    public static boolean is(String w) {
        if (w == null) return false;
        String n = NameSlot.norm(Normalize.of(w)).trim();
        if (n.length() == 0) return false;
        for (int i = 0; i < WORDS.length; i++) {
            if (n.equals(NameSlot.norm(Normalize.of(WORDS[i])))) return true;
        }
        return false;
    }
}
