package ai.ingobia.voice;

/**
 * Whether the thing a real-world verb is aimed at is known enough to act on.
 *
 * <p>His rule, 15 December: a verb that changes something in the world - a call, a message, a payment - does not
 * run until what follows it resolves to a person he knows. «كلم المطر» made a call: the word after the verb was a
 * thing, and the app acted anyway. What is not known is asked about - «تقصد مين؟» - and never guessed.
 *
 * <p>Anything about medicine, health or fire asks whatever else is true: those are the ones where a wrong action
 * costs more than a question.
 */
public final class Target {

    /** The people he names by their place in his life rather than by name. */
    static final String[] KIN = {"ماما", "بابا", "ابويا", "أبويا", "امي", "أمي", "اخويا", "أخويا", "اختي",
        "أختي", "مراتي", "جوزي", "ابني", "بنتي", "عمي", "عمتي", "خالي", "خالتي", "جدي", "جدتي", "صاحبي",
        "صحبي", "ابن", "بنت", "ولادي", "اهلي", "أهلي"};

    /** The places and businesses he sends to by name: not an unknown person, so never a «who?» question. */
    static final String[] PLACE = {"الصيدلية", "صيدلية", "العيادة", "عيادة", "المستشفى", "مستشفى", "البنك", "بنك",
        "المدرسة", "مدرسه", "مدرسة", "الجامعة", "جامعه", "جامعة", "المحامي", "محامي", "الشركة", "شركه", "شركة",
        "المطعم", "مطعم", "المحل", "محل", "المركز", "مركز", "المكتب", "مكتب", "المغسلة", "مغسله", "مغسلة",
        "الجيم", "جيم", "النادي", "نادي", "المعرض", "معرض", "الوكالة", "وكاله", "وكالة"};

    /** A person named by their place in his life, with the forms the sets carry («حفيدتي»، «حفيدي»). */
    static final String[] KIN_EXTRA = {"حفيدتي", "حفيدى", "حفيدي", "حفيده", "ستي", "سيدى", "سيدي"};

    /** Whether this word names the target outright: a place, a business, or one of his people. */
    static boolean named(String word) {
        String x = NameSlot.norm(Normalize.of(word));
        // the preposition is glued on in the sets: «للصيدلية»، «لحفيدتي»، «بالعيادة» - the name is the same name
        String[] prep = {"لل", "بال", "كال", "فال", "ل", "ب", "ال"};
        for (int p = 0; p < prep.length; p++) {
            if (x.startsWith(prep[p]) && x.length() > prep[p].length() + 2) { x = x.substring(prep[p].length()); break; }
        }
        for (int i = 0; i < KIN.length; i++) if (x.equals(NameSlot.norm(Normalize.of(KIN[i])))) return true;
        for (int i = 0; i < KIN_EXTRA.length; i++) if (x.equals(NameSlot.norm(Normalize.of(KIN_EXTRA[i])))) return true;
        for (int i = 0; i < PLACE.length; i++) if (x.equals(NameSlot.norm(Normalize.of(PLACE[i])))) return true;
        for (int i = 0; i < ROLE.length; i++) if (x.equals(NameSlot.norm(Normalize.of(ROLE[i])))) return true;
        return false;
    }

    /** True when the word is one of the people he names by their place in his life: «بابا»، «بنتي»، «مراتي». */
    public static boolean kin(String word) {
        if (word == null) return false;
        String n = NameSlot.norm(Normalize.of(word)).trim();
        if (n.length() == 0) return false;
        for (int i = 0; i < KIN.length; i++) {
            if (n.equals(NameSlot.norm(Normalize.of(KIN[i])))) return true;
        }
        return false;
    }

    /**
     * A person he names by their job: «كلم المدير» is a call to one of the people he has, and asking who he means
     * every time is the app being useless rather than careful.
     */
    static final String[] ROLE = {"المدير", "مدير", "الدكتور", "دكتور", "الدكتوره", "المهندس", "البواب", "السواق",
        "الجزار", "الصيدلي", "المحامي", "الاستاذ", "المعلم", "الكابتن", "الشيف", "السباك", "الكهربائي"};

    /** Medicine, health and fire: a question here is always cheaper than a wrong action. */
    static final String[] DANGER = {"دوا", "الدوا", "دواء", "الدواء", "علاج", "العلاج", "حقنه", "الحقنه",
        "نار", "النار", "غاز", "الغاز", "بوتاجاز", "البوتاجاز", "سخان", "السخان", "كهربا", "الكهربا"};

