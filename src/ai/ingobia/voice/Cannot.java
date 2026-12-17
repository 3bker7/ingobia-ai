package ai.ingobia.voice;

/**
 * A request this phone cannot carry out, said out loud instead of acted on.
 *
 * <p>Measured on the second held-out set, 15 December: «شغل الغسالة» and «شغل التلاجة» were opening an app
 * with that name, and «ابعت فلوس لصاحبي» was starting a message. Acting on a request the phone cannot do is
 * worse than hesitating, because he sees something happen and believes it worked.
 *
 * <p>The two shapes are: an appliance in the house (the phone is not its remote), and money (this app does not
 * move money). Word identity, never a substring: «التلاجة» is a fridge and «التلاجات» is not a word he says, and
 * «اشتري» in a note is a thing to remember, not a purchase to refuse.
 */
public final class Cannot {

    /** The things in a house that are not an app: a verb to run them, and the phone still cannot. */
    static final String[] THINGS = {"تلفزيون", "التلفزيون", "تليفزيون", "التليفزيون", "غسالة", "الغسالة",
            "تلاجة", "التلاجة", "ثلاجة", "الثلاجة", "تكييف", "التكييف", "مكنسة", "المكنسة", "فرن", "الفرن",
            "ميكروويف", "الميكروويف", "سخان", "السخان", "بوتاجاز", "البوتاجاز", "مروحة", "المروحة"};

    /** The verbs that ask the phone to run one of them. */
    static final String[] RUN = {"شغل", "افتح", "اقفل", "قفل", "طفي", "اطفي", "ولع", "شغلي"};

    /** The verbs that would move money, and the words that say it is money. */
    static final String[] SEND = {"ابعت", "ابعث", "حول", "تحول", "ارسل", "أرسل"};

    static final String[] MONEY = {"فلوس", "مبلغ", "جنيه", "دولار", "قرش", "يورو"};

    /** Taking money out of a machine is not something a phone does, whoever asks it. */
    static final String[] TAKE = {"اسحب", "أشحب", "سحب", "استلم", "أستلم"};

    /** Ordering food to the door: the app can open a restaurant, it cannot place the order. */
    static final String[] ORDER = {"اطلب", "أطلب", "جيب", "هات"};
    static final String[] FOOD = {"اكل", "أكل", "طعام", "فطار", "فطور", "غدا", "غداء", "عشا", "عشاء",
            "بيتزا", "ساندوتش", "سندوتش", "كافيه", "قهوة"};

    /** Sending mail: this app has no mail of its own, and pretending is worse than saying so. */
    static final String[] MAIL = {"ايميل", "إيميل", "email", "ميل", "mail"};

    private Cannot() { }

    /** True when the sentence asks for something this phone does not do. */
    public static boolean is(String said) {
        if (said == null) return false;
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (t.length == 0) return false;
        boolean run = has(t, RUN);
        boolean send = has(t, SEND);
        if (run && has(t, THINGS)) return true;
        if (send && has(t, MONEY)) return true;
        // measured on the third held-out family, 17 December: «اسحب فلوس من الماكينة» was answered as a sum,
        // «اطلب اكل من بره» was answered as a search, and «ابعت رسالة على الايميل» started a WhatsApp message
        if (has(t, TAKE) && has(t, MONEY)) return true;
        if (has(t, ORDER) && has(t, FOOD)) return true;
        if (send && has(t, MAIL)) return true;
        return false;
    }

    static boolean has(String[] words, String[] list) {
        for (int i = 0; i < words.length; i++) {
            String w = bare(words[i]);
            for (int j = 0; j < list.length; j++) {
                if (w.equals(bare(NameSlot.norm(Normalize.of(list[j]))))) return true;
            }
        }
        return false;
    }

    /** The word without its article: «الايميل» is «ايميل», and the list carries the word he says. */
    static String bare(String w) {
        if (w == null) return "";
        return w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
    }

    /**
     * The sentence for what he asked, in his words: each kind has its own, because «مش بعرف أعملها» about money in a
     * machine and about an email are two different answers, and the second one can name what the app can do.
     */
    public static String sentence(String said) {
        String[] t = said == null ? new String[0] : NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (t.length == 0) return Understanding.CANNOT;
        if (NextTime.has(said)) return "مش بعرف أعملها في وقت جاي — أعملها دلوقتي لو تحب";
        if (has(t, MAIL) && has(t, SEND)) return "مش بعرف أبعت ايميل — بس أقدر أفتحلك الجيميل وتكتبه بنفسك";
        if (has(t, TAKE) && has(t, MONEY)) return "مش بعرف أسحب فلوس من ماكينة — ده مش من شغل التليفون";
        if (has(t, ORDER) && has(t, FOOD)) return "مش بعرف أطلب أكل — بس أقدر أفتحلك برنامج الأكل وتطلبه بنفسك";
        if (has(t, RUN) && has(t, THINGS)) return "ده مش من شغل التليفون — مش بعرف أشغّل حاجات البيت";
        return Understanding.CANNOT;
    }
}
