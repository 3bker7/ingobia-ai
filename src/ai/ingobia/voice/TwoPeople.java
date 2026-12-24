package ai.ingobia.voice;

/**
 * Two people in one call: «كلم ماما ومحمود» (Muse's fifth set, S32, 19 December).
 *
 * <p>The «و» between two names made one long name, and the app dialled a person who does not exist instead of asking
 * which of the two to call first. A call goes to one person; two names in one request is a question, not a dial.
 *
 * <p>Only the call is read this way. A message to two people is a real thing he may mean - a group - and it is not this
 * rule's business.
 */
public final class TwoPeople {

    public static final String ONE_AT_A_TIME = "واحدة واحدة — أكلم مين الأول؟";

    private TwoPeople() { }

    /** True when a call request carries two names joined by «و». */
    /** The closed class that is never a person: the pronouns, and the words that join two clauses. */
    static final String[] NOT_A_NAME = {"انا", "انتي", "انت", "احنا", "هو", "هي", "هم", "هن", "بعدين", "كمان",
        "بعد", "قبل", "بردو", "برضو"};

    static boolean isPronounOrJoiner(String w) {
        for (int i = 0; i < NOT_A_NAME.length; i++) if (NOT_A_NAME[i].equals(w)) return true;
        return false;
    }


    /** Whether a word is a person the phone knows. The contact book decides, not the shape of the word. */
    public interface Book {
        boolean person(String name);
    }

    /**
     * The app's own answer to the question the parser asked without a book: «كلم محمود وقالي» carries one name, and
     * «وقالي» only looked like a second one. With the book in hand, the word after «و» is a second person only when it
     * is somebody in the phone; otherwise the request is the one name it holds (found 24 December).
     *
     * @return the single name to call, or null when the sentence really does hold two people
     */
    public static String singleName(String said, Book book) {
        if (said == null || book == null) return null;
        String[] w = NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", " ").trim().split("\\s+");
        boolean call = false;
        int verbAt = -1;
        for (int i = 0; i < w.length; i++) {
            String t = w[i];
            if (t.equals("كلم") || t.equals("ارن") || t.equals("رن") || t.equals("اتصل") || t.equals("كلمي")) {
                call = true;
                if (verbAt < 0) verbAt = i;
            }
        }
        if (!call || verbAt < 0) return null;
        String name = "";
        for (int i = verbAt + 1; i < w.length; i++) {
            String t = w[i];
            if (t.startsWith("و") && t.length() > 2 && !isPronounOrJoiner(t.substring(1))) {
                if (book.person(t.substring(1))) return null;   // two people: the question stands
                if (name.length() == 0) return null;            // nothing to fall back to
                return name;
            }
            if (name.length() == 0 && book.person(t)) name = t;
        }
        // no second person anywhere: the sentence holds the one name it started with
        return name.length() > 0 ? name : null;
    }

    /** Settles a parsed call with the book: the question is cleared when the sentence holds one person. */
    public static void settle(Command c, Book book) {
        if (c == null || c.type != Command.CALL) return;
        if (c.text == null || !c.text.equals(ONE_AT_A_TIME)) return;
        String one = singleName(c.raw == null ? "" : c.raw, book);
        if (one == null) return;
        c.text = "";
        c.target = one;
    }

    public static boolean asks(String said) {
        if (said == null) return false;
        String[] w = NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", " ").trim().split("\\s+");
        if (w.length < 3) return false;
        boolean call = false;
        for (int i = 0; i < w.length; i++) {
            String t = w[i];
            if (t.equals("كلم") || t.equals("ارن") || t.equals("رن") || t.equals("اتصل") || t.equals("كلمي")) call = true;
        }
        if (!call) return false;
        // a name joined with «و»: a word after the verb that starts with «و» and has a name left inside it
        for (int i = 1; i < w.length; i++) {
            String t = w[i];
            if (t.length() >= 4 && t.startsWith("و")) {
                String rest = t.substring(1);
                // «و» alone as its own word is a separate request, which the splitter already handles
                // A pronoun is not a second person: «كلم محمود وانا في الشغل» asked «أكلم مين؟» with one name in the
                // sentence, because «وانا» was read as another name (found 24 December). This is a closed grammatical
                // class, not a list of exception words: the pronouns and the joiners, nothing else.
                if (rest.length() >= 3 && !isPronounOrJoiner(rest)) return true;
            }
        }
        return false;
    }
}
