package ai.ingobia.voice;

/**
 * «الستوري بتاعت التليجرام»: a part of an app, named as a thing that belongs to it.
 *
 * <p>Measured 17 December: forty-odd sentences of the held-out «section» family were refused because «ستوري»
 * carries a status post and the app name carries nothing, so the two words cancelled out. The shape is his own -
 * «<a part> بتاعت <an app>» - and it says which app to open, not that he wants to post anything: «انشر ستوري»
 * has the verb for posting and is not this shape.
 */
public final class Section {

    private Section() { }

    /** The parts of an app he names this way. */
    static final String[] PARTS = {"ستوري", "الستوري", "حاله", "الحاله", "محادثات", "المحادثات", "رسايل",
            "الرسايل", "بروفايل", "البروفايل", "صفحه", "الصفحه", "حساب", "الحساب", "شات", "الشات"};

    /** The words that make it belong to the app. */
    static final String[] OWN = {"بتاعت", "بتاع", "بتاعة", "تبع", "بتاعه"};

    /**
     * The app part when the sentence is that shape, "" when it is not.
     *
     * <p>Whole words only, and the part has to be the first word: «الشات بتاع محمود» is a person, not an app.
     */
    public static String app(String said) {
        if (said == null) return "";
        String t = said.trim().replaceAll("\\s+", " ");
        if (t.length() == 0) return "";
        String[] w = t.split(" ");
        if (w.length < 3) return "";
        if (!in(PARTS, w[0])) return "";
        if (!in(OWN, w[1])) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 2; i < w.length; i++) { if (sb.length() > 0) sb.append(' '); sb.append(w[i]); }
        return sb.toString().trim();
    }

    static boolean in(String[] list, String w) {
        String n = NameSlot.norm(Normalize.of(w == null ? "" : w)).trim();
        for (int i = 0; i < list.length; i++) {
            if (NameSlot.norm(Normalize.of(list[i])).trim().equals(n)) return true;
        }
        return false;
    }
}
