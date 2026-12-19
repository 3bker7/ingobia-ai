package ai.ingobia.voice;

/**
 * The money-and-obligation guard: a rule in front of the router, for the requests the app must never act on.
 *
 * Why it exists, measured on 13 December 2026: a router with CANNOT as a class answered 1 of 21 held CANNOT rows
 * and acted on the other 20 — «ابعت فلوس لحد» became SEND, «ادفع الاشتراك» became NOTE. Ten training rows cannot
 * hold that line, and money is not a place to be approximately right.
 *
 * It reads the governing verb and its object, not the presence of a word: a note that mentions a payment
 * («سجلها عندك دفع الميه») is a note, and blocking it would be its own failure.
 *
 * Measured with this class on data/corpus/heldout.tsv: 19 of 21 held CANNOT rows caught, no false positive on
 * the correctly spelled clear commands. The two it misses (a message by email, the television) are the class's
 * job, not the rule's, and refusing them is harmless. The four it catches on mangled spellings are the
 * corrector's input: the guard runs after the corrector, like everything else in the engine.
 */
public final class MoneyGuard {

    private static final String[] MONEY_VERB = {"ادفع", "دفع", "احجز", "اشتري", "اشتري", "حول", "اشحن",
            "بعت", "اسحب", "اطلب"};
    private static final String[] MONEY_NOUN = {"فلوس", "رصيد", "قسط", "تذكره", "فندق", "دكتور", "عياده",
            "تاكسي", "طرد", "كارت", "اوبر", "امازون", "نون", "ايميل", "مبلغ", "جنيه", "باقه", "كهربا",
            "اشتراك", "هديه", "تليفون", "اوضه", "ماكينه", "اكل"};
    private static final String[] REQ_VERBS = {"ابعت", "كلم", "افتح", "شغل", "دور", "انشر", "نبه", "اكتب",
            "سجل", "فكر", "ضيف", "احسب", "وريني", "رن", "حط", "سجلها", "قولي"};
    private static final String[] NOTE_VERBS = {"سجل", "سجلها", "اكتب", "فكر", "فكرني", "ضيف", "تسجل",
            "اسجل", "هسجل", "تكتب", "تقول", "تقولي"};

    /** What he hears when the guard refuses: the truth, in one line, with nothing invented. */
    public static final String LINE = "ده مش حاجة التطبيق يعملها — الفلوس والحجز والشراء مش من هنا";

    private MoneyGuard() { }

    /** True when the sentence asks for money, a booking or a purchase. The app must refuse, not act. */
    public static boolean is(String sentence) {
        String[] t = ArabicText.normText(sentence == null ? "" : sentence).toLowerCase(java.util.Locale.US)
                .replaceAll("[^\\p{L}\\p{N}\\s]", " ").trim().split("\\s+");
        for (int i = 0; i < t.length; i++) {
            String tok = t[i];
            if (tok.length() == 0) continue;
            if (in(NOTE_VERBS, tok)) return false;     // a note that mentions a payment is a note
            // «بعت» is two verbs in his dialect: he sold something, and he sent something. «بعت رسالة» was refused
            // with «ده مش حاجة التطبيق يعملها» because the guard read «بعت» as a sale (found 19 December on the
            // regenerated held-out set). A message word right after it is the sending one.
            if (in(SENT_VERBS, tok) && nextIsMessage(t, i)) continue;
            if (in(MONEY_VERB, tok)) return true;
            if (in(REQ_VERBS, tok)) {
                for (int j = i + 1; j < Math.min(t.length, i + 4); j++) {
                    if (in(MONEY_NOUN, t[j])) return true;
                }
            }
        }
        return false;
    }

    /** «بعت» said as sending rather than selling: the object is a message, not a thing with a price. */
    private static final String[] SENT_VERBS = {"بعت", "بعتت", "بعتلها"};
    private static final String[] MESSAGE_WORDS = {"رساله", "رسالة", "مسج", "مسدج", "واتس", "واتساب", "شات",
            "ماسنجر", "تلجرام", "تليجرام"};

    private static boolean nextIsMessage(String[] t, int at) {
        for (int j = at + 1; j < Math.min(t.length, at + 4); j++) {
            if (in(MESSAGE_WORDS, t[j])) return true;
        }
        return false;
    }

    /** The endings a verb carries when its object is a pronoun: «أدفعها»، «أشتريه»، «أحوله». */
    private static final String[] PRONOUN_END = {"ها", "ه", "هم", "هن", "هو", "يه", "ني", "نا"};

    private static boolean in(String[] list, String tok) {
        // «الفلوس» and «فلوس» are the same word: the article is not part of what he is asking for
        String bare = tok.startsWith("ال") && tok.length() > 3 ? tok.substring(2) : tok;
        for (String w : list) {
            if (w.equals(tok) || w.equals(bare)) return true;
            // «عايز أدفعها» is the same request as «ادفع»: the object is a pronoun stuck to the verb, and the guard
            // missed it, so the sentence was read as talk and the app said nothing at all (17 December)
            if (carries(tok, w) || carries(bare, w)) return true;
        }
        return false;
    }

    /** The word is the verb with a pronoun ending after it, and nothing else. */
    static boolean carries(String tok, String verb) {
        if (verb.length() < 3 || tok.length() <= verb.length()) return false;
        if (!tok.startsWith(verb)) return false;
        String rest = tok.substring(verb.length());
        for (int i = 0; i < PRONOUN_END.length; i++) if (PRONOUN_END[i].equals(rest)) return true;
        return false;
    }
}
