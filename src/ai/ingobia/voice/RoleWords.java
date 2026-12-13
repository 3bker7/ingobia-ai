package ai.ingobia.voice;

/**
 * The words that name a job rather than an app: «المتصفح», «الملفات».
 *
 * A table cannot answer these. Plenty of phones have neither Chrome nor the Google file manager, and a row that
 * names one of them turns «افتح المتصفح» into "not installed" on a phone that has a browser. So these words are
 * resolved by asking the phone which app handles that job, and the table is only a fallback.
 */
public final class RoleWords {

    public static final int NONE = 0, BROWSER = 1, FILES = 2;

    private static final String[] BROWSER_WORDS = {
            "متصفح", "المتصفح", "براوزر", "براوز", "انترنت", "الانترنت", "نت", "ويب", "browser", "web"
    };
    private static final String[] FILES_WORDS = {
            "ملفات", "الملفات", "ملفاتي", "مدير الملفات", "مدير ملفات", "الملفات بتاعتي", "files", "file manager"
    };

    private RoleWords() { }

    /** Which job this word names, or NONE when it names an app. */
    public static int role(String said) {
        String s = ArabicText.normText(said == null ? "" : said).toLowerCase(java.util.Locale.US).trim();
        if (s.length() == 0) return NONE;
        for (String w : BROWSER_WORDS) if (matches(s, w)) return BROWSER;
        for (String w : FILES_WORDS) if (matches(s, w)) return FILES;
        return NONE;
    }

    /** The whole phrase, or the phrase with one leading «افتح»/«open» taken off: «افتح المتصفح» is the browser. */
    private static boolean matches(String s, String w) {
        if (s.equals(w)) return true;
        String[] lead = {"افتح ", "افتحلي ", "شغل ", "open ", "ال"};
        for (String l : lead) {
            if (s.equals(l + w)) return true;
            if (s.startsWith(l) && s.substring(l.length()).equals(w)) return true;
        }
        return s.endsWith(" " + w) && s.split(" ").length <= 3;
    }
}
