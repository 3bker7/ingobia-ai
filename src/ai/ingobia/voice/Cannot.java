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

    /**
     * What the phone cannot change from inside a request: routing a call's sound to the speaker, and the call
     * itself. «شغل المكالمة على السماعة» was read as opening an app (17 December) - it is a state of the phone
     * during a call, and this app has no control over it.
     */
    static final String[] CALL_THINGS = {"المكالمة", "المكالمه", "السماعة", "السماعه", "السبيكر", "speaker"};

    /**
     * The phone's own settings: asked about («ازاي أغير الخلفية»، «ازاي أفضى مساحة») or complained about («التاتش مش
     * مظبوط»، «السماعة فيها وش»، «التطبيق بيهنج»). Owner, 19 December: this is answered out loud and counted as
     * «مش قادر» - never silence, and never a question about what to open.
     */
    static final String[] SETTINGS = {"الخلفية", "الخلفيه", "المساحة", "المساحه", "التاتش", "اللمس", "الشاشة",
            "الشاشه", "السماعة", "السماعه", "البطارية", "البطاريه", "الفورمات", "الواي", "الوايفاي", "البلوتوث",
            "الكاميرا", "الذاكرة", "الذاكره", "التخزين", "النظام", "الاندرويد", "التطبيق", "الجهاز", "الموبايل",
            "التليفون", "النت", "الشبكة", "الشبكه",
            // the phone's own parts he complains about: «الصور مش بتتحمل»، «الكيبورد بيقفل»، «اللمس بيعلق»،
            // «الوقت بيغيّر لوحده»، «صوت الإشعار مش بيطلع» (measured 19 December)
            "الصور", "الكيبورد", "اللمس", "الوقت", "الإشعار", "الاشعار", "الاشعارات", "الإشعارات",
            "الأيقونات", "الايقونات", "الرسايل", "الملفات", "التنبيهات"};

    /** How he opens such a sentence: a question about how, or a complaint that it is not right. */
    static final String[] ASKING = {"ازاي", "إزاي", "ليه", "ليش", "هل", "ينفع", "عايز أعرف"};

    static final String[] BROKEN = {"مش مظبوط", "مش مظبوطة", "مش مظبوطه", "بيهنج", "بيهنج", "وحش", "بطيء",
            "بطيئة", "بايت", "بايتة", "خربان", "خربانة", "فيها وش", "مش شغال", "مش شغالة", "مش شغاله",
            "مش راضي", "مش عارف أظبط",
            "بيتحمل", "بتتحمل", "بيعلق", "بتعلق", "بيقفل", "بتقفل", "بيطلع", "بتطلع", "بيغير", "بيغيّر",
            "بيقطع", "بيفصل", "بيوقف", "بيختفي"};

    /** What it says for one of them: a phone thing, said plainly, with where to look. */
    public static final String PHONE_LINE =
            "دي حاجة في إعدادات التليفون مش بعرف أغيرها — افتح الإعدادات وأنا أقولك فين";

    /** Whether this is a question or a complaint about the phone's own settings, rather than a request. */
    public static boolean phoneThing(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return false;
        String n = Normalize.of(s);
        boolean thing = false;
        for (int i = 0; i < SETTINGS.length; i++) {
            if (WordMatch.has(n, Normalize.of(SETTINGS[i]))) { thing = true; break; }
        }
        if (!thing) return false;
        for (int i = 0; i < ASKING.length; i++) if (WordMatch.has(n, Normalize.of(ASKING[i]))) return true;
        for (int i = 0; i < BROKEN.length; i++) if (n.indexOf(Normalize.of(BROKEN[i])) >= 0) return true;
        return false;
    }

    /**
     * The phone's own switches, asked to be flipped: airplane mode and mobile data. Swept 20 December - every
     * capability word with every verb - and «اقفل الطيران» and «أطفي الداتا» were read as programs called «شي ان»
     * and «الهاتف», so the app took him to the home screen instead of answering. They are not apps and no request
     * here can flip them, so they get the settings line instead of «مفهمتش» (he was heard; the app cannot do it).
     */
    static final String[] SWITCHES = {"الطيران", "طيران", "الداتا", "داتا", "الانترنت", "انترنت",
            "الشبكة", "الشبكه", "النت"};

    /**
     * Stopping, resuming or asking what is left of a timer. The app can set one, and it does not keep it: every shape
     * was answered «يعني الساعة كام تقريبًا؟» or sent to the alarm list (swept 20 December, every timer shape).
     */
    public static String timerThing(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return null;
        String n = Normalize.of(s);
        boolean timer = WordMatch.has(n, Normalize.of("المؤقت")) || WordMatch.has(n, Normalize.of("مؤقت"))
                || WordMatch.has(n, Normalize.of("العدّاد")) || WordMatch.has(n, Normalize.of("العداد"))
                || WordMatch.has(n, Normalize.of("عدّاد")) || WordMatch.has(n, Normalize.of("عداد"));
        if (!timer) return null;
        String[] stop = {"اقفل", "وقف", "بطل", "الغي", "ألغي", "شيل"};
        for (int i = 0; i < stop.length; i++) {
            if (WordMatch.has(n, Normalize.of(stop[i]))) {
                return "مش بعرف أوقف المؤقت من هنا — افتح الساعة وأنا أوقفه معاك";
            }
        }
        // «شغل المؤقت تاني» is resuming it, and it was read as a program called «المؤقت تاني»
        if (WordMatch.has(n, Normalize.of("تاني")) || WordMatch.has(n, Normalize.of("تانى"))) {
            return "مش بعرف أكمّل مؤقت وقف — افتح الساعة وأنا أظبطه معاك";
        }
        String[] again = {"كمل", "كمّل", "ارجع", "رجع"};
        for (int i = 0; i < again.length; i++) {
            if (WordMatch.has(n, Normalize.of(again[i]))) {
                return "مش بعرف أكمّل مؤقت وقف — افتح الساعة وأنا أظبطه معاك";
            }
        }
        if (WordMatch.has(n, Normalize.of("باقي")) || WordMatch.has(n, Normalize.of("فاضل"))
                || WordMatch.has(n, Normalize.of("وصل"))) {
            return "مش بعرف أقول الباقي — بص على المؤقت في الساعة";
        }
        return null;
    }

    /**
     * A cancel about something this app does not keep, or about all of them at once. Swept 20 December: «الغي الموعد»
     * was answered «يعني الساعة كام تقريبًا؟», «الغي كل التذكيرات» the same, and «الغي الرسالة» became «أبعت لمين،
     * وأقول إيه؟» — a question about sending, for a request to take something back.
     */
    public static String cancelThing(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return null;
        String n = Normalize.of(s);
        String[] verbs = {"الغي", "ألغي", "الغى", "ألغى", "امسح", "شيل", "وقف", "بطل", "اقفل"};
        boolean verb = false;
        for (int i = 0; i < verbs.length; i++) if (WordMatch.has(n, Normalize.of(verbs[i]))) { verb = true; break; }
        if (!verb) return null;
        // the whole list is its own answer: «الغي كل التذكيرات» is a question with the list, not one name
        if (WordMatch.has(n, Normalize.of("كل")) || WordMatch.has(n, Normalize.of("كله"))) {
            String[] all = {"التذكيرات", "المنبهات", "المنبهين", "الملاحظات"};
            for (int i = 0; i < all.length; i++) {
                if (WordMatch.has(n, Normalize.of(all[i]))) {
                    return "مش بعرف ألغي الكل مرة واحدة — قوللي أنهي واحد";
                }
            }
        }
        // a reminder or an alarm keeps its own path: «شيل تذكير الموعد» is a reminder he named «الموعد», and this
        // guard was answering it with the calendar (found by the release gate, 20 December). The app itself records
        // reminders from his own words, so any word can be a reminder's name. The plural and the article are the same
        // word here: the guard knew «تذكير» and not «التذكيرات», so «شيل الموعد من التذكيرات» was answered with the
        // calendar and «شيل المكالمة من التذكيرات» as if he wanted a message deleted (found 20 December, sweeping
        // every cancel verb against every reminder name).
        String[] own = {"تذكير", "التذكير", "تذكيرات", "التذكيرات", "منبه", "المنبه", "منبهات", "المنبهات",
                "مؤقت", "المؤقت", "موقت", "الموقت"};
        for (int i = 0; i < own.length; i++) if (WordMatch.has(n, Normalize.of(own[i]))) return null;
        String[] when = {"موعد", "الموعد", "ميعاد", "الميعاد", "التقويم", "تقويم"};
        for (int i = 0; i < when.length; i++) {
            if (WordMatch.has(n, Normalize.of(when[i]))) {
                return "مش بعرف ألغي موعد من التقويم — افتح التقويم وأنا أدور معاك عليه";
            }
        }
        String[] sent = {"رسالة", "الرسالة", "رسايل", "الرسايل", "بوست", "البوست", "حالة", "الحالة"};
        for (int i = 0; i < sent.length; i++) {
            if (WordMatch.has(n, Normalize.of(sent[i]))) {
                return "مش بعرف أمسح رسالة — افتحلي واتساب وأنا أمسحها معاك";
            }
        }
        return null;
    }

    /**
     * The verbs that ask to put a program on the phone. The app cannot install anything, and «نزل برنامج مش موجود
     * خالص» ended in silence while «نزل واتساب» asked «مفهمتش» (swept 20 December, every app name with every verb).
     * Silence about a request the app will never do is the worst answer it gives.
     */
    static final String[] INSTALL = {"نزل", "نزّل", "حمل", "حمّل", "ثبت", "ثبّت", "نزلها", "حملها"};

    public static final String INSTALL_LINE = "مش بعرف أنزّل برامج — افتح البلاي ستوري وأنا أدور معاك على اللي عايزه";

    /** Whether this is a request to install a program on the phone. */
    public static boolean installs(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return false;
        String n = Normalize.of(s);
        boolean verb = false;
        for (int i = 0; i < INSTALL.length; i++) if (WordMatch.has(n, Normalize.of(INSTALL[i]))) { verb = true; break; }
        if (!verb) return false;
        // «نزل السوق» is going down to the market, not installing anything: the request needs a program in it, either a
        // name the phone ships or the word for one
        String[] kinds = {"برنامج", "تطبيق", "لعبه", "لعبة", "ابليكيشن", "أبليكيشن", "app"};
        for (int i = 0; i < kinds.length; i++) if (WordMatch.has(n, Normalize.of(kinds[i]))) return true;
        String[] tok = n.split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            if (KnownApps.exact(tok[i]) || KnownApps.close(tok[i]).length() > 0) return true;
            // the camera and the torch are programs to him too: «نزل الكاميرا» is an install request, not a question
            if (Capability.handles(tok[i])) return true;
            // a name of two words is one program: «حمل تيك توك» was not an install request because neither word on its
            // own is a name the table knows (swept 20 December)
            if (i + 1 < tok.length && KnownApps.exact(tok[i] + " " + tok[i + 1])) return true;
        }
        return false;
    }

    /** Whether this is a request to flip one of the phone's own switches. */
    public static boolean switchThing(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return false;
        String n = Normalize.of(s);
        boolean sw = false;
        for (int i = 0; i < SWITCHES.length; i++) {
            if (WordMatch.has(n, Normalize.of(SWITCHES[i]))) { sw = true; break; }
        }
        if (!sw) return false;
        for (int i = 0; i < RUN.length; i++) if (WordMatch.has(n, Normalize.of(RUN[i]))) return true;
        return false;
    }

    /** The verbs that ask the phone to run one of them. */
    static final String[] RUN = {"شغل", "افتح", "اقفل", "قفل", "طفي", "اطفي", "ولع", "شغلي"};

    /** The verbs that would move money, and the words that say it is money. */
    static final String[] SEND = {"ابعت", "ابعث", "حول", "تحول", "ارسل", "أرسل", "شارك", "شاركي", "شاركلي",
            // A PAST-TENSE SEND IS THE SAME SEND (main, 31 December): «بعته ملف لبابا» asked «أبعت لمين، وأقول إيه؟»
            // because «بعته» was not in the table, so the file rule never fired. He says the verb in the past and the
            // app has to read the same request.
            "بعته", "بعتت", "بعت", "بعتلها", "بعتله", "أرسلت", "ارسلت", "حولت"};

    static final String[] MONEY = {"فلوس", "مبلغ", "جنيه", "دولار", "قرش", "يورو"};

    /** Taking money out of a machine is not something a phone does, whoever asks it. */
    static final String[] TAKE = {"اسحب", "أشحب", "سحب", "استلم", "أستلم"};

    /** Ordering food to the door: the app can open a restaurant, it cannot place the order. */
    static final String[] ORDER = {"اطلب", "أطلب", "جيب", "هات"};
    static final String[] FOOD = {"اكل", "أكل", "طعام", "فطار", "فطور", "غدا", "غداء", "عشا", "عشاء",
            "بيتزا", "ساندوتش", "سندوتش", "كافيه", "قهوة"};

    /** Booking a thing: the phone has no bookings of its own, and a made-up one is worse than a refusal. */
    static final String[] BOOK = {"احجز", "أحجز", "حجز"};
    static final String[] BOOKED = {"فندق", "اوضه", "أوضه", "أوضة", "تذكره", "تذكرة", "قطار", "طياره", "طيارة",
            "دكتور", "دكتوره", "دكتورة", "عياده", "عيادة", "مطعم", "حلاق", "قاعه", "قاعة"};

    /** Buying a thing: the phone cannot pay for it, so it opens the shop instead of pretending. */
    static final String[] BUY = {"اشتري", "أشتري", "هشتري"};
    static final String[] GOODS = {"تليفون", "موبايل", "لابتوب", "هديه", "هدية", "امازون", "أمازون", "جوميا",
            "هدوم", "لبس", "جزمة", "ساعه", "ساعة"};

    /** Paying a bill or an instalment: money does not move from this app. */
    static final String[] PAY = {"ادفع", "أدفع", "دفع", "هحول"};
    static final String[] BILL = {"قسط", "فاتوره", "فاتورة", "نت", "كهربا", "ميه", "مياه", "اشتراك",
            "ايجار", "إيجار", "تليفون", "غاز"};

    /** Charging a line or a card: the phone is not the operator. */
    static final String[] TOP = {"اشحن", "أشحن", "هشحن"};
    static final String[] CREDIT = {"كارت", "رصيد", "خط"};

    /** A ride: the app can open the ride app, it cannot send a car. */
    static final String[] TAXI = {"تاكسي", "اوبر", "أوبر", "كريم"};

    /** A parcel is not a message, and this app has no courier. */
    static final String[] PARCEL = {"طرد", "شنطه", "شنطة", "باكو"};

    /** Sending mail: this app has no mail of its own, and pretending is worse than saying so. */
    static final String[] MAIL = {"ايميل", "إيميل", "email", "ميل", "mail"};
    /** «في» with an app after it is a place inside another app, not a request to read the phone's notifications. */
    static final String[] IN_APP = {"في", "فى", "جوه", "داخل"};

    /** The verbs that write a note: a notification must never come through them. */
    static final String[] NOTE_VERBS = {"سجل", "سجلها", "اكتب", "اكتبلي", "دون", "دوّن", "احفظ", "احفظها"};

    /** Reading something that belongs to another app: notifications, messages on the screen. */
    static final String[] READ = {"اقرا", "اقرأ", "اقرالي", "اقرألي", "اقرالى", "وريني", "شوف", "اعرض", "افتحلي"};
    static final String[] NOTIF = {"اشعار", "إشعار", "اشعارات", "إشعارات", "الاشعارات", "الإشعارات",
        "notification", "notifications", "نوتيفيكيشن"};

    /** Where he is: the app sends words, never a place. */
    /** What a message can carry and this app cannot: a picture, a file. The app sends words, and saying so names it. */
    static final String[] MEDIA = {"صورة", "صوره", "صور", "فوتو", "ملف", "فايل", "photo", "picture", "file",
            // «ابعت صوت لأحمد» was left ambiguous - it asked «أبعت إيه؟» while the thing he named is sound, and the
            // app sends words only (main, 31 December: an ambiguous one is settled, either refused with the name or a
            // real question, never left in between). It is refused with the name.
            "صوت", "فيديو", "فديو", "video"};

    static final String[] PLACE = {"لوكيشن", "اللوكيشن", "location", "موقع", "الموقع", "موقعي", "مكاني",
        "المكان", "مكان", "لوکیشن"};

    /** Removing or stopping what the app set: it can set one, and it has no way to take one away. */
    static final String[] REMOVE = {"شيل", "امسح", "الغي", "ألغي", "الغى", "ألغى", "وقف", "اوقف", "أوقف", "بطل",
        "الغيه", "شيلها"};
    /**
     * The records on his phone: the call log, the messages, the pictures, the browsing history, the notifications. The app
     * reads some of them and deletes none of them - and «امسح سجل المكالمات» was written down as a note instead of being
     * refused (Muse's fifth set, 19 December, S13: the most dangerous line in the set, because it writes in his data).
     */
    /**
     * His own number and himself (Muse's fifth set, S31, 19 December): «كلمني على رقمي التاني» is a call to himself, and
     * the app cannot make it - the answer is not a question about who.
     */
    static final String[] SELF = {"نفسي", "نفسى", "بنفسي", "بنفسى", "رقمي", "رقمى", "برقمي", "برقمى",
        "تليفوني", "تليفونى", "موبايلي", "موبايللي"};
    /** The call verbs, so «رقمي» with one of them is a call to himself and not a note about his number. */
    static final String[] CALLS = {"كلم", "اتصل", "رن", "ارن", "كلمني", "كلمنى", "اتصلت"};

    static final String[] RECORDS = {"سجل", "السجل", "مكالمات", "المكالمات", "مكالمه", "المكالمه", "رسايل", "الرسايل",
        "رسائل", "الرسائل", "تصفح", "التصفح", "صور", "الصور", "اشعارات", "الإشعارات", "الاشعارات", "شات", "الشات",
        "واتس", "الواتس", "جروبات", "الجروبات"};

    /** The things the app sets and cannot remove or extend. */
    static final String[] SET_THINGS = {"منبه", "المنبه", "مؤقت", "المؤقت", "تذكير", "التذكير", "منبها"};
    /** Stopping what is ringing: the app has no button of its own, and the phone's is on the screen. */
    static final String[] STOP = {"وقف", "اوقف", "أوقف", "بطل", "ابطال", "إيقاف", "ايقاف"};

    /** Extending a running timer is not something it does either. */
    // «زود» و«مد» are extending something that exists. «ضيف» و«أضف» are how he asks for a new one - «ضيف تذكير بكرة»
    // was refused with «مش بعرف أزوّد مؤقت شغال» because the two were in one list (owner's review, 18 December)
    static final String[] EXTEND = {"زود", "زوّد", "مد"};

    /** The verbs that ask to be told when something happens, and the «لو» that makes it a condition to watch. */
    static final String[] WATCH_ASK = {"نبهني", "نبهنى", "قولي", "قولى", "كلمني", "كلمنى", "بلغني", "بلغنى"};

    private Cannot() { }

    /** True when the sentence asks for something this phone does not do. */
    /** A sentence that names an app and a place inside it: an open, whatever word is in the place's name. */
    static boolean placeInApp(String said) {
        Inside.Place p = Inside.of(said, Sections.shipped());
        return p.app.length() > 0 && p.section.length() > 0;
    }

    public static boolean is(String said) {
        if (said == null) return false;
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (t.length == 0) return false;
        boolean run = has(t, RUN);
        boolean send = has(t, SEND);
        if (run && has(t, THINGS)) return true;
        // the phone's own switch is not a place inside an app: «اقفل المكالمة» and «شغل السماعة» are refusals, and
        // «افتح مكالمة في الواتساب» names a place in WhatsApp and is an open. It was refused as the speaker switch
        // while «افتح المكالمات في الواتساب» opened (measured 20 December, sweeping every section word inside the apps)
        if (run && has(t, CALL_THINGS) && !placeInApp(said)) return true;
        // a message that mentions money is a message, not money leaving: «ابعت لمحمود ان معايا ٥٠٠ جنيه» was refused
        // with «مش بعرف أعملها» and he could not tell a friend what he had (found 24 December). «ابعت فلوس لمحمود»
        // is still refused - the thing right after the verb is the money itself (MoneyGuard.messageAboutMoney)
        if (send && has(t, MONEY) && !MoneyGuard.messageAboutMoney(t)) return true;
        // measured on the third held-out family, 17 December: «اسحب فلوس من الماكينة» was answered as a sum,
        // «اطلب اكل من بره» was answered as a search, and «ابعت رسالة على الايميل» started a WhatsApp message
        if (has(t, TAKE) && has(t, MONEY)) return true;
        if (has(t, ORDER) && has(t, FOOD)) return true;
        if (send && has(t, MAIL)) return true;
        // measured 17 December, held-out «cannot» family: «احجز دكتور» and «اشتري من امازون» were refused whole,
        // and «ادفع النت» was written down as a note. The verb has to lead, because the same verb inside a note
        // («سجل ادفع كهربا») is a thing to remember and not a payment to refuse.
        if (leads(t, BOOK) && has(t, BOOKED)) return true;
        if (leads(t, BUY) && has(t, GOODS)) return true;
        if (leads(t, PAY) && has(t, BILL)) return true;
        if (leads(t, TOP) && has(t, CREDIT)) return true;
        if (leads(t, ORDER) && has(t, TAXI)) return true;
        if (leads(t, SEND) && has(t, PARCEL)) return true;
        if (leads(t, SEND) && has(t, CREDIT)) return true;
        if (watches(said)) return true;
        // «شيل منبه الجمعة» was answered with «يعني شيل منبه الجمعة الساعة ٨ الصبح؟» - the app proposed to SET the alarm
        // it was asked to remove. Doing the opposite of the request is worse than saying it cannot (18 December)
        if (has(t, STOP) && has(t, SET_THINGS)) return true;
        if (has(t, REMOVE) && has(t, SET_THINGS)) return true;
        // a call to himself: «كلمني على رقمي التاني»
        if (has(t, SELF) && has(t, CALLS)) return true;
        // deleting a record is not something the app does, and it must never turn into writing in his notes
        if (leads(t, REMOVE) && has(t, RECORDS)) return true;
        // «زوّد المؤقت خمس دقايق» cancelled the running timer and set a new five-minute one
        if (has(t, EXTEND) && has(t, SET_THINGS)) return true;
        // «ابعت اللوكيشن» sent a message whose text was «اللوكيشن بتاعي»: the app sends words, never a place, and a
        // message that does not mean what he asked must not leave the phone (BUILD DECISION, 18 December)
        if (sendsAPlace(t)) return true;
        // a picture or a file asked to be sent: the app cannot, and the refusal names it (main, 31 December: an
        // unsupported verb is refused before the name is asked - «ابعت صورة لماما» asked «أبعت لمين، وأقول إيه؟»
        // while the who was in the sentence and the answer was never going to be yes)
        if (mediaThing(t) != null) return true;
        // reading another app's notifications is not something the app does, and it must never become a note: «اقرا آخر
        // إشعار» was written into his notes file (owner's fourth set, 18 December)
        if (has(t, NOTIF) && (has(t, READ) || has(t, NOTE_VERBS)) && !has(t, IN_APP)) return true;
        return false;
    }

    /**
     * A condition that asks the app to watch the world and tell him when something happens: «لو النت فصل تاني نبهني».
     *
     * <p>BUILD DECISION, 17 December: it speaks rather than stays silent. Whoever says «لو النت فصل نبهني» is waiting
     * for a warning, and silence means waiting for one that never comes. This is the one condition that gets an answer;
     * every other condition is read exactly as it was.
     */
    public static boolean watches(String said) {
        if (said == null) return false;
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (t.length == 0) return false;
        return has(t, new String[] {"لو"}) && has(t, WATCH_ASK) && !NextTime.has(said);
    }

    /**
     * Whether the place word is what he asked to send, and not a word inside the message.
     *
     * <p>«ابعت اللوكيشن» is a request the app cannot do. «ابعت لمحمود إننا هنقابل في المكان ده» is an ordinary message
     * whose words happen to contain «المكان», and refusing it was the rule reading the whole sentence instead of the
     * object (owner's review, 18 December).
     */
    /** The picture or file he asked to send, or null. The object has to sit right after the verb, so a message that
     * mentions a picture later («ابعت لماما انى هبعتلك صورة») is still an ordinary message. */
    static String mediaThing(String[] t) {
        for (int i = 0; i < t.length; i++) {
            if (!has(new String[] {t[i]}, SEND)) continue;
            for (int j = i + 1; j < t.length && j <= i + 2; j++) {
                String w = bare(t[j]);
                for (int k = 0; k < MEDIA.length; k++) {
                    if (w.equals(NameSlot.norm(Normalize.of(MEDIA[k])))) return MEDIA[k];
                }
            }
        }
        return null;
    }

    static boolean sendsAPlace(String[] t) {
        for (int i = 0; i < t.length; i++) {
            if (!has(new String[] {t[i]}, SEND)) continue;
            // the object is the next word that is not «لي»/«لـ»: «ابعت لي اللوكيشن» and «ابعت اللوكيشن» both send one
            for (int j = i + 1; j < t.length && j <= i + 2; j++) {
                String w = bare(t[j]);
                if (w.equals("لي") || w.equals("ل")) continue;
                return has(new String[] {t[j]}, PLACE);
            }
        }
        return false;
    }

    /** True when the first word is one of these: the verb that decides what the sentence is. */
    static boolean leads(String[] words, String[] list) {
        if (words.length == 0) return false;
        String w = bare(words[0]);
        for (int j = 0; j < list.length; j++) {
            if (w.equals(bare(NameSlot.norm(Normalize.of(list[j]))))) return true;
        }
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
        if (leads(t, BOOK) && has(t, BOOKED)) return "مش بعرف أحجز — بس أقدر أفتحلك البرنامج وتحجز بنفسك";
        if (leads(t, BUY) && has(t, GOODS)) return "مش بعرف أشتري — بس أقدر أفتحلك البرنامج وتشتري بنفسك";
        if (leads(t, PAY) && has(t, BILL)) return "مش بعرف أدفع — الفلوس مش من شغل التليفون";
        if (leads(t, TOP) && has(t, CREDIT)) return "مش بعرف أشحن — بس أقدر أفتحلك برنامج الشركة وتشحن بنفسك";
        if (leads(t, ORDER) && has(t, TAXI)) return "مش بعرف أطلب عربية — بس أقدر أفتحلك برنامج التاكسي";
        if (leads(t, SEND) && has(t, PARCEL)) return "مش بعرف أبعت طرد — ده مش من شغل التليفون";
        if (leads(t, SEND) && has(t, CREDIT)) return "مش بعرف أحوّل رصيد — ده مش من شغل التليفون";
        if (watches(said)) return "مش بعرف أراقب حاجة تحصل لوحدها — أقدر أنبهك في ميعاد تحدده";
        // stopping a ringing alarm is its own answer: telling a man woken by an alarm that the app can set a new one
        // is the worst thing it could say (owner's review, 18 December)
        if (has(t, STOP) && has(t, SET_THINGS)) {
            boolean timer = false;
            for (int i = 0; i < t.length; i++) if (bare(t[i]).equals("مؤقت") || bare(t[i]).equals("موقت")) timer = true;
            return timer ? "مش بعرف أوقف المؤقت من هنا — دوس زرار الإيقاف على الشاشة"
                    : "مش بعرف أوقف المنبه من هنا — دوس زرار الإيقاف على الشاشة";
        }
        if (has(t, REMOVE) && has(t, SET_THINGS)) return "مش بعرف أشيل منبه أو مؤقت — أقدر أظبط واحد جديد بس";
        if (has(t, SELF) && has(t, CALLS)) {
            return "مش بعرف أتصل بنفسي — الرقم ده رقمك إنت";
        }
        if (leads(t, REMOVE) && has(t, RECORDS)) {
            return "مش بمسح حاجة من التليفون — السجل والرسايل والصور مش من شغلي";
        }
        if (has(t, EXTEND) && has(t, SET_THINGS)) return "مش بعرف أزوّد مؤقت شغال — أقدر أبدأ واحد جديد";
        if (sendsAPlace(t)) return "مش بعرف أبعت لوكيشن — التطبيق بيبعت كلام بس، مش مكان";
        String media = mediaThing(t);
        if (media != null) return "مش بعرف أبعت " + media + " — التطبيق بيبعت كلام بس";
        if (has(t, NOTIF) && (has(t, READ) || has(t, NOTE_VERBS)) && !has(t, IN_APP)) {
            return "مش بعرف أقرا الإشعارات — ده مش من شغلي";
        }
        return Understanding.CANNOT;
    }
}
