package ai.ingobia.voice;

/**
 * «ابعتله»، «قولها»، «كلمهم»: who the pronoun points at, and what the app says before it sends.
 *
 * <p>Owner's correction, 17 December: it is <b>not</b> the last person in the call log - that is a weak guess, and it
 * would open the whole log as a permission for a row like this. The person is a name said out loud earlier in the
 * same conversation, on the same channel, inside a short window, and the state that carries it is cleared when he
 * cancels or starts something new. «هم» is never one person: a plural asks. And nothing is sent until the name and
 * the words have been said back to him: «هبعت لسارة: جاي بكرة، تمام؟».
 *
 * <p>This class is the rule only; the state it reads is {@link TaskState}, and the saying is the app's.
 */
public final class PronounTarget {

    private PronounTarget() { }

    public static final String NONE = "";
    public static final String ME = "ME";
    public static final String HIM = "HIM";
    public static final String HER = "HER";
    public static final String THEM = "THEM";

    /** How long a name said earlier still counts. Short on purpose: a stale name is a guess. */
    public static final long WINDOW_MS = TaskState.RECIPIENT_TTL_MS;

    // whole words only: the normaliser splits the «ل» off a name («لمحمود» -> «ل محمود»), and matching inside the
    // words turned «ابعت لمحمود» into a pronoun pointing at him (17 December)
    public static final String[] ME_WORDS = {"ابعتلي", "ابعت لي", "كلمني", "كلمنى", "قوليلي", "قولي"};
    public static final String[] HIM_WORDS = {"قوله", "كلمه", "ابعتله", "رن عليه", "اتصل بيه"};
    public static final String[] HER_WORDS = {"قولها", "كلمها", "ابعتلها", "رن عليها", "اتصل بيها", "قوليلها"};
    public static final String[] THEM_WORDS = {"قولهم", "كلمهم", "ابعتلهم", "رن عليهم", "اتصل بيهم", "قوللهم"};

