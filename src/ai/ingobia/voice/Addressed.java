package ai.ingobia.voice;

/**
 * A note has nobody's name on it.
 *
 * <p>Measured 21 December on 816 Egyptian commands written by somebody other than the generator: 35 rows were read as
 * the wrong action, and 32 of them were one shape - a write verb with a person in the sentence. «اكتب لبابا على واتساب»
 * and «اكتب لسارة انى هروح السوق» were written down as notes, and «سجل صوت لبابا» was a note too (once a volume
 * change), when what he asked for was a message to that person. The generated corpus never showed this: it writes
 * «اكتب ملاحظة …» with no recipient, so the note verb alone was enough there.
 *
 * <p>Two answers, and neither of them is a note:
 *
 * <ul>
 *   <li>a write verb, a person and something to say → a message to that person. The body is NOT sent from here: a
 *       message that has left cannot be taken back, and «اكتب» is not «ابعت», so the app asks what to send and the
 *       send path runs only when he says the words.
 *   <li>a voice message → this app does not send one, and it says so out loud instead of writing a note.
 * </ul>
 *
 * <p>BUILD DECISION, 21 December (main's standing rule that the app never acts on a meaning it guessed and never
 * answers with silence): the first of these asks rather than sends.
 */
public final class Addressed {

    private Addressed() { }

    /** The verbs that write something down. */
    static final String[] NOTE_VERBS = {"اكتب", "اكتبلي", "اكتبلى", "سجل", "سجللي", "سجللى", "احفظ", "دون", "دوّن"};

    /** Words that make it a message and not something he wrote for himself: what he wants passed on. */
    static final String[] SAYS = {"انى", "اني", "إني", "إنى", "انه", "إنه", "انها", "إنها", "يقول", "قول",
            "واتساب", "whatsapp", "رساله", "رسالة", "مسج", "message", "على الواتس"};

    /** A voice message: something this app does not send. */
    static final String[] VOICE = {"صوت", "صوتيه", "صوتية", "فويس", "voice", "تسجيل"};

    /** «لي» and «لك» are not people: a note written for himself keeps the «ل» of the language, not of an address. */
    static final String[] NOT_A_PERSON = {"ي", "يا", "يه", "يك", "كم", "نا", "ه", "ها", "هم", "كو", "ك",
            "لملاحظه", "للملاحظه", "لملاحظة", "للملاحظة", "لنوته", "للنوته", "لبعض", "لحد", "لحاجه", "لحاجة"};

    static String norm(String w) { return NameSlot.norm(Normalize.of(w)).trim(); }

    /** Whether the sentence opens with a write verb. */
    public static boolean writes(String said) {
        String[] w = norm(said).split(" ");
        if (w.length == 0) return false;
        for (int i = 0; i < NOTE_VERBS.length; i++) {
            if (w[0].equals(norm(NOTE_VERBS[i]))) return true;
        }
        return false;
    }

    /** The person the sentence is addressed to, as he said it, or "" when it is addressed to nobody. */
    public static String person(String said) {
        String[] w = norm(said).split(" ");
        for (int i = 1; i < w.length; i++) {
            String t = w[i];
            if (t.length() < 3 || !t.startsWith("ل")) continue;
            String rest = t.substring(1);
            boolean skip = false;
            for (int k = 0; k < NOT_A_PERSON.length; k++) if (rest.equals(NOT_A_PERSON[k])) { skip = true; break; }
            if (skip) continue;
            return rest;
        }
        return "";
    }

    /** The words that follow «انى» / «إن» / «يقول»: what he wants passed on, as he said it. */
    public static final String[] BODY_MARK = {"انى", "اني", "إني", "إنى", "انه", "إنه", "انها", "إنها", "يقول", "قول"};

    /** Words that name the channel, not the message: «على واتساب» is not part of what he wants said. */
    static final String[] CHANNEL = {"واتساب", "whatsapp", "رساله", "رسالة", "مسج", "message", "على", "علي", "في"};