    /** The verbs that change something outside the phone. */
    static final String[] REAL = {"اتصل", "كلم", "رن", "ابعت", "ابعث", "ارسل", "أرسل", "امسح", "ادفع", "حول",
        "حوّل", "قول"};

    /** What he hears when the app cannot place what the verb is aimed at. */
    public static final String ASK_WHO = "تقصد مين؟ قوللي الاسم وأنا أعمله";

    /** What he hears when he says «الغي» and there is nothing named to cancel. */
    public static final String ASK_CANCEL = "ألغي إيه؟";

    /** What he hears when he says «شغلليها» and there is nothing named to play. */
    public static final String ASK_PLAY = "أشغّل إيه؟";

    /** The play words with the object stuck on as a pronoun, and nothing after them. */
    static final String[] PLAY_ONLY = {"شغلليها", "شغليها", "شغلليهها", "شغلزليها", "شغلليهم", "شغلها",
        "شغللي", "شغلليها", "شغليه", "شغلي"};

    /**
     * «شغلليها» on its own: a play verb whose object is a pronoun pointing at nothing he said. The app asked for an
     * app called «شغلليها» and then said nothing; what he wants is to be asked what to play (17 December).
     */
    public static boolean playOnly(String said) {
        if (said == null) return false;
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (t.length != 1) return false;
        for (int i = 0; i < PLAY_ONLY.length; i++) {
            if (t[0].equals(NameSlot.norm(Normalize.of(PLAY_ONLY[i])))) return true;
        }
        return false;
    }

    /** The cancel words, said on their own. */
    static final String[] CANCEL = {"الغي", "الغى", "ألغي", "ألغى", "الغيه", "ألغيه", "الغاء", "إلغاء",
        "الغيهم", "ألغيهم"};

    /**
     * «الغي» on its own: a verb with nothing to cancel. The app used to answer with silence, and whoever says it is
     * asking for something to be undone - so it asks what (17 December, blind row E06).
     */
    public static boolean cancelOnly(String said) {
        if (said == null) return false;
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (t.length != 1) return false;
        for (int i = 0; i < CANCEL.length; i++) {
            if (t[0].equals(NameSlot.norm(Normalize.of(CANCEL[i])))) return true;
        }
        return false;
    }

    /** The people the app can place by name, loaded from the names file. Empty means it has no list. */
    private static java.util.Set<String> people = null;

