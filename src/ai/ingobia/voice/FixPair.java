package ai.ingobia.voice;

/**
 * What he actually got wrong when he says «لأ، قلت كذا»: a program, a person, or the verb itself.
 *
 * <p>main, 27 December: ««لأ، قلت كذا» لازم تشتغل في التلاتة، مش الاسم بس. لو غلط في اسم البرنامج يتعلمه، لو غلط في اسم
 * الشخص يتعلمه، ولو غلط في الفعل نفسه («قفل» بدل «شغل») فده مش حفظ — ده يتسجل كجملة غلط في ملف يتقرا بعدين». A verb is
 * not a name: saving «قفل» as another way of saying «شغل» would teach the app that a wrong sentence is a right one. So
 * the verb case is written down and counted, and the two name cases are the ones that change the app's behaviour.
 *
 * <p>Pure, because the three cases are a rule and the rule has to be held by a test rather than by a phone.
 */
public final class FixPair {

    public static final String APP = "app", PERSON = "person", VERB = "verb";

    private FixPair() { }

    /** The first word that is not the same in the two sentences, or "" when they differ in nothing but spacing. */
    public static String changedWord(String wrong, String right) {
        String[] a = words(wrong), b = words(right);
        int n = Math.min(a.length, b.length);
        for (int i = 0; i < n; i++) {
            if (!a[i].equals(b[i])) return a[i] + "\t" + b[i];
        }
        if (a.length != b.length) return (a.length > n ? a[n] : "") + "\t" + (b.length > n ? b[n] : "");
        return "";
    }

    /**
     * Which of the three this correction is: a program name (one side opens something), a person (the caller knows the
     * name is one of his contacts), or the verb itself.
     */
    public static String kind(String wrongWord, String rightWord, boolean personKnown) {
        if (rightWord != null && rightWord.trim().length() > 0 && AppPkg.of(rightWord).length() > 0) return APP;
        if (wrongWord != null && wrongWord.trim().length() > 0 && AppPkg.of(wrongWord).length() > 0) return APP;
        if (personKnown) return PERSON;
        return VERB;
    }

    /** The line the file carries: the kind, what was heard, what he meant. */
    public static String line(String kind, String wrong, String right) {
        return one(kind) + "\t" + one(wrong) + "\t" + one(right);
    }

    private static String one(String s) {
        String t = s == null ? "" : s.trim().replace('\n', ' ').replace('\t', ' ').replace('\r', ' ');
        while (t.indexOf("  ") >= 0) t = t.replace("  ", " ");
        return t;
    }

    static String[] words(String s) {
        String t = one(s);
        return t.length() == 0 ? new String[0] : t.split(" ");
    }
}
