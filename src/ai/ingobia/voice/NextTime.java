package ai.ingobia.voice;

/**
 * A request with a time to come in it: «شغل الواتساب بكرة الصبح», «ارن على طارق بعد ما أرجع».
 *
 * <p>Owner decision, 17 December: the app does not do these now. Doing them now is not a late answer, it is a
 * different action from the one he asked for - a call placed at the wrong time, a message sent at the wrong time -
 * and he would see something happen and believe it was what he asked. So it says it cannot act at a time to come
 * and offers to do it now instead.
 *
 * <p>Word identity, never a substring: «بكرة» is tomorrow, and «بعد ما» is only tomorrow when what follows it is
 * coming back or finishing («بعد ما أرجع»), never when it joins two requests in one breath («بعد ما تفتح
 * الانستجرام دور على فطار»), which is a sequence to run now.
 */
public final class NextTime {

    private NextTime() { }

    /** The words that put the request in the future on their own. */
    static final String[] WORDS = {"بكرة", "بكره", "بعدين", "بعد شويه", "بعد شوية",
            "الاسبوع الجاي", "الأسبوع الجاي", "الشهر الجاي", "السنه الجايه"};

    /** «بعد ما» is a future only when this is what comes after it: coming back or finishing, not a command. */
    static final String[] AFTER = {"ارجع", "أرجع", "ترجع", "ارجعلك", "أرجعلك", "اخلص", "أخلص", "تخلص",
            "انام", "أنام", "يرجع", "ترجعلي"};

    /** The intents that act on the world: opening, calling, sending. A note or a reminder keeps its time. */
    static boolean actsNow(String intent) {
        return "OPEN".equals(intent) || "CALL".equals(intent) || "SEND".equals(intent);
    }

    /** The same question for a command the parser already read: does it act on the world? */
    public static boolean actsNow(Command c) {
        if (c == null) return false;
        return c.type == Command.OPEN_APP || c.type == Command.CALL || c.type == Command.WA_MESSAGE;
    }

    public static final String TORCH_CONDITION = "مش بعرف أستنى الشرط ده. الفلاش زي ما هو. لما يحصل، قوللي تاني.";

    /** A condition on a torch switch is not permission to switch it now. Keep the capability lookup separate. */
    public static boolean torchCondition(String said) {
        String cap = Utilities.capabilityPrefix(said);
        if (!Utilities.TORCH_ON.equals(cap) && !Utilities.TORCH_OFF.equals(cap)) return false;
        String words = NameSlot.norm(Normalize.of(said)).trim().replaceAll("\\s+", " ");
        return words.matches(".+ (لما|لو|اول ما|بعد ما|قبل ما|بمجرد ما) .+");
    }

    /** True when the sentence asks for it at a time to come. */
    public static boolean has(String said) {
        if (said == null) return false;
        String t = Normalize.of(said).trim().replaceAll("\\s+", " ");
        if (t.length() == 0) return false;
        String[] w = t.split(" ");
        for (int i = 0; i < w.length; i++) {
            for (int k = 0; k < WORDS.length; k++) {
                String[] phrase = WORDS[k].split(" ");
                if (startsAt(w, i, phrase)) return true;
            }
        }
        for (int i = 0; i + 1 < w.length; i++) {
            if (!"بعد".equals(w[i]) || !"ما".equals(w[i + 1])) continue;
            if (i + 2 >= w.length) continue;
            String next = w[i + 2];
            for (int k = 0; k < AFTER.length; k++) if (AFTER[k].equals(next)) return true;
        }
        return false;
    }

    private static boolean startsAt(String[] w, int at, String[] phrase) {
        if (at + phrase.length > w.length) return false;
        for (int j = 0; j < phrase.length; j++) if (!phrase[j].equals(w[at + j])) return false;
        return true;
    }
}