    /**
     * What the app understood he wants passed on, or "" when the sentence has nothing to say.
     *
     * <p>Main's instruction, 21 December: the question must not be «هتبعت إيه؟», which asks him to say it all again,
     * but a confirmation in the words the app understood - «هبعت لسارة: أنا هروح السوق. أبعتها؟». So the words have
     * to come out of the sentence itself and travel with the message, and the send gate shows them before anything
     * leaves the phone.
     */
    public static String body(String said) {
        String[] raw = said.trim().split("\\s+");
        String[] n = norm(said).split(" ");
        if (raw.length != n.length) return "";
        // THE PERSON COMES FIRST, THE MESSAGE AFTER HIM (2 January): «قول لماما إني جاي» was read with the body starting
        // at the first mark in the sentence - «قول» - which here is the command, not the message, so mama would have
        // received «قول لماما إني جاي» in full. The mark only starts the body when it comes AFTER the person he named.
        int person = -1;
        for (int i = 1; i < n.length; i++) {
            if (n[i].length() < 3 || !n[i].startsWith("ل")) continue;
            String rest = n[i].substring(1);
            boolean skip = false;
            for (int k = 0; k < NOT_A_PERSON.length; k++) if (rest.equals(NOT_A_PERSON[k])) { skip = true; break; }
            if (!skip) { person = i; break; }
        }
        for (int i = person + 1; i < n.length && i > 0; i++) {
            for (int k = 0; k < BODY_MARK.length; k++) {
                if (n[i].equals(norm(BODY_MARK[k]))) return join(raw, i);
            }
        }
        // no «انى» after the person: the words after him, with the channel words taken out
        if (person < 0) return "";
        StringBuilder b = new StringBuilder();
        for (int i = person + 1; i < raw.length; i++) {
            boolean channel = false;
            for (int k = 0; k < CHANNEL.length; k++) if (n[i].equals(norm(CHANNEL[k]))) { channel = true; break; }
            if (channel) continue;
            if (b.length() > 0) b.append(' ');
            b.append(raw[i]);
        }
        String out = b.toString().trim();
        // one word after the person with no «انى» in front of it is part of the name, not a message: «سجل لبنتي مريم»
        // is «مريم», the daughter, and the note is not the word «مريم»
        return out.indexOf(' ') < 0 ? "" : out;
    }