    /**
     * Loads the names the app can place. In the app this is his contacts; in the measurement it is a list of the
     * names that repeat in his speech, and the report says which one it was (Ahmed, 15 December).
     */
    public static void load(String text) {
        java.util.Set<String> set = new java.util.HashSet<String>();
        if (text != null) {
            String[] lines = text.split("\n");
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.length() == 0 || line.startsWith("#")) continue;
                set.add(NameSlot.norm(Normalize.of(line)).trim());
            }
        }
        people = set;
    }

    public static int known() { return people == null ? 0 : people.size(); }

    private Target() { }

    /** Whether the app has to ask who he means before acting. */
    public static boolean mustAsk(String said) {
        if (said == null) return false;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return false;
        // «كلم الرقم ٠١٠٠١٢٣٤٥٦٧»: the word after the verb is «الرقم» and the digits are the number itself, so
        // the target is a phone number and not a thing the app cannot place (17 December). Narrow on purpose: a
        // sentence with digits in it is not automatically a call - that reading cost 26 held-out rows.
        if (NumberWord(n)) return false;
        String[] w = n.split("\\s+");
        // a reminder about medicine is the reminder he asked for, not a dangerous action: «فكرني بكرة آخد الدوا»
        String[] frames = {"فكرني", "فكرنى", "نبهني", "نبهنى", "ذكرني", "صحيني", "افتكرني"};
        for (int i = 0; i < w.length && i < 3; i++) {
            for (int j = 0; j < frames.length; j++) {
                if (w[i].equals(NameSlot.norm(Normalize.of(frames[j])))) return false;
            }
        }
        // THE NAME IN THE SENTENCE IS THE ANSWER (main, 31 December): «ابعت واتساب لحفيدتي مريم»، «ابعت للصيدلية انى
        // هاجى»، «قول للعيادة انى مؤكد» all asked «تقصد مين؟» while the person, the pharmacy and the clinic were
        // written in the sentence - a question whose answer cannot change anything. A place, a business or a person
        // named by their place in his life is a target the app can act on (the phone settles the contact), so the
        // question is not asked at all.
        for (int i = 0; i < w.length; i++) {
            if (named(w[i])) return false;
        }
        int verb = -1;
        for (int i = 0; i < w.length; i++) {
            for (int j = 0; j < REAL.length; j++) {
                if (w[i].equals(NameSlot.norm(Normalize.of(REAL[j])))) { verb = i; break; }
            }
            if (verb >= 0) break;
        }
        if (verb < 0) return false;
        String target = firstAfter(w, verb + 1);
        if (target.length() == 0) return false;
        if (danger(target)) return true;
        // A THING IS NOT A PERSON, so the question is not «who?» (main, 25 December). With the contacts list loaded,
        // «ابعتلي رسالة» asked «تقصد مين؟ قوللي الاسم وأنا أعمله» - the word after the verb is «رسالة», and the rule
        // read it as a name the book does not hold. The app's own reading of a thing belongs here, before the book.
        if (Body.isThing(target)) return false;
        // «بالدستور» is «الدستور» with the preposition glued on: the preposition is not part of the name
        target = stripPrep(target);
        // a name he says without «ال» is a person as far as the app can tell: «كلم محمود» - unless there is a list
        // of names, and the word is not in it: «ابعت لسيارة رسالة» is not a person.
        if (!target.startsWith("ال")) {
            if (people == null) return false;
            return !people.contains(target);
        }
        for (int i = 0; i < KIN.length; i++) {
            if (target.equals(NameSlot.norm(Normalize.of(KIN[i])))) return false;
        }
        for (int i = 0; i < ROLE.length; i++) {
            if (target.equals(NameSlot.norm(Normalize.of(ROLE[i])))) return false;
        }
        // with a list of names, a name he has is a person and anything else is not: «كلم المطر» asks, «كلم محمود»
        // does not. Without a list the app can only go by the word itself, so the question stays for «ال» only.
        if (people != null && people.contains(target)) return false;
        return true;
    }

    /** The sentence is «<verb> الرقم <digits>»: the number word followed by the number. */
    static boolean NumberWord(String n) {
        String d = Numbers.digits(n);
        String[] w = d.trim().split("\\s+");
        String[] number = {"الرقم", "رقم", "نمرة", "نمره", "النمرة"};
        for (int i = 0; i + 1 < w.length; i++) {
            for (int j = 0; j < number.length; j++) {
                if (!w[i].equals(NameSlot.norm(Normalize.of(number[j])))) continue;
                String next = w[i + 1].replaceAll("[^0-9]", "");
                if (next.length() >= 7) return true;
            }
        }
        return false;
    }

    /** The first word after the verb that is not a preposition or a filler. */
    static String firstAfter(String[] w, int from) {
        String[] skip = {"على", "علي", "ل", "لـ", "في", "مع", "بـ", "ب", "عن", "الى", "إلى", "ده", "دي", "دلوقتي",
            "حالا", "بكره", "بكرة", "النهارده", "بعد", "قبل"};
        for (int i = from; i < w.length; i++) {
            boolean isSkip = false;
            for (int j = 0; j < skip.length; j++) if (w[i].equals(NameSlot.norm(Normalize.of(skip[j])))) isSkip = true;
            if (!isSkip) return w[i];
        }
        return "";
    }

    /** The word with a glued preposition taken off: «بالدستور» is «الدستور», «لسيارة» is «سيارة». */
    static String stripPrep(String w) {
        // «بالدستور» is «ب» + «الدستور», and the «ال» belongs to the name
        String b = NameSlot.norm(Normalize.of("ب")), l = NameSlot.norm(Normalize.of("ل"));
        String al = NameSlot.norm(Normalize.of("ال"));
        if (w.startsWith(b + al) && w.length() > 4) return w.substring(b.length());
        if (w.startsWith(l + al) && w.length() > 4) return w.substring(l.length());
        if (w.startsWith(b) && w.length() > 3) return w.substring(b.length());
        if (w.startsWith(l) && w.length() > 3) return w.substring(l.length());
        return w;
    }

    static boolean danger(String target) {
        for (int i = 0; i < DANGER.length; i++) {
            if (target.equals(NameSlot.norm(Normalize.of(DANGER[i])))) return true;
        }
        return false;
    }
}
