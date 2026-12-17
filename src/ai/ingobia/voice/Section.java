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
            "الرسايل", "بروفايل", "البروفايل", "صفحه", "الصفحه", "حساب", "الحساب", "شات", "الشات",
            "جروبات", "الجروبات", "جروب", "الجروب", "قنوات", "القنوات"};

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
        if (w.length < 3) return appIn(said);
        if (!in(PARTS, w[0])) return appIn(said);
        if (!in(OWN, w[1])) return appIn(said);
        StringBuilder sb = new StringBuilder();
        for (int i = 2; i < w.length; i++) { if (sb.length() > 0) sb.append(' '); sb.append(w[i]); }
        return sb.toString().trim();
    }

    /**
     * The same thing said with «في» instead of «بتاعت»: «خش على البروفايل في الاكس». Measured 17 December: the
     * whole «خش على البروفايل في <app>» shape (29 held-out rows) was refused. The part still has to be one of the
     * known parts and the words in front of it have to be the verb for going there, so «انشر ستوري في الانستجرام»
     * stays a story to post and not an app to open.
     */
    static final String[] GO = {"خش", "على", "افتح", "ادخل", "روح", "دخل", "خدني", "وديني"};

    static String appIn(String said) {
        if (said == null) return "";
        String t = said.trim().replaceAll("\\s+", " ");
        if (t.length() == 0) return "";
        String[] w = t.split(" ");
        for (int i = 0; i + 2 < w.length; i++) {
            if (!in(PARTS, w[i])) continue;
            if (!in(new String[]{"في", "فى"}, w[i + 1])) continue;
            boolean lead = true;
            for (int j = 0; j < i; j++) if (!in(GO, w[j])) lead = false;
            if (!lead) continue;
            StringBuilder sb = new StringBuilder();
            for (int j = i + 2; j < w.length; j++) { if (sb.length() > 0) sb.append(' '); sb.append(w[j]); }
            String app = sb.toString().trim();
            if (app.length() > 0) return app;
        }
        return "";
    }

    static boolean in(String[] list, String w) {
        String n = NameSlot.norm(Normalize.of(w == null ? "" : w)).trim();
        for (int i = 0; i < list.length; i++) {
            if (NameSlot.norm(Normalize.of(list[i])).trim().equals(n)) return true;
        }
        return false;
    }
}
