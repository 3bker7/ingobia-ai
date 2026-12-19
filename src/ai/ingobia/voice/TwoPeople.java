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
                if (rest.length() >= 3) return true;
            }
        }
        return false;
    }
}
