package ai.ingobia.voice;

/**
 * Where the local intent model sits: after CommandParser, never before it. The parser is exact and keeps
 * its authority; the model is only asked when the parser says it does not understand. What it returns is an
 * ordinary Command, so it goes through the same confirmation gate, the same contact resolution and the same
 * executor as anything else. It can propose an intent; it cannot authorise an action.
 */
public final class IntentRoute {

    private IntentRoute() { }

    /** The command the model's intent implies for this sentence, or null when it implies nothing safe. */
    /** The words that are the verb itself: a target made of one of these is the model talking to itself. */
    static final String[] VERB_WORDS = {"ابعت", "ابعث", "اتصل", "كلم", "رن", "قول", "افتح", "شغل", "دور",
            "انشر", "ارسل", "ابعتلى", "كلمنى", "اتصل ب"};

    /** A pronoun is not a person: «كلمها» has nobody in it the app can look up. */
    static final String[] PRONOUNS = {"ها", "ه", "هم", "هما", "ك", "كي", "ني", "نا", "له", "لها", "لهم", "لى"};

    /** The words that only point at a person: «اتصل على» names nobody, and «على» is not the person. */
    static final String[] PREPOSITIONS = {"على", "علي", "الى", "ب", "مع", "من", "في", "عن", "ل", "عشان"};

    /** True when the sentence stops on a preposition: what is left is the verb and nothing to act on. */
    static boolean endsOnPreposition(String said) {
        String s = NameSlot.norm(Normalize.of(said == null ? "" : said)).trim();
        for (int i = 0; i < PREPOSITIONS.length; i++) {
            String p = NameSlot.norm(Normalize.of(PREPOSITIONS[i])).trim();
            if (p.length() == 0) continue;
            if (s.equals(p) || s.endsWith(" " + p)) return true;
        }
        return false;
    }

    /**
     * A call or a message needs a person, not the verb he said. Without this, «ابعت» alone becomes a
     * message to a contact called «ابعت» - the model being confident about its own grammar.
     */
    static boolean usableTarget(Command c) {
        if (c == null || c.target == null) return false;
        String t = NameSlot.norm(Normalize.of(c.target)).trim();
        if (t.length() < 2) return false;
        // «كلم حد» names nobody: a placeholder is not a person to look up (see Vague)
        if (Vague.word(t)) return false;
        // the sentence itself came back as the target: «بعت رسالة» is not a message to a contact called
        // «بعت رسالة». A target that starts with the verb he said is the model repeating his sentence.
        String first = t.split("\\s+")[0];
        // the pronoun he stuck to the verb is not part of a name: «ابعتله» and «كلمه» name nobody, and looking
        // up a contact called «ابعتله» is how the app ends up saying it cannot find him
        String bare = first;
        String[] tail = {"لها", "لهم", "له", "ها", "هم", "ه", "ني", "نا", "لى", "لي"};
        for (int i = 0; i < tail.length; i++) {
            if (bare.endsWith(tail[i]) && bare.length() > tail[i].length() + 2) {
                bare = bare.substring(0, bare.length() - tail[i].length());
                break;
            }
        }
        for (int i = 0; i < VERB_WORDS.length; i++) {
            String v = NameSlot.norm(Normalize.of(VERB_WORDS[i]));
            if (first.equals(v) || bare.equals(v)) return false;
        }
        for (int i = 0; i < VERB_WORDS.length; i++) {
            if (t.equals(NameSlot.norm(Normalize.of(VERB_WORDS[i])))) return false;
        }
        for (int i = 0; i < PRONOUNS.length; i++) {
            if (t.equals(NameSlot.norm(Normalize.of(PRONOUNS[i])))) return false;
        }
        // the whole sentence is not a person: «ابعت لمحمود ستوري» came back with the sentence itself as the
        // contact name, so the app went looking for a contact called that (row 16)
        // a part name in the target means the target is the sentence, not a person: «ابعت لمحمود ستوري» came back
        // with the whole sentence as the contact name (row 16). «قولها اني جاي» has no part in it and is untouched.
        String[] tw = t.split("\\s+");
        for (int i = 0; i < tw.length; i++) {
            if (CommandParser.isPartName(tw[i])) return false;
        }
        return true;
    }

    public static Command from(String intent, String said) {
        if (intent == null || said == null) return null;
        Command c = new Command();
        c.raw = said;
        if ("TORCH".equals(intent)) {
            String cap = Utilities.capability(said);
            if (cap.length() == 0) return null;
            c.type = Command.OPEN_APP;
            c.target = cap;             // a capability, handled by Utilities at execution time
            return c;
        }
        if ("OPEN".equals(intent)) {
            String cap = Utilities.capability(said);
            if (cap.length() > 0) { c.type = Command.OPEN_APP; c.target = cap; return c; }
            // «افتح برنامج» names no program: the question is the answer, not opening an app called «برنامج»
            if (Vague.of(said)) return null;
            c.type = Command.OPEN_APP;
            c.target = said.trim();
            return c;
        }
        if ("STATUS".equals(intent)) { c.type = Command.WA_STATUS; c.text = said.trim(); return c; }
        // the resolver wants the name, not the whole sentence: the parser already knows how to pull it out
        if ("CALL".equals(intent)) {
            if (endsOnPreposition(said)) return null;
            c.type = Command.CALL; c.target = name(said); return usableTarget(c) ? c : null;
        }
        if ("SEND".equals(intent)) {
            if (endsOnPreposition(said)) return null;
            c.type = Command.WA_MESSAGE; c.target = name(said); c.text = ""; return usableTarget(c) ? c : null;
        }
        if ("SEARCH".equals(intent)) {
            // «ابحث عن» and «دور على حاجة» have nothing to look for yet
            if (endsOnPreposition(said) || Vague.of(said)) return null;
            c.type = Command.SEARCH_IN; c.target = said.trim(); c.text = ""; return c;
        }
        // CALC, ALARM, TIMER, REMIND, NOTE and CALENDAR are answered by Assist, not by a Command type.
        return null;
    }

    /** The name inside the sentence: what the parser extracts when it can, else the cleaned sentence. */
    static String name(String said) {
        try {
            Command parsed = CommandParser.parse(said);
            if ((parsed.type == Command.CALL || parsed.type == Command.WA_MESSAGE
                    || parsed.type == Command.DIAL) && parsed.target != null && parsed.target.trim().length() > 0) {
                return parsed.target.trim();
            }
        } catch (Throwable ignored) { }
        return NameSlot.clean(said);
    }

    /** The model's own name for a command that just worked, so learning speaks one language. */
    public static String intentFor(Command c) {
        if (c == null) return "";
        switch (c.type) {
            case Command.CALL:
            case Command.DIAL: return "CALL";
            case Command.OPEN_APP: return "OPEN";
            case Command.WA_STATUS: return "STATUS";
            case Command.WA_MESSAGE: return "SEND";
            case Command.SEARCH_IN: return "SEARCH";
            default: return "";
        }
    }

    /** True when the model's intent is one this route can turn into a command today. */
    public static boolean routable(String intent) {
        return from(intent, "اتصل على محمود") != null;
    }
}
