package ai.ingobia.voice;

/**
 * «ناديني كذا»: the name he calls the app, said out loud instead of typed into a settings screen.
 *
 * <p>main, 26 December: «اسم الصحوة بصوته: أول مرة يقول «ناديني كذا» ويتحفظ على الجهاز زي اسم القرابة». The screen in
 * «إعدادات الكلام والذكاء» already writes the same store ({@link AiSettings#setName}), so the voice and the screen
 * cannot disagree about his name - and the app's own name stays a way in forever, so a rename can never lock him out.
 *
 * <p>Pure: the shapes he can say, the name taken out of them, and the one sentence said back are a rule, and a rule
 * belongs in a test rather than in a phone.
 */
public final class WakeRename {

    /** How he asks for it. The name is whatever follows, and nothing else in the sentence is a name. */
    static final String[] ASKS = {"ناديني", "نادوني", "ناديني انا", "اسمك", "خلي اسمك", "خلى اسمك", "غير اسمك",
            "غيّر اسمك", "عايز اسميك", "سميك", "سميني"};

    /** A name is short: two words at most, and a sentence is not a name. */
    static final int MAX_WORDS = 2;
    static final int MAX_CHARS = 20;

    private WakeRename() { }

    /** The name he asked for, or "" when this is not a rename. */
    public static String parse(String said) {
        String t = flat(said);
        if (t.length() == 0) return "";
        String[] w = t.split(" ");
        for (int i = 0; i < ASKS.length; i++) {
            String ask = flat(ASKS[i]);
            String[] a = ask.split(" ");
            if (w.length <= a.length) continue;
            boolean fits = true;
            for (int k = 0; k < a.length; k++) if (!w[k].equals(a[k])) { fits = false; break; }
            if (!fits) continue;
            StringBuilder b = new StringBuilder();
            for (int k = a.length; k < w.length && k - a.length < MAX_WORDS; k++) {
                if (b.length() > 0) b.append(' ');
                b.append(w[k]);
            }
            // «غير اسمك لـسامي»: the «لـ» belongs to the asking, not to the name
            String raw = b.toString().trim();
            if (raw.startsWith("لـ")) raw = raw.substring(2).trim();
            else if (raw.startsWith("ل ")) raw = raw.substring(2).trim();
            else if (raw.startsWith("ل") && raw.length() > 3) raw = raw.substring(1).trim();
            String name = AiSettingsPlan.cleanName(raw);
            if (name.length() == 0 || name.length() > MAX_CHARS) return "";
            // a name is a word: two letters is a preposition, a command word is an order, and a job word is not his
            String single = name.split(" ")[0];
            if (single.length() < 3) return "";
            if (CommandWords.is(name) || RoleWords.role(name) != RoleWords.NONE) return "";
            return name;
        }
        return "";
    }

    /** What he hears when it landed: the name said back once, so he knows what the app will answer to. */
    public static String said(String name) {
        String n = name == null ? "" : name.trim();
        if (n.length() == 0) return "";
        return "من هنا ورايح ناديني " + n;
    }

    /** What he hears when it did not land: it does not pretend it saved. */
    public static String failed() {
        return "مش قادر أحفظ الاسم ده — قولي اسم تاني، أو اكتبه من «إعدادات الكلام والذكاء»";
    }

    private static String flat(String s) {
        String t = s == null ? "" : NameSlot.norm(Normalize.of(s)).trim();
        while (t.indexOf("  ") >= 0) t = t.replace("  ", " ");
        return t;
    }
}
