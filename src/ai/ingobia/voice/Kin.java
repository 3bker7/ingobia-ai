package ai.ingobia.voice;

/**
 * «كلم خالتي»: a kinship word is how he names a person, and his contacts are written another way.
 *
 * <p>main, 26 December: his contacts are saved as «خالتي هدى» or «هدى», and he says «كلم خالتي» or «ابعت لعمي».
 * If the app only matches the whole name by its letters, «خالتي» finds nobody and it asks him to say the name the
 * way it is written - which is the app's problem, not his. So the word is folded to the person it names, and a
 * contact that carries the same word is that person.
 *
 * <p>The fold keeps the person, not the letters: «خالي» and «خالتي» are two different people in Egyptian Arabic,
 * so they are two roots, and so are «عمي»/«عمتي» and «جدي»/«ستي». This is a closed class - the words for the
 * people around him - and the fold is written once here rather than as a list of sentences.
 */
public final class Kin {

    private Kin() { }

    /**
     * Each root, then the forms that name that same person. The first word of each line is the root.
     */
    static final String[][] TABLE = {
        {"خال", "خالي", "خالو", "خالى", "خال"},
        {"خالت", "خالتي", "خالة", "خالتى", "خالتو", "خالاتي", "خالتى", "خالته"},
        {"عم", "عمي", "عمو", "عم"},
        {"عمت", "عمتي", "عمة", "عمتو", "عمتى", "عماته"},
        {"ام", "ماما", "مامي", "أمي", "امي", "ام", "أم", "الوالدة", "مامى"},
        {"اب", "بابا", "بابي", "أبويا", "ابويا", "أبوي", "ابوي", "أبي", "ابي", "الوالد", "بابى"},
        {"اخ", "أخويا", "اخويا", "أخي", "اخي", "أخ", "اخ", "أخويا"},
        {"اخت", "أختي", "اختي", "أخت", "اخت", "أختى"},
        {"ابن", "ابني", "ابنى", "ولدي", "ابني", "ابنه"},
        {"ابنت", "بنتي", "بنتى", "ابنتي", "ابنتى", "بنتي"},
        {"جوز", "جوزي", "جوزى", "زوجي", "زوجى"},
        {"مرات", "مراتي", "مراتى", "زوجتي", "زوجتى"},
        {"جد", "جدي", "جدي", "جدو", "جدي"},
        {"جدة", "ستي", "ستى", "جدتي", "جدتى", "جدة", "جده"},
    };

    static String norm(String w) { return NameSlot.norm(Normalize.of(w == null ? "" : w)).trim(); }

    /**
     * The root of a kinship word, or "" when the word is not one.
     *
     * <p>Read by the same normaliser the app reads every name with, so a form written with an alef or a ya the other
     * way still folds.
     */
    public static String root(String word) {
        String w = norm(word);
        if (w.length() == 0) return "";
        for (int i = 0; i < TABLE.length; i++) {
            for (int k = 1; k < TABLE[i].length; k++) {
                if (w.equals(norm(TABLE[i][k]))) return TABLE[i][0];
            }
        }
        return "";
    }

    /**
     * Whether a contact name carries the kinship word he said.
     *
     * <p>Pure on purpose: the matching rule is a rule about names, so it is read here and tested here, and
     * {@link Contacts} only asks it. A contact named «خالتي هدى» carries «خالتي» and is that person; «عم سامي» does
     * not carry «خالتي» and is not.
     */
    public static boolean matches(String contactName, String said) {
        String kin = root(said);
        if (kin.length() == 0 || contactName == null) return false;
        String[] words = ArabicText.normText(contactName).split(" ");
        for (int i = 0; i < words.length; i++) {
            if (kin.equals(root(words[i]))) return true;
        }
        return false;
    }

    /**
     * Whether the sentence opens a person by a kinship word, and which one.
     *
     * <p>The «ل» of «لخالتي» is attached to the word in his sentence and split off by the normaliser as its own
     * word sometimes and kept sometimes, so it is tried both ways: «ابعت لخالة رسالة» is his aunt.
     */
    public static String rootIn(String said) {
        if (said == null) return "";
        String[] w = norm(said).split(" ");
        for (int i = 0; i < w.length; i++) {
            String r = root(w[i]);
            if (r.length() > 0) return r;
            if (w[i].length() > 2 && w[i].charAt(0) == '\u0644') {
                r = root(w[i].substring(1));
                if (r.length() > 0) return r;
            }
        }
        return "";
    }

    /** The most names the question may say before it stops naming them. */
    public static final int SAY = 3;

    /**
     * The question when the word fits more than one of his contacts, or "" when it fits none.
     *
     * <p>main, 26 December: the question names what the app found, so he hears that it understood, and it ends on a
     * question he can answer with one word. Three names at most: «عندك تلاتة باسم خالتي: هدى، منى، سعاد. مين؟» -
     * and with more than three it does not read a list, it says there are more and asks for the name. It never says
     * «خالات» when the names are not all the same relation, so the word he used is the word in the question.
     */
    public static String ask(String said, java.util.List<String> names) {
        if (names == null || names.size() == 0) return "";
        String word = wordIn(said);
        if (word.length() == 0) word = "الاسم";
        StringBuilder b = new StringBuilder();
        if (names.size() > SAY) {
            b.append("عندك أكتر من تلاتة باسم ").append(word).append(" — قولي اسمها");
            return b.toString();
        }
        b.append("عندك ");
        b.append(names.size() == 1 ? "واحد" : names.size() == 2 ? "اتنين" : "تلاتة");
        b.append(" باسم ").append(word).append(": ");
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) b.append("، ");
            b.append(names.get(i));
        }
        b.append(". مين؟");
        return b.toString();
    }

    /** The kinship word he said, as it should be said back to him. */
    static String wordIn(String said) {
        if (said == null) return "";
        String[] w = norm(said).split(" ");
        for (int i = 0; i < w.length; i++) {
            if (root(w[i]).length() > 0) return w[i];
            if (w[i].length() > 2 && w[i].charAt(0) == '\u0644' && root(w[i].substring(1)).length() > 0) {
                return w[i].substring(1);
            }
        }
        return "";
    }
}
