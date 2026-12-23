package ai.ingobia.voice;

/**
 * «مش» in front of an order is a refusal, and a refusal is not executed.
 *
 * <p>Found 24 December measuring the detail: «مش افتح الواتس» opened WhatsApp, «بلاش تفتح الواتس» opened it, and
 * «مش عايز تفتح الواتس» opened it. He said no and the app said yes.
 *
 * <p>Main's rule, 24 December: a negation word before an order means nothing runs, and the app says a short line so he
 * knows it heard. The scope is narrow on purpose - the negation counts only at the start of the sentence or right
 * before the order («مش افتح الواتس»، «أنا مش عايز أفتح الواتس»، «بلاش تفتح الواتس»), never any «مش» anywhere, because
 * «افتح واتساب مش التلجرام» is an order with a comparison in it. And a negation before a word about a state is not a
 * refusal at all: «مش لاقي واتساب» is him saying he could not find it.
 */
public final class Negation {

    /** What the app says when it heard a refusal: a short line, no question. */
    public static final String LINE = "تمام، مش هعمله.";

    /** The words that say no. */
    static final String[] NO = {"مش", "بلاش", "لأ", "لا", "لاء"};

    /** Words that can stand between him and the negation: «أنا مش عايز…». */
    static final String[] BEFORE = {"انا", "أنا", "هو", "هي", "احنا", "إحنا", "انت", "أنت"};

    /**
     * Words that turn «مش» into a statement about how things are rather than a refusal: «مش لاقي واتساب» is not «don't
     * open WhatsApp», it is «I could not find it».
     */
    static final String[] STATE = {"لاقي", "لاقيه", "عارف", "فاهم", "شايف", "متاكد", "متأكد", "موجود", "موجوده",
        "شغال", "مسجل", "فاكر", "ناسي", "قادر", "مقتنع", "مرتاح", "زعلان", "مبسوط"};

    private Negation() { }

    /**
     * Whether the sentence refuses an order: a negation in front, and no word about a state behind it.
     *
     * <p>The first three words decide, and the order of them is the rule: a verb first means the order came before the
     * negation and the negation is about something else («افتح واتساب مش التلجرام» opens WhatsApp); a negation first
     * refuses; and a word in front that is neither - «كويس مش عايز أفتح الواتس» - is skipped, so the refusal behind it
     * is still heard.
     */
    public static boolean refuses(String said) {
        if (said == null) return false;
        String[] w = (" " + NameSlot.norm(Normalize.of(said)) + " ").trim().split("\\s+");
        for (int i = 0; i < w.length && i < 3; i++) {
            if (isNo(w[i])) {
                // a negation with nothing behind it is him closing a subject, not refusing an order
                if (i + 1 >= w.length) return false;
                return !isState(w[i + 1]);
            }
            // the same refusal said fused into the verb: «ماتفتحش الواتس»، «متكلمش محمود»، «ماتعملهاش»
            if (fusedNo(w[i])) return !isStateStem(w[i]);
            if (isVerb(w[i])) return false;
        }
        return false;
    }

    /** The order verbs the app already reads, so a verb first can settle that the order came first. */
    static boolean isVerb(String w) {
        String[][] t = LeadVerb.TABLE;
        for (int i = 0; i < t.length; i++) if (Cover.norm(t[i][0]).equals(w)) return true;
        return false;
    }

    /** A verb with the negation built into it: «ما» or «مت» in front and «ش» at the end, «ماتفتحش». */
    static boolean fusedNo(String w) {
        if (w == null || w.length() < 4) return false;
        if (!w.endsWith("ش") && !w.endsWith("هاش")) return false;
        if (!(w.startsWith("ما") || w.startsWith("مت") || w.startsWith("مش"))) return false;
        // «أنا لسه مابعتش الرسالة» is him saying what he has not done yet, not telling the app not to send it: a «ما»
        // with a past-tense stem (it ends in «ت») is a statement about the past, and the suite's talk set caught it
        if (w.startsWith("ما")) {
            String stem = w.substring(2);
            int sh = stem.lastIndexOf('ش');
            if (sh > 0 && stem.charAt(sh - 1) == 'ت') return false;
        }
        return true;
    }

    /** «مالقيتش واتساب» is him saying he could not find it, not telling the app not to open it. */
    static boolean isStateStem(String w) {
        String[] stems = {"لقيت", "لقي", "عرفت", "عرف", "فهمت", "فهم", "شفت", "شوف", "تاكدت", "تأكدت", "قدرت"};
        for (int i = 0; i < stems.length; i++) if (w.contains(stems[i])) return true;
        return false;
    }

    static boolean isNo(String w) {
        for (int i = 0; i < NO.length; i++) if (NO[i].equals(w)) return true;
        return false;
    }

    static boolean isBefore(String w) {
        for (int i = 0; i < BEFORE.length; i++) if (BEFORE[i].equals(w)) return true;
        return false;
    }

    static boolean isState(String w) {
        for (int i = 0; i < STATE.length; i++) if (STATE[i].equals(w)) return true;
        return false;
    }

    /** The fillers the app already takes off the front: «كويس مش عايز» refuses like «مش عايز». */
    static boolean isFiller(String w) {
        String[] f = Lead.FILLERS;
        for (int i = 0; i < f.length; i++) if (Cover.norm(f[i]).equals(w)) return true;
        return false;
    }
}
