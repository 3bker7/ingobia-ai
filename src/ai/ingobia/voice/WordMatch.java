package ai.ingobia.voice;

/**
 * Whether two pieces of text contain the same word.
 *
 * <p>Three defects in one day were the same mistake: a substring used where a word was meant. «حساب» against an
 * English id, `ok` inside `Facebook`, and «كام» inside «تكامل» - each one made the app do something strange for a
 * reason he could not see. A substring answers "is this fragment anywhere in that text"; the questions the app asks
 * are "is this word here", and those are different questions.
 *
 * <p>What this is for: a page's text, a sentence he said, a stored value. What it is not for: a URL, a file
 * extension, a package name, a view id - there a fragment is genuinely meant, and those places keep `contains`
 * with a line saying why.
 */
public final class WordMatch {

    private WordMatch() { }

    /** Whether {@code word} appears in {@code text} as a word, with a shared Arabic root counting as the word. */
    public static boolean has(String text, String word) {
        if (text == null || word == null) return false;
        String w = clean(word);
        if (w.length() == 0) return false;
        String[] parts = clean(text).split(" ");
        // a phrase is found when every one of its words is: «الملف الشخصي» is two words, not one long one
        String[] want = w.split(" ");
        if (want.length > 1) {
            for (int i = 0; i < want.length; i++) if (!one(parts, want[i])) return false;
            return true;
        }
        return one(parts, w);
    }

    static boolean one(String[] parts, String w) {
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].equals(w)) return true;
            String a = Links.stem(w);
            if (a.length() >= 3 && a.equals(Links.stem(parts[i]))) return true;
        }
        return false;
    }

    /** Whether {@code text} is that word and nothing else. */
    public static boolean is(String text, String word) {
        if (text == null || word == null) return false;
        return clean(text).equals(clean(word));
    }

    static String clean(String s) {
        if (s == null) return "";
        // an id or a label often joins its words with an underscore or a dash: delete_account is two words
        String t = s.replace('_', ' ').replace('-', ' ').replace('/', ' ').replace('.', ' ');
        return NameSlot.norm(Normalize.of(t)).toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
