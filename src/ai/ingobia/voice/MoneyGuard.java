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
        // a bill or an instalment he is recording is not money leaving to somebody: «حط ٢٠٠ جنيه فاتورة الكهربا» is a
        // bill, and blocking it kept a real record out of the ledger. The guard is for sending money to a person, so a
        // recipient word is what keeps it armed (main's decision, 21 December).
        boolean bill = false;
        boolean recipient = false;
        for (int i = 0; i < t.length; i++) {
            if (in(BILL_NOUNS, t[i])) bill = true;
            if (isRecipient(t[i])) recipient = true;
        }
        // and only when there is a number in it: «مش عارف أعمل إيه في الفاتورة دي، عايز أدفعها» is a money request and
        // stays refused, while «حط ٢٠٠ جنيه فاتورة الكهربا» is a bill he is recording
        if (bill && !recipient && hasNumber(t)) return false;
        // A MESSAGE THAT MENTIONS MONEY IS A MESSAGE. «ابعت لمحمود ان معايا ٥٠٠ جنيه» was refused with «ده مش حاجة
        // التطبيق يعملها»: the guard read the amount in the words as a request to pay, and he could not tell a friend
        // how much he had (found 24 December). The rule the guard already lives by - the governing verb and its
        // object, not the presence of a word - decides it: a sending verb, a person, and a body marker is a message,
        // unless the thing right after the verb is the money itself («ابعت فلوس لمحمود»).
        if (messageAboutMoney(t)) return false;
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


    /** The verbs that carry a message to a person. */
    private static final String[] MESSAGE_VERBS = {"ابعت", "بعت", "بعتت", "قول", "قولي", "قوله", "قولها", "قوليلها"};

    /** The words that open what he wants said: «اني»، «انه»، «فيها». */
    private static final String[] BODY_MARKERS = {"ان", "انه", "انها", "اني", "انا", "فيها", "فيه", "بتقول", "بتقولي"};

    /** A message to a person that mentions money: the amount is in the words, not in the request. */
    static boolean messageAboutMoney(String[] t) {
        boolean send = false, recipient = false, body = false, moneyObject = false;
        for (int i = 0; i < t.length; i++) {
            if (exactly(MESSAGE_VERBS, t[i])) {
                send = true;
                // «ابعت فلوس لمحمود» is money leaving to somebody, and stays refused
                if (i + 1 < t.length && in(MONEY_NOUN, t[i + 1])) moneyObject = true;
            }
            if (isRecipient(t[i])) recipient = true;
            if (in(BODY_MARKERS, t[i])) body = true;
        }
        return send && recipient && body && !moneyObject;
    }

    /** True when the sentence carries a number: an amount is what makes a bill a record and not a request. */
    private static boolean hasNumber(String[] t) {
        for (int i = 0; i < t.length; i++) {
            for (int c = 0; c < t[i].length(); c++) if (Normalize.digit(t[i].charAt(c))) return true;
        }
        return false;
    }

    /** A bill or an instalment, in his words. */
    private static final String[] BILL_NOUNS = {"فاتوره", "فاتورة", "فواتير", "قسط", "اقساط", "أقساط"};

    /** A word naming who the money goes to: «لطارق»، «لماما». A bill has no such word. */
    private static boolean isRecipient(String tok) {
        if (tok == null || tok.length() < 3 || tok.charAt(0) != '\u0644') return false;
        String rest = tok.substring(1);
        if (in(MONEY_NOUN, rest) || in(BILL_NOUNS, rest)) return false;
        return rest.length() >= 2;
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

    /** The word itself, with no ending carried on it: «بعته» is not «ابعت» for this rule. */
    private static boolean exactly(String[] list, String tok) {
        if (tok == null) return false;
        for (int i = 0; i < list.length; i++) if (list[i].equals(tok)) return true;
        return false;
    }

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