    /**
     * Whether the whole phrase is one of the pronouns: «اكلمه»، «اقولهم»، «تكلمها».
     *
     * <p>Main, 26 December: the app question is for a command with an app, and a pronoun is not a program. The
     * phrase was reaching «تقصد برنامج اسمه «اكلمه»؟» because the four tables above are read only when there is a
     * sentence around the word. Read here, by the same tables, so a pronoun added later is covered.
     */
    public static boolean isPronounWord(String said) {
        String s = light(said == null ? "" : said).trim().replaceAll("\\s+", " ");
        if (s.length() == 0) return false;
        String[][] all = {ME_WORDS, HIM_WORDS, HER_WORDS, THEM_WORDS};
        for (int i = 0; i < all.length; i++) {
            for (int k = 0; k < all[i].length; k++) {
                if (s.equals(light(all[i][k]).trim().replaceAll("\\s+", " "))) return true;
            }
        }
        // THE VERB CARRIES ITS OWN PRONOUN: «اكلمه» is «كلمه» with the alef he starts a verb with, and «تكلميني» is
        // «كلمني» with a ت in front and a ي on the end. Stripping the opening letter and the ending one is the shape
        // of the language, not a list: the tables above stay the only place a pronoun is named (26 December).
        String[] open = {"ا", "أ", "ت", "ي", "ن"};
        String[] tail = {"ي", "ك"};
        for (int i = 0; i < open.length; i++) {
            if (!s.startsWith(open[i])) continue;
            String stem = s.substring(open[i].length());
            // «تكلميني» is «كلمني» with a ت in front and a doubled ي: the forms the verb takes are a small, closed
            // set - the letter he starts with, and a ي or ك on the end - so the candidates are built, not listed.
            String[] forms = {stem, stem.replace("يني", "ني"), stem.replace("يني", "ني") + "ي",
                    stem.length() > 1 ? stem.substring(0, stem.length() - 1) : stem};
            for (int k = 0; k < all.length; k++) {
                for (int q = 0; q < all[k].length; q++) {
                    String word = light(all[k][q]).trim().replaceAll("\\s+", " ");
                    for (int f = 0; f < forms.length; f++) {
                        if (forms[f].equals(word)) return true;
                        for (int t = 0; t < tail.length; t++) {
                            if (forms[f].equals(word + tail[t]) || (forms[f] + tail[t]).equals(word)) return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** The sentence as this class reads it, for the test that has to see why a name looked like a pronoun. */
    public static String debugTokens(String said) {
        return light(said);
    }

    /**
     * Letters only: the light reading. {@link Normalize} also strips the pronoun ending, so «ابعتلي» came back as
     * «ابعت» and every «ابعت <اسم>» matched it (17 December).
     */
    static String light(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u064B' || c == '\u064C' || c == '\u064D' || c == '\u064E' || c == '\u064F'
                    || c == '\u0650' || c == '\u0651' || c == '\u0652' || c == '\u0640') continue;
            if (c == '\u0623' || c == '\u0625' || c == '\u0622') c = '\u0627';
            else if (c == '\u0649') c = '\u064A';
            else if (c == '\u0629') c = '\u0647';
            b.append(c);
        }
        return b.toString().trim().replaceAll("\\s+", " ");
    }

    /**
     * Whether the name handed back is the pronoun itself, not a person.
     *
     * <p>main, 25 December, found by measuring the call path: «اتصل بيه» was read as a call to a person called «بيه» -
     * the pronoun went into the name and the app never asked who. A pronoun points at a person; it does not name one,
     * and when no name was said earlier the answer is the question the app already gives «كلمني»: «أكلم مين؟».
     *
     * <p>The rule is not a new list: it asks whether the target sits inside the pronoun phrase that matched in the
     * sentence, so it holds for every pronoun this class already knows and for any one added later.
     */
    public static boolean isThePronoun(String said, String target) {
        String t = light(target == null ? "" : target);
        if (t.length() == 0) return false;
        String s = light(said == null ? "" : said);
        if (s.length() == 0) return false;
        String[][] groups = {THEM_WORDS, HER_WORDS, HIM_WORDS, ME_WORDS};
        for (int g = 0; g < groups.length; g++) {
            for (int i = 0; i < groups[g].length; i++) {
                String phrase = light(groups[g][i]);
                if (phrase.length() == 0) continue;
                if ((" " + s + " ").indexOf(" " + phrase + " ") < 0) continue;
                if ((" " + phrase + " ").indexOf(" " + t + " ") >= 0) return true;
                // the parser hands the name back without the preposition it glued to it: «اتصل بيها» arrives as «يها»
                // and «رن عليه» as «عليه». A target that is the tail of the matched pronoun phrase, with only a
                // preposition in front of it, is still the pronoun and not a name.
                if (phrase.endsWith(t) && phrase.length() > t.length()) {
                    String head = phrase.substring(0, phrase.length() - t.length());
                    if (head.endsWith("ب") || head.endsWith("ل") || head.endsWith("ف") || head.endsWith("علي")) return true;
                }
            }
        }
        return false;
    }

    /** Which person the sentence points at, or {@link #NONE} when it names its own. */
    public static String of(String said) {
        if (said == null) return NONE;
        String n = light(said);
        if (n.length() == 0) return NONE;
        String[] tok = n.split("\\s+");
        if (has(tok, THEM_WORDS)) return THEM;
        if (has(tok, HER_WORDS)) return HER;
        if (has(tok, HIM_WORDS)) return HIM;
        if (has(tok, ME_WORDS)) return ME;
        return NONE;
    }

    static boolean has(String[] tok, String[] words) {
        for (int i = 0; i < words.length; i++) {
            String w = light(words[i]);
            String[] parts = w.split("\\s+");
            for (int k = 0; k + parts.length <= tok.length; k++) {
                boolean all = true;
                for (int j = 0; j < parts.length; j++) {
                    if (!tok[k + j].equals(parts[j])) { all = false; break; }
                }
                if (all) return true;
            }
        }
        return false;
    }

    /**
     * The name a pronoun stands for, or empty when the app must ask. Empty for a plural, for a name that is older
     * than the window, for a name from another channel, and for no name at all.
     */
    public static String resolve(String said, String name, long saidAt, long now, String saidChannel, String channel) {
        String who = of(said);
        if (NONE.equals(who) || ME.equals(who)) return "";
        if (THEM.equals(who)) return "";
        if (name == null || name.trim().length() == 0) return "";
        if (saidChannel == null || channel == null || !saidChannel.equals(channel)) return "";
        if (saidAt <= 0 || now < saidAt || now - saidAt > WINDOW_MS) return "";
        return name.trim();
    }

    /** What the app says before it sends: the name and the words, as a question. */
    public static String line(String name, String text) {
        if (name == null || name.trim().length() == 0) return "مين اللي أبعتهوله؟ قولي الاسم";
        String t = text == null ? "" : text.trim();
        if (t.length() == 0) return "هبعت لـ" + name.trim() + "، تمام؟";
        return "هبعت لـ" + name.trim() + ": " + t + "، تمام؟";
    }
}
