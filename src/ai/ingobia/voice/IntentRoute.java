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
    static final String[] VERB_WORDS = {"ابعت", "ابعث", "اتصل", "كلم", "رن", "ترن", "ترني", "قول", "افتح", "شغل", "دور",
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

    /**
     * The verbs that open a reminder or a note. Mo's cycle 07, 15 December: «فكرني لما أوصل الشغل أكلم المدير» became a
     * call, because «أكلم» alone decided. When one of these opens the sentence, the verb inside is the thing to
     * remember, not an order to carry out now.
     */
    static final String[] FRAME_VERBS = {"فكرني", "فكرنى", "افتكرني", "افتكرنى", "نبهني", "نبهنى", "دون", "دوّن",
            "اكتب عندك", "سجل", "خلي بالك", "ماتنساش", "ما تنساش", "ماتنساني", "ما تنساني", "افتكر"};

    /** Whether the sentence opens with one of those verbs. */
    static boolean framed(String said) {
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return false;
        for (int i = 0; i < FRAME_VERBS.length; i++) {
            String v = NameSlot.norm(Normalize.of(FRAME_VERBS[i]));
            if (v.length() == 0) continue;
            if (n.equals(v) || n.startsWith(v + " ")) return true;
        }
        return false;
    }

    /** The words after «شوف» or «أشوف» when the sentence opens with one, else empty. */
    static String afterView(String said) {
        String n = NameSlot.norm(Normalize.of(said)).trim();
        // «هاتلي أخبار النهاردة» is the same request as «شوف أخبار النهاردة»: he wants to be shown something, and the app
        // list decides whether it is an app or a subject to search (owner's seventh set, U46, 19 December)
        String[] openers = {"شوف", "اشوف", "أشوف", "تشوف", "نشوف", "هاتلي"};
        for (int i = 0; i < openers.length; i++) {
            String v = NameSlot.norm(Normalize.of(openers[i]));
            if (n.equals(v)) return "";
            if (n.startsWith(v + " ")) {
                String rest = said.trim();
                int cut = rest.indexOf(' ');
                return cut > 0 ? rest.substring(cut + 1).trim() : "";
            }
        }
        return "";
    }

    /** «الواتساب ده» is «الواتساب»: a pointing word at the end is not part of the name. */
    static String stripTrailing(String s) {
        String out = s.trim();
        String[] tail = {" ده", " دي", " دول", " بتاع الشغل", " بتاعي", " بتاعتي"};
        for (int i = 0; i < tail.length; i++) {
            if (out.endsWith(tail[i])) { out = out.substring(0, out.length() - tail[i].length()).trim(); break; }
        }
        return out;
    }

    public static Command from(String intent, String said) {
        return from(intent, said, said);
    }

    /**
     * The same route, with the sentence as he actually said it.
     *
     * <p>Ahmed's rule, 15 December: the corrector works on the order, so the intent can be understood, and a search
     * takes the original words. «شوف الطقس بكرة» became «شوف القسم بكره» - that is not a correction, it is sending him
     * looking for a word he never said. A misspelling found as a misspelling is the lesser harm.
     */
    public static Command from(String intent, String said, String asHeard) {
        if (intent == null || said == null) return null;
        // the frame decides: a reminder that mentions calling someone is a reminder, not a call
        if (("CALL".equals(intent) || "SEND".equals(intent)) && framed(said)) return null;
        // a note has nobody's name on it. A write verb with a person and something to say is a message to that
        // person, and writing it down as a note hides a message he meant to send (measured 21 December on 816
        // commands written by someone else: 32 of the 35 wrong rows were this shape, and one more read «صوت» as the
        // volume and changed the phone's sound instead of sending anything). It runs before the intent's own route
        // because the intent itself can be the wrong one: «سجل صوت لبابا على واتساب» came back VOLUME.
        // The body is not sent from here - «اكتب» is not «ابعت», and a message that has left cannot be taken back -
        // so the app asks what to send and the send path runs when he says the words.
        // a voice message he asks to send is not a message to somebody called «فويس»: the app cannot send one and says so
        // (found in the blind slice, 21 December: «ابعت فويس لبابا» asked «أبعت لمين؟»)
        if (Addressed.voiceMessage(said)) {
            Command noVoice = new Command();
            noVoice.raw = said;
            noVoice.type = Command.SAY;
            noVoice.text = Addressed.CANNOT_VOICE;
            return noVoice;
        }
        if (!"CALL".equals(intent) && !"SEND".equals(intent)) {
            String voiceTo = Addressed.voiceTo(said);
            if (voiceTo.length() > 0) {
                Command say = new Command();
                say.raw = said;
                say.type = Command.SAY;
                say.text = Addressed.CANNOT_VOICE;
                return say;
            }
            String to = Addressed.messageTo(said);
            if (to.length() > 0) {
                String body = Addressed.body(said);
                // a recording verb with nothing to say is a voice message, and this app does not send one: it says so
                // out loud instead of opening a chat he did not ask for («سجل لبنتي مريم» opened an empty chat with her
                // - the last two wrong rows on the set written by somebody else, 21 December). «اكتب لـ<شخص>» with
                // nothing to say still opens the chat, because there he will type the words himself.
                if (body.length() == 0 && Addressed.records(said)) {
                    Command noVoice = new Command();
                    noVoice.raw = said;
                    noVoice.type = Command.SAY;
                    noVoice.text = Addressed.CANNOT_VOICE;
                    return noVoice;
                }
                Command msg = new Command();
                msg.raw = said;
                msg.type = Command.WA_MESSAGE;
                msg.target = to;
                // the words travel with the message: the send gate shows them to him before anything leaves the phone
                // («هبعت لسارة: أنا هروح السوق. أبعتها؟» - main's instruction, 21 December), and an empty body opens
                // the chat instead of sending nothing
                msg.text = body;
                return msg;
            }
        }
        Command c = new Command();
        c.raw = said;
        // A RADIO THE PHONE KEEPS BEHIND A SCREEN IS OPENED, NOT PROMISED AND NOT SILENT (main, 31 December): «شغل الواي
        // فاي» and «قفل البلوتوث» came out as a sentence to say with nothing in it, and the app said nothing at all.
        // Android does not let an app flip these, and the phone publishes a panel for them, so the command is the
        // capability and the runner opens the panel and says which one - the same place «شغل الكشاف» already goes.
        String panelId = Utilities.capability(said);
        if (panelId.length() > 0 && Capability.PANEL.equals(Capability.kind(panelId))) {
            c.type = Command.OPEN_APP;
            c.target = panelId;
            return c;
        }
        if ("TORCH".equals(intent)) {
            String cap = Utilities.capability(said);
            if (cap.length() == 0) return null;
            c.type = Command.OPEN_APP;
            c.target = cap;             // a capability, handled by Utilities at execution time
            return c;
        }
        if ("OPEN".equals(intent)) {
            // «شغل المؤقت ساعتين» is a timer to set, not an app called «مؤقت» to open: a length in the sentence is
            // the difference, and the assistant asks when the length is missing (Muse's timer family, 16 December)
            String norm = NameSlot.norm(said);
            if ((norm.indexOf("مؤقت") >= 0 || norm.indexOf("موقت") >= 0) && Clock.duration(said) > 0) return null;
            String cap = Utilities.capability(said);
            if (cap.length() > 0) { c.type = Command.OPEN_APP; c.target = cap; return c; }
            // «افتح برنامج» names no program: the question is the answer, not opening an app called «برنامج»
            if (Vague.of(said)) return null;
            // «هاتلي محمود على التليفون» is a call, not an app: the model said OPEN and there is no app in it
            if (hasVerb(said, CALL_VERBS)) {
                c.type = Command.CALL;
                c.target = afterVerb(said, CALL_VERBS, name(said));
                return usableTarget(c) ? c : null;
            }
            // «شوف» + an app opens it, «شوف» + a subject searches it. Ahmed's correction, 15 December: «شوف
            // الواتساب» means open WhatsApp; he had said the opposite and corrected himself. The app list decides,
            // and before it is loaded nothing here changes, so a missing list cannot turn an app into a search.
            String view = afterView(said);
            if (view.length() > 0 && KnownApps.loaded()) {
                if (KnownApps.names(view)) {
                    c.type = Command.OPEN_APP;
                    c.target = stripTrailing(view);
                    return c;
                }
                c.type = Command.SEARCH_IN;
                // his words, not the corrector's
                String spoken = afterView(asHeard == null || asHeard.trim().length() == 0 ? said : asHeard);
                c.target = spoken.length() > 0 ? spoken : view;
                return c;
            }
            // THE NAME, NOT THE SENTENCE (found 25 December, sweeping the app axis): a verb the parser does not read
            // («تشغل»، «تفتح») left the whole sentence as the program's name, so the app looked for a program called
            // «تشغل تيك توك» and told him it was not on the phone. The phone's own table decides the name, in windows
            // of up to three words after the verb - the same rule Signal and Needs read it with.
            c.type = Command.OPEN_APP;
            String[] words = NameSlot.norm(said).trim().split("\\s+");
            int verbAt = -1;
            for (int i = 0; i < words.length && i < 3; i++) {
                if (Glue.family(words[i]).length() > 0) { verbAt = i; break; }
            }
            String named = verbAt >= 0 ? KnownApps.namedFrom(words, verbAt + 1) : "";
            c.target = named.length() > 0 ? named : said.trim();
            return c;
        }
        if ("STATUS".equals(intent)) { c.type = Command.WA_STATUS; c.text = said.trim(); return c; }
        // the resolver wants the name, not the whole sentence: the parser already knows how to pull it out
        if ("CALL".equals(intent)) {
            if (!hasVerb(said, CALL_VERBS)) return null;   // «وصلت البيت» is not a call
            if (endsOnPreposition(said)) return null;
            c.type = Command.CALL; c.target = afterVerb(said, CALL_VERBS, name(said));
            return usableTarget(c) ? c : null;
        }
        if ("SEND".equals(intent)) {
            if (!hasVerb(said, SEND_VERBS)) return null;   // a statement is not a message
            if (endsOnPreposition(said)) return null;
            c.type = Command.WA_MESSAGE; c.target = name(said); c.text = ""; return usableTarget(c) ? c : null;
        }
        if ("SEARCH".equals(intent)) {
            // «ابحث عن» and «دور على حاجة» have nothing to look for yet
            if (endsOnPreposition(said) || Vague.of(said)) return null;
            c.type = Command.SEARCH_IN; c.target = said.trim(); c.text = ""; return c;
        }
        // a note has nobody's name on it. A write verb with a person and something to say is a message to that
        // person, and writing it down as a note hides a message he meant to send (measured 21 December on 816
        // commands written by someone else: 32 of the 35 wrong rows were this shape). The body is not sent from
        // here - «اكتب» is not «ابعت», and a message that has left cannot be taken back - so the app asks what to
        // send and the send path runs when he says the words. A voice message it cannot send is said out loud.
        // CALC, ALARM, TIMER, REMIND, NOTE and CALENDAR are answered by Assist, not by a Command type.
        return null;
    }

    /** Whether one word is a verb the app answers to, in any of its verb tables. Asked by the repair. */
    static boolean verb(String w) {
        if (w == null || w.length() == 0) return false;
        String n = NameSlot.norm(Normalize.of(w)).trim();
        String[][] all = {CALL_VERBS, SEND_VERBS, Wish.VERBS};
        for (int t = 0; t < all.length; t++) {
            for (int i = 0; i < all[t].length; i++) {
                if (n.equals(NameSlot.norm(Normalize.of(all[t][i])))) return true;
            }
        }
        return false;
    }

    /** The verbs that can carry a message. A sentence with none of them is not a message, whatever the model says. */
    static final String[] SEND_VERBS = {"ابعت", "ابعث", "ارسل", "أرسل", "رسل", "قول", "بلغ", "كلم", "send", "text",
            "tell", "message"};

    /** The verbs that can carry a call. */
    static final String[] CALL_VERBS = {"اتصل", "كلم", "رن", "ترن", "ترني", "هاتلي", "هاتلى", "call", "phone", "ring", "dial"};

    /**
     * Whether the sentence itself has the verb the intent needs.
     *
     * <p>Muse's rule, cycle 03, relayed 15 December: a person-directed intent needs its own verb in the sentence.
     * Without it the model read five plain statements as messages - «إني جاي»، «إني وصلت»، «أنا جاي»، «وصلت البيت»،
     * «جاي في الطريق» - and the app would have started a message to somebody about them.
     *
     * <p>Matched by stem, not by exact word, because he says «أكلم» and «كلم» and «هاتلي» and «هاتلى».
     */
    static boolean hasVerb(String said, String[] verbs) {
        String s = NameSlot.norm(Normalize.of(said == null ? "" : said));
        if (s.length() == 0) return false;
        String[] words = s.split("\\s+");
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            for (int v = 0; v < verbs.length; v++) {
                String verb = NameSlot.norm(Normalize.of(verbs[v]));
                if (verb.length() == 0) continue;
                if (w.equals(verb)) return true;
                // «أكلم» and «كلم» and «هاتلي» and «هاتلى»: the stem is what carries the verb
                String stem = Links.stem(w);
                if (stem.length() >= 3 && stem.equals(Links.stem(verb))) return true;
                // «أكلم» is «كلم» with the imperfect prefix he speaks with: the prefix is not part of the verb
                String bare = bareVerb(w);
                if (bare.length() >= 3 && bare.equals(verb)) return true;
                if (bare.length() >= 3 && Links.stem(bare).equals(Links.stem(verb))) return true;
            }
        }
        return false;
    }

    /**
     * The name after the verb, when the whole sentence came back as the name.
     *
     * <p>«هاتلي محمود على التليفون» gave a contact called «هاتلي محمود على التليفون»: the parser had nothing, so the
     * cleaned sentence became the name and the verb went with it. The person is what is left after the verb.
     */
    static String afterVerb(String said, String[] verbs, String fallback) {
        String s = (said == null ? "" : said).trim();
        // the parser already found the name: «اتصل على محمود» gave «محمود», and taking it apart again would give
        // «على محمود» and break a case that worked
        if (fallback != null && fallback.trim().length() > 0 && !fallback.trim().equals(s)) return fallback;
        String[] words = s.split("\\s+");
        if (words.length < 2) return fallback;
        int at = -1;
        for (int i = 0; i < words.length && at < 0; i++) {
            if (hasVerb(words[i], verbs)) at = i;      // «عايز أكلم ابني»: the verb is not always the first word
        }
        if (at < 0 || at + 1 >= words.length) return fallback;
        StringBuilder sb = new StringBuilder();
        for (int i = at + 1; i < words.length; i++) {
            if (i > at + 1) sb.append(' ');
            sb.append(words[i]);
        }
        String rest = sb.toString().trim();
        // «محمود على التليفون»: the device is where the call goes, not part of the name
        rest = rest.replaceAll("\\s+(على|علي|فى|في)\\s+(التليفون|الموبايل|المحمول|الخط)\\s*$", "").trim();
        return rest.length() == 0 ? "" : NameSlot.clean(rest);
    }

    /** The word without the prefix he speaks verbs with: «أكلم» → «كلم»، «هاتلي» → «هاتلي». */
    static String bareVerb(String w) {
        if (w == null || w.length() < 4) return w == null ? "" : w;
        char c = w.charAt(0);
        if (c == 'ا' || c == 'أ' || c == 'إ' || c == 'آ' || c == 'ي' || c == 'ت' || c == 'ن') {
            return w.substring(1);
        }
        return w;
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
