package ai.ingobia.voice;

/**
 * What is actually being sent.
 *
 * <p>Owner's blind set, 18 December: «ابعت صورة لمحمود» sent a message whose text was «صورة» - the app sent a word that
 * names a thing instead of the thing, to a real person. A message that leaves the phone cannot be taken back, so a body
 * that is only the name of something asks what to send.
 */
public final class Body {

    private Body() { }

    /** The words that name something without saying anything: a picture, a place, a file. */
    static final String[] THINGS = {"صورة", "صوره", "صور", "فوتو", "photo", "picture", "مكان", "لوكيشن", "location",
        "ملف", "فايل", "file", "فيديو", "فديو", "video", "لينك", "لينكك", "link", "ريكورد", "ريكوردينج", "سكرين",
        "سكرينشوت", "screenshot", "ستوري", "ستورى", "فويز", "فويس"};

    /** The question, in his words, when there is nothing to send but the name of a thing. */
    public static final String ASK = "أبعت إيه بالظبط؟";

    /** The question when there is nothing at all to send (ListeningService's send gate, and Runner's status path). */
    public static final String ASK_EMPTY = "أبعت إيه؟";

    /** The question when a status has nothing to post. */
    public static final String ASK_STATUS = "أنشر إيه؟";

    /** Words that point at something said or sent before, so the body is a reference and not the words. */
    static final String[][] OLD = {{"نفس"}, {"اللي", "بعت"}, {"اللي", "بعتت"}, {"اللي", "قلت"}, {"اللي", "قلتلك"},
        {"زي", "اللي"}, {"الرسالة", "اللي"}, {"الرساله", "اللي"}, {"نفسها"}, {"نفسه"}};

    /** «أبعت دلوقتي ولا أفكرك؟» - the body carries a time, and a time in a message is a decision. */
    public static final String ASK_TIME = "أبعت دلوقتي ولا أفكرك؟";

    /**
     * The question this body has to be asked before anything leaves, or "" when it can be sent as it is.
     *
     * <p>Owner's fourth set, 18 December: R16 «ابعت لسارة نفس الرسالة اللي بعتها لمحمود» sent the words «نفس الرسالة اللي بعتها
     * لسارة» - a reference to an old message is not a message. R13 «ابعت لمحمود بعد نص ساعة إني جاي» sent «بعد نص ساعة» as
     * words; a time inside a message he is about to send is a decision between sending now and reminding him.
     */
    public static String asksInstead(String body) {
        if (body == null || body.trim().length() == 0) return "";
        if (thingOnly(body)) return ASK;
        if (refersToOld(body)) return ASK;
        if (TimeInName.has(body) && !timeIsContent(body)) return ASK_TIME;
        if (timeOpens(body)) return ASK_TIME;
        if (describedOpens(body)) return ASK;
        return "";
    }

    /** The days and parts of the day that open a sentence: after «ابعت» they are when to send, not what to say. */
    static final String[] WHEN_OPENS = {"بكره", "بكرة", "النهارده", "النهاردة", "غدا", "الصبح", "صباحا", "الضهر",
        "الظهر", "بعد الضهر", "العصر", "المغرب", "بالليل", "بالعشا", "دلوقتي", "حالا", "بعدين"};

    /**
     * True when the body opens with a day or an hour: «ابعت لماما بكرة إني جاي» is a message whose sending time was named,
     * not a message that carries the word «بكرة».
     *
     * <p>Blind set six, T15 (19 December): the app sent it now, so the message arrived a day before he said it would. The
     * border is the same one {@link #timeIsContent} draws: a time before the words «إني/قوله» is when to send it, a time
     * after them is part of what he is saying.
     */
    /** The descriptions that point at a person instead of naming one, at the front of what he wants to say. */
    static final String[] DESCRIBED_OPENS = {"الجديده", "الجديدة", "الجديد", "التانيه", "التانية", "التاني", "التانى",
        "القديمه", "القديمة", "القديم", "الكبيره", "الكبيرة", "الصغيره", "الصغيرة"};

