package ai.ingobia.voice;

/**
 * A request asked as a wish: «أنا عايز تصحيني بكرة», «محتاج تفكرني», «ممكن تبعت», «تقدر ترن على».
 *
 * <p>Measured on the second held-out set, 15 December: 80 of the 95 clean sentences the app asked about were
 * this shape, and the reason is the verb inside it. He says the verb in the present tense after «عايز» or
 * «محتاج» («تصحيني», «تفكرني», «تبعت»), and the app was taught the imperative («صحيني», «فكرني», «ابعت»).
 * The wish is not part of the request, so the frame comes off and the verb goes back to the form the app
 * knows. Nothing else about the sentence changes.
 *
 * <p>A word only loses its «ت» when what is left is a verb the app already knows, so «عايز تليفون جديد» stays
 * a sentence about a phone and does not become «ليفون».
 */
public final class Wish {

    /** The words he puts in front of a request when he is asking rather than ordering. */
    static final String[] FRAME = {"أنا", "انا", "احنا", "إحنا", "عايز", "عاوز", "عايزة", "محتاج", "محتاجة",
            "ممكن", "ينفع", "تقدر", "تقدري", "تقدرين",
            // what he opens a request with when he is being soft: «خلاص حط موعد»، «معلش حط منبه»
            "خلاص", "معلش", "بس", "كمان", "طيب"};

    /**
     * What he adds after the request and before he stops: «بعد يومين عشان مش هعرف أفتكر», «لو ينفع», «من فضلك».
     * The request is what comes before it, and reading the whole sentence is why the app asked for a time he had
     * already given (the 590, 15 December: the alarm, calendar and search rows were asked like that).
     */
    static final String[] TAIL = {"عشان", "علشان", "مش هعرف", "لو ينفع", "لو سمحت", "من فضلك", "بعد اذنك",
        "بعد إذنك"};

    /** The verbs the app already answers to, in the form it knows them. */
    static final String[] VERBS = {"شغل", "افتح", "اقفل", "قفل", "فكرني", "نبهني", "صحيني", "ذكرني", "سجل",
            "اكتب", "ابعت", "ابعث", "رن", "كلم", "اتصل", "احسب", "ابحث", "دور", "روح", "قول", "وريني",
            "حط", "ظبط", "اطفي", "ولع", "افتحلي", "سجللي", "قوللي", "شوف", "بص", "بعت"};

    private Wish() { }

    /** The request inside a wish, or "" when the sentence is not one. */
    public static String request(String said) {
        if (said == null) return "";
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return "";
        String[] t = n.split("\\s+");
        int i = 0;
        while (i < t.length && isFrame(t[i])) i++;
        if (i == 0 || i >= t.length) return "";
        // «تصحيني» is «صحيني» with the present-tense «ت» in front: the frame is what put it there
        String first = t[i];
        // «تصحيني» is «صحيني» and «أشوف» is «شوف»: the frame puts the verb in the present tense, and the
        // app was taught the imperative. Only a known verb loses its letter, so «عايز أشترى» is not «شترى».
        if (first.length() >= 3 && (first.charAt(0) == 'ت' || first.charAt(0) == 'أ' || first.charAt(0) == 'ا')) {
            String bare = first.substring(1);
            // «تبحث» is «ابحث» and «تشغل» is «شغل»: the imperative takes its hamza back when the stem needs it
            if (known(bare)) t[i] = bare;
            else if (known("ا" + bare)) t[i] = "ا" + bare;
        }
        StringBuilder b = new StringBuilder();
        for (int j = i; j < t.length; j++) { if (b.length() > 0) b.append(' '); b.append(t[j]); }
        return b.toString().trim();
    }

    /** The request without the soft ending he adds after it. */
    static String cut(String said) {
        String n = said;
        for (int i = 0; i < TAIL.length; i++) {
            String w = NameSlot.norm(Normalize.of(TAIL[i]));
            int at = (" " + n + " ").indexOf(" " + w + " ");
            if (at > 1) n = (" " + n + " ").substring(0, at).trim();
        }
        return n.trim();
    }

    static boolean known(String w) {
        // both sides go through the same normaliser: «فكرني» and «فكر» are the same verb to it, and comparing a
        // raw word with a normalised one said no to every verb that carries a pronoun
        String n = NameSlot.norm(Normalize.of(w));
        for (int i = 0; i < VERBS.length; i++) if (n.equals(NameSlot.norm(Normalize.of(VERBS[i])))) return true;
        return false;
    }

    static boolean isFrame(String w) {
        for (int i = 0; i < FRAME.length; i++) if (w.equals(NameSlot.norm(Normalize.of(FRAME[i])))) return true;
        return false;
    }
}