    static String join(String[] w, int from) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i < w.length; i++) {
            if (b.length() > 0) b.append(' ');
            b.append(w[i]);
        }
        return b.toString().trim();
    }

    /** Whether what he wants said is in the sentence: a message and not a note for himself. */
    public static boolean saysSomething(String said) {
        String n = norm(said);
        for (int i = 0; i < SAYS.length; i++) if (WordMatch.has(n, norm(SAYS[i]))) return true;
        return false;
    }

    /** Whether the verb is «سجل» and its family: recording something, which this app sends as a voice message. */
    public static boolean records(String said) {
        String[] w = norm(said).split(" ");
        if (w.length == 0) return false;
        String[] rec = {"سجل", "سجللي", "سجللى", "سجلها", "سجلهها", "سجله"};
        for (int i = 0; i < rec.length; i++) if (w[0].equals(norm(rec[i]))) return true;
        return false;
    }

    /** Whether he asked for a voice message. */
    public static boolean voice(String said) {
        String n = norm(said);
        for (int i = 0; i < VOICE.length; i++) if (WordMatch.has(n, norm(VOICE[i]))) return true;
        return false;
    }

    /**
     * The person a write-verb sentence is addressed to, or "" when it is a note for himself. The person alone is
     * enough: «سجل لبنتي مريم» is addressed to مريم and asks what to record for her, while «اكتب لي ملاحظة عن الكهربا»
     * keeps its «لي» and stays a note.
     */
    public static String messageTo(String said) {
        if (!writes(said)) return "";
        String p = person(said);
        if (p.length() == 0) return "";
        // the «ل» of a sentence is not always a person: «اشتري لبس» is buying clothes, and «لبس» starts with a «ل».
        // A person is certain when the sentence says what to pass on («انى»، «واتساب»، «رسالة») or when the word is one
        // of the words for the people around him. The corpus caught the first rule on its own rows (18 of them,
        // 21 December): «أنا عايز تسجل اشتري لبس بكرة الصبح» was read as a message to «بس».
        if (saysSomething(said) || family(p)) return p;
        return "";
    }

    /** The words for the people around him, and the titles that stand for a person. */
    static final String[] FAMILY = {"ماما", "بابا", "مامي", "بابي", "امي", "أمي", "ابويا", "أبويا", "ابوي", "اخويا",
            "أخويا", "اختي", "أختي", "اخي", "أخي", "جوزي", "مراتي", "بنتي", "ابني", "ولدي", "اولادي", "أولادي",
            "خالتي", "خالي", "عمي", "عمتي", "ستي", "جدي", "جدتي", "صاحبي", "صاحبتي", "صديقي", "صديقتي", "صحابي",
            "حبيبي", "خطيبي", "خطيبتي", "دكتور", "الدكتور", "دكتوره", "دكتورة", "معلمي", "مديري", "زميلي", "ابنتي"};

    public static boolean family(String w) {
        String n = norm(w);
        for (int i = 0; i < FAMILY.length; i++) if (n.equals(norm(FAMILY[i]))) return true;
        return false;
    }

    /** A voice message addressed to somebody, which this app cannot send. */
    public static String voiceTo(String said) {
        if (!writes(said)) return "";
        if (person(said).length() == 0) return "";
        return voice(said) ? person(said) : "";
    }

    /** The family words: «ولدي كريم» is one person - the word says who he is to him, the name says which one. */
    static final String[] KIN = {"ولدي", "ابني", "إبني", "بنتي", "بنتى", "امي", "أمي", "امى", "ابويا", "أبويا",
            "اخويا", "أخويا", "اختي", "أختي", "مراتي", "جوزي", "حبيبي", "صاحبي", "صاحبى", "والدي", "والدتي"};

    /** Whether the word is a family word rather than a name. */
    public static boolean kinship(String w) {
        if (w == null) return false;
        String n = NameSlot.norm(Normalize.of(w)).trim();
        for (int i = 0; i < KIN.length; i++) {
            if (n.equals(NameSlot.norm(Normalize.of(KIN[i])))) return true;
        }
        return false;
    }

    /**
     * «ابعت فويس لبابا» is a voice message he asks to send, not a message to somebody called «فويس»: the parser read the
     * word as the recipient and the app asked «أبعت لمين؟» (found in the blind slice, 21 December). The app cannot send
     * one, and saying so is the answer.
     */
    public static boolean voiceMessage(String said) {
        if (said == null) return false;
        String t = " " + NameSlot.norm(Normalize.of(said)) + " ";
        boolean word = t.indexOf(" فويس ") >= 0 || t.indexOf("voice") >= 0
                || t.indexOf(" رساله صوتيه ") >= 0 || t.indexOf(" رسالة صوتيه ") >= 0
                || t.indexOf(" رساله صوتيه ") >= 0
                ;
        // «سجل صوت لماما» and «سجل صوت لبابا على واتساب» are the same request as «ابعت فويس لماما» (1 January): the
        // word «صوت» behind a RECORDING verb, with a person named, and the app answered both with nothing at all. Only
        // the recording verb: «ابعت صوت لأحمد» already goes to أحمد with its own refusal, and reading it here emptied
        // the name (SendChannelTest caught it the same hour).
        boolean records = t.indexOf(" سجل ") >= 0 || t.indexOf(" سجلي ") >= 0 || t.indexOf(" سجلوا ") >= 0;
        boolean soundAlone = records && (t.indexOf(" صوت ") >= 0 || t.indexOf(" صوتيه ") >= 0);
        if (!word && !soundAlone) return false;
        boolean sends = t.indexOf(" ابعت ") >= 0 || t.indexOf(" اكتب ") >= 0 || t.indexOf(" سجل ") >= 0
                || t.indexOf(" ابعت ") >= 0 || t.indexOf(" ابعتل ") >= 0;
        return sends && person(said).length() > 0;
    }

    /** Said out loud when he asks for a voice message: the app does not send one, and saying so is not silence. */
    public static String CANNOT_VOICE = "مش بعرف أبعت رسالة صوتية — أقدر أكتب له رسالة نصية";
}
