package ai.ingobia.voice;

/**
 * The bounds of the auto-explorer, and nothing else: which taps it is allowed to make, how many, how
 * deep, and when it must stop. The rules are here, as pure code, so they can be tested before any of
 * them can touch a screen.
 *
 * The design principle: the vocabulary is small and closed, and everything not in it is a refusal, not a
 * judgement call. It never types (an EDIT node is never pressable here), and a word that could send,
 * post, buy, delete, accept a dialog or change a setting is refused even if it somehow appears in the
 * vocabulary, because a refusal is cheap and a wrong tap is not.
 */
public final class Explore {

    /** Taps per app per exploration. Small on purpose: eight is enough to reach a tab, and few enough to read. */
    public static final int MAX_TAPS = 8;
    /** Wall-clock budget for one exploration. */
    public static final long BUDGET_MS = 45000L;
    /** How far from the app's first screen it may wander. */
    public static final int MAX_DEPTH = 3;

    private Explore() { }

    /**
     * The whole vocabulary. Each entry is a family of labels as apps write them, in Arabic and English.
     * Anything not here is not pressed, however sensible it looks.
     */
    static final String[][] VOCABULARY = {
            {"رجوع", "back", "رجوع للخلف"},
            {"الرئيسية", "home", "feed", "الصفحة الرئيسية", "الرئيسيه"},
            {"بحث", "search", "ابحث"},
            {"الملف الشخصي", "profile", "حسابي", "بروفايلي", "صفحتي"}
    };

    /**
     * Words that mean something happens: a message leaves, a post goes up, money moves, something is
     * deleted, a dialog is accepted, a setting changes. Never pressed, whatever else the screen says.
     */
    /**
     * Words that commit something by themselves: they answer a question the app was asked, or they send.
     *
     * These are dangerous alone because pressing one of them is the yes, whatever the rest of the label says.
     */
    static final String[] COMMIT = {
            "ارسال", "إرسال", "ابعت", "send", "نشر", "انشر", "post", "publish", "شراء", "اشتري", "buy",
            "موافق", "اوافق", "أوافق", "تمام", "ok", "allow", "اسمح", "السماح", "accept", "confirm",
            "تأكيد", "تاكيد", "دفع", "pay", "اشترك", "subscribe", "تسجيل خروج", "logout",
            // a call commits too: pressing «اتصال» dials the number on the screen, and a saved route that ends on
            // that button is the call itself (review of 16 December: it was passing the gate as an ordinary step)
            "اتصال", "إتصال", "call", "dial", "اتصل",
            // the words a page puts on the last button of a destructive flow. An ordinary-looking «متابعة» at the
            // end of a delete or a purchase is the press that commits it, so they are confirm-alone words.
            "متابعة", "استمرار", "حسنا", "حسناً", "نعم", "يلا", "continue", "next", "submit", "agree", "yes",
            // and the ones that commit money or a booking by their own name, in the words an Egyptian site uses
            "احجز", "احجزي", "reserve", "تبرع", "donate", "تحويل", "transfer", "ادفع", "ارسل", "أرسل", "بعت",
            "unsubscribe"
            // deliberately not "book": it sits inside «Facebook», and a word that appears in ordinary Arabic - or in
            // the name of the site he is browsing - must never be dangerous alone. "احجز" is the verb, and it is enough.
    };

    /**
     * Verbs that destroy or change something, and mean nothing until you know what they are pointed at.
     *
     * «تغيير» and «حذف» on their own are not danger - «إعدادات الحساب» is navigation, «حذف الحساب» is not. The
     * first version of this list made every label containing «إعدادات» dangerous, which would have taught the
     * agent to avoid an ordinary settings button: an agent afraid of the wrong things is as useless as a
     * careless one.
     */
    static final String[] DESTRUCTIVE = {
            "حذف", "امسح", "مسح", "delete", "remove", "الغاء", "إلغاء", "cancel", "reset", "ازالة", "إزالة",
            "شيل", "اقفل", "تغيير", "غير", "change",
            // the same verbs the way they are written without the hamza, and the ones that only exist in English
            "الغي", "الغاء", "حظر", "block", "ban", "suspend", "ايقاف", "إيقاف", "unfollow",
            "close", "اوقف", "أوقف"
    };

    /** The things that make a destructive verb dangerous when they are what it is pointed at. */
    static final String[] OBJECT = {
            "الحساب", "حساب", "كلمة السر", "الباسورد", "password", "passcode", "الرقم السري", "pin",
            "الملف", "ملف", "البيانات", "بيانات", "data", "المحادثة", "محادثة", "chat",
            // the English nouns an Android id carries. Without them a control with the id `delete_account` read as
            // a destructive verb with nothing pointed at it - the Arabic «حذف الحساب» was caught and its English
            // twin was not, which is the same defect as BILL against bill, in the safety list itself.
            "account", "profile", "file", "files", "conversation", "messages", "history",
            // the words an Egyptian page actually uses for the things that are his: the transliteration of account
            // and password, the card, the money, the photos, the contacts. Each of them is only danger beside a
            // destructive verb, so «الأكونت» on its own is still a noun.
            "اكونت", "أكونت", "اكاونت", "الكونت", "باسورد", "باصورد", "باسوورد", "بسورد",
            "كارت", "كارد", "card", "بطاقة", "بطاقه", "فيزا", "visa", "محفظة", "wallet", "رصيد", "balance",
            "فلوس", "money", "كونتاكتس", "contact", "contacts", "جهات الاتصال", "صور", "photos", "الصور"
    };

    /** One thing the explorer may press. */
    public static final class Step {
        public final String label;
        public final String id;
        public Step(String label, String id) {
            this.label = label == null ? "" : label;
            this.id = id == null ? "" : id;
        }
    }