    /**
     * True when the body opens with a description: «ابعت لسارة الجديدة إني جاي» left «الجديدة» in the message, and the
     * parser hands it there, so the description has to be caught in the body - he is not sure which سارة either, and a
     * message that has left cannot be taken back (blind set six, T32's family, 19 December).
     */
    public static boolean describedOpens(String body) {
        if (body == null) return false;
        String t = IngobiaModel.norm(body).trim();
        if (t.length() == 0) return false;
        String first = t.split(" ")[0];
        for (int i = 0; i < DESCRIBED_OPENS.length; i++) {
            if (first.equals(IngobiaModel.norm(DESCRIBED_OPENS[i]))) return true;
        }
        return false;
    }

    public static boolean timeOpens(String body) {
        if (body == null) return false;
        String t = IngobiaModel.norm(body).trim();
        if (t.length() == 0) return false;
        String[] words = t.split(" ");
        if (words.length < 2) return false;
        String first = words[0];
        for (int i = 0; i < WHEN_OPENS.length; i++) {
            if (first.equals(IngobiaModel.norm(WHEN_OPENS[i]))) return true;
        }
        return When.clockHour(first) >= 0;
    }

    /** The words that open what he wants to say: after them a length of time is the message, not when to send it. */
    static final String[] SAYS = {"ان", "انه", "انها", "اني", "اننا", "قوله", "قولها", "قولهم", "قوله", "بلغه",
        "بلغها", "خبره", "خبرها"};

    /**
     * True when the length of time sits inside what he is saying, not at the front of the sentence.
     *
     * <p>BUILD DECISION, 18 December: «ابعت لمحمود بعد نص ساعة إني جاي» asks when to send; «ابعت لمحمود قوله إننا جايين بعد نص
     * ساعة» carries the half hour as the message. The border is where the words «إن/إننا/قوله» begin - a length after them is
     * something to tell someone, a length before them is when to send.
     */
    public static boolean timeIsContent(String body) {
        if (body == null) return false;
        String t = IngobiaModel.norm(body);
        int saysAt = -1;
        String[] words = t.split(" ");
        int pos = 0;
        for (int i = 0; i < words.length; i++) {
            String w = NameSlot.norm(Normalize.of(words[i]));
            for (int k = 0; k < SAYS.length; k++) {
                if (w.equals(NameSlot.norm(Normalize.of(SAYS[k])))) { saysAt = pos; break; }
            }
            if (saysAt >= 0) break;
            pos += words[i].length() + 1;
        }
        if (saysAt < 0) return false;
        int afterAt = t.indexOf(" بعد ");
        return afterAt > saysAt;
    }

    /** True when the body points at something said or sent before instead of saying it. */
    public static boolean refersToOld(String body) {
        String[] t = IngobiaModel.norm(body).split(" ");
        for (int m = 0; m < OLD.length; m++) {
            String[] want = OLD[m];
            for (int i = 0; i + want.length <= t.length; i++) {
                boolean all = true;
                for (int k = 0; k < want.length; k++) {
                    if (!t[i + k].equals(NameSlot.norm(Normalize.of(want[k])))) { all = false; break; }
                }
                if (all) return true;
            }
        }
        return false;
    }

    /** True when the body is only the name of a thing, and nothing else: «صورة»، «اللوكيشن»، «ملف». */
    public static boolean thingOnly(String body) {
        if (body == null) return false;
        String[] t = IngobiaModel.norm(body).split(" ");
        int words = 0;
        for (int i = 0; i < t.length; i++) {
            if (t[i].length() == 0) continue;
            words++;
            if (!isThing(t[i])) return false;
        }
        return words > 0;
    }

    static boolean isThing(String w) {
        String bare = w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
        for (int i = 0; i < THINGS.length; i++) {
            if (bare.equals(THINGS[i]) || w.equals(THINGS[i])) return true;
        }
        return false;
    }
}
