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

    private Cannot() { }

    /** True when the sentence asks for something this phone does not do. */
    public static boolean is(String said) {
        if (said == null) return false;
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (t.length == 0) return false;
        boolean run = has(t, RUN);
        boolean send = has(t, SEND);
        if (run && has(t, THINGS)) return true;
        return send && has(t, MONEY);
    }

    static boolean has(String[] words, String[] list) {
        for (int i = 0; i < words.length; i++) {
            for (int j = 0; j < list.length; j++) {
                if (words[i].equals(NameSlot.norm(Normalize.of(list[j])))) return true;
            }
        }
        return false;
    }
}