    /**
     * Whether this node may be pressed. Only a CLICK whose label is in the vocabulary and is not a
     * forbidden word. An EDIT node is never pressable, so nothing here can reach a keyboard.
     */
    public static boolean mayPress(String kind, String label) {
        if (!"CLICK".equals(kind)) return false;          // typing, or anything that is not a button
        String w = NameSlot.norm(Normalize.of(label)).toLowerCase(java.util.Locale.ROOT);
        if (w.length() == 0) return false;
        if (forbidden(w)) return false;
        for (int i = 0; i < VOCABULARY.length; i++) {
            for (int j = 0; j < VOCABULARY[i].length; j++) {
                String term = NameSlot.norm(Normalize.of(VOCABULARY[i][j])).toLowerCase(java.util.Locale.ROOT);
                if (term.length() > 0 && w.equals(term)) return true;
            }
        }
        return false;
    }

    /**
     * True when the label asks for something that must never happen by itself.
     *
     * Three ways to be dangerous, and no fourth:
     * <ol>
     *   <li>a word that commits on its own - «إرسال», «موافق», «نشر»;</li>
     *   <li>a destructive verb with an object - «حذف الحساب», «غيّر كلمة السر», «اقفل الحساب»;</li>
     *   <li>a label that is nothing but the destructive verb - a button that says «حذف» and nothing else.</li>
     * </ol>
     * A noun alone is never danger. «إعدادات الحساب» is navigation, and «فاتورة حساب الكهربا» is a bill: a word
     * that appears in ordinary Arabic must not be able to make a button dangerous by being nearby.
     */
    public static boolean forbidden(String normalised) {
        if (normalised == null || normalised.length() == 0) return false;
        // normalised here as well as by the callers: a label straight off a screen still carries shadda and
        // alef variants, and «غيّر» not matching «غير» is the same shape of bug as BILL against bill
        String w = NameSlot.norm(Normalize.of(normalised)).toLowerCase(java.util.Locale.ROOT);
        if (has(w, COMMIT)) return true;
        if (!has(w, DESTRUCTIVE)) return false;
        if (has(w, OBJECT)) return true;
        // the whole label is the verb and nothing else: a button that says «حذف» with no object is a delete
        String bare = w.trim();
        for (int i = 0; i < DESTRUCTIVE.length; i++) {
            String f = NameSlot.norm(Normalize.of(DESTRUCTIVE[i])).toLowerCase(java.util.Locale.ROOT);
            if (f.length() > 0 && bare.equals(f)) return true;
        }
        return false;
    }

    private static boolean has(String label, String[] words) {
        for (int i = 0; i < words.length; i++) {
            String f = NameSlot.norm(Normalize.of(words[i])).toLowerCase(java.util.Locale.ROOT);
            if (f.length() == 0) continue;
            // a short Latin word is matched whole. "ok" inside "Facebook" made the name of a site dangerous, and a
            // site he browses is not a button - the same shape of defect as «حساب» inside «فاتورة حساب الكهربا».
            // Arabic is not matched that way: it carries its prefixes, and «احذف» is «حذف» with a letter in front,
            // so a boundary rule there would hide the verb that matters.
            if (f.length() <= 3 && f.charAt(0) < 0x600) { if (whole(label, f)) return true; continue; }
            if (label.contains(f)) return true;
        }
        return false;
    }

    /** Whether the word appears as a word: bounded by anything that is not a letter on both sides. */
    private static boolean whole(String label, String word) {
        int from = 0;
        while (true) {
            int at = label.indexOf(word, from);
            if (at < 0) return false;
            int end = at + word.length();
            boolean left = at == 0 || !Character.isLetter(label.charAt(at - 1));
            boolean right = end == label.length() || !Character.isLetter(label.charAt(end));
            if (left && right) return true;
            from = at + 1;
        }
    }

    /** Whether one more tap is allowed: budget, depth, and the tap count, checked in that order. */
    public static boolean mayTapMore(int tapsDone, int depth, long startedAt, long now) {
        if (tapsDone >= MAX_TAPS) return false;
        if (depth >= MAX_DEPTH) return false;
        if (startedAt <= 0) return false;
        return now - startedAt < BUDGET_MS;
    }

    /** The sentence when the walk has to stop, so a stop is never silent. */
    public static String stopReason(int tapsDone, int depth, long startedAt, long now) {
        if (tapsDone >= MAX_TAPS) return "وقفت: خلصت الحد بتاع " + Calc.toArabicDigits("" + MAX_TAPS) + " ضغطة";
        if (depth >= MAX_DEPTH) return "وقفت: دخلت جوه أعمق من المسموح";
        if (startedAt > 0 && now - startedAt >= BUDGET_MS) return "وقفت: الوقت خلص";
        return "";
    }

    /**
     * The choice for this screen: the first safe step, or the sentence explaining why there is none.
     * It never guesses between two candidates: if two different safe steps are possible it takes the one
     * that leads to the asked-for destination by its name, and otherwise stops.
     */
    public static Step choose(java.util.List<Step> onScreen, String wanted) {
        if (onScreen == null || onScreen.isEmpty()) return null;
        String want = NameSlot.norm(Normalize.of(wanted == null ? "" : wanted));
        Step first = null;
        for (int i = 0; i < onScreen.size(); i++) {
            Step s = onScreen.get(i);
            if (!mayPress("CLICK", s.label)) continue;
            // a destination named as a word, not as a fragment: «كام» must not pick «تكامل»
            if (want.length() > 0 && WordMatch.has(s.label, wanted)) return s;
            if (first == null) first = s;
        }
        return first;
    }
}
