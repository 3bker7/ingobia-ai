package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns an Egyptian-Arabic transcript into one command.
 * Deliberately grammar-first: no model, no network, just folding + word lists + a few rules.
 */
public final class CommandParser {

    /**
     * The names of the apps on this phone, set once at startup by {@link Apps}. A bare app name is how a person
     * asks for an app: «يوتيوب» with no verb in front of it is a request to open it, and it was the one command
     * the rules missed out of the 172 the app teaches (row 32). Empty until something sets it, and an empty
     * table answers nothing rather than guessing.
     */
    private static AppNames NAMES = AppNames.empty();

    public static void setAppNames(AppNames names) {
        NAMES = names == null ? AppNames.empty() : names;
    }

    // «أكلم» is how he says «كلم»: «عايز أكلم طارق» was not parsed at all while «كلم طارق» was (measured 19 December)
    private static final String[] CALL_WORDS = {"اتصل", "اتصلي", "اتصال", "كلم", "كلمي", "رن", "رني", "ترن", "ترني", "اترن", "كلمه", "اتصلو", "رنو",
            "اكلم", "أكلم", "اكلمه", "أكلمه", "اكلمها", "أكلمها", "اكلمهم", "أكلمهم", "نتكلم",
            "call", "dial", "ring", "phone"};
    // «شغللي» is how he asks for something to be played or opened, and it was not a verb at all: the sentence
    // fell through to the model, which read it as a search and went looking for «القرآن» inside an app instead
    // of opening it.
    private static final String[] OPEN_WORDS = {"افتح", "فتح", "شغل", "شغلي", "شغللي", "شغللى",
            "open", "launch", "start", "run"};
    /** The show-me verbs: an open only with an app the shipped table knows behind them (decision 162). */
    private static final String[] SHOW_WORDS = {"وريني", "وريهم", "وريه"};
    private static final String[] CONNECTORS = {"علي", "لي", "ل", "ب", "با", "مع", "ع", "في", "الي", "رقم", "لو", "بالرقم", "الرقم", "للرقم",
            "to", "the", "a", "an", "on", "for", "please"};
    // «الحالة» with the article is how he actually says it, and an exact match on «حاله» alone missed it: the
    // sentence fell through to the generic path, opened WhatsApp and stopped on the status screen (16 December)
    private static final String[] STATUS_WORDS = {"حاله", "الحاله", "حالتي", "الحالتي", "ستوري", "الستوري",
            "ستاتس", "الستاتس", "ستاتوس", "الستاتوس", "ستات", "الستات", "status", "story"};
    private static final String[] WA_WORDS = {"واتس", "واتساب", "وتساب", "الواتس", "الواتساب", "whatsapp", "whats", "wa"};
    private static final String[] PUBLISH_WORDS = {"انشر", "انزل", "نشر", "حط", "ارفع", "post", "publish", "upload"};
    // «أقول» is how he says «قول»: «عايز أقول لطارق اني جاي» was not parsed at all (measured 19 December)
    private static final String[] MSG_TRIGGERS = {"رساله", "مسج", "ابعت", "بعت",
            // «بعتّه لسارة إنّي مش هاجي» is how a send is said fast: the pronoun at the end of the verb is the thing
            // being sent, not the person it went to. Read as past tense it was UNKNOWN, and thirteen rows of the set
            // nobody here wrote came back CANNOT or ASK (23 December). The app still shows the plan screen that names
            // the person and the words before WhatsApp opens, so a sentence he meant in the past is a screen he can
            // refuse, not a message that leaves.
            "بعته", "بعتهم", "بعتلها",
            "بلغ", "قول", "send", "message", "tell", "text",
            "اقول", "أقول", "اقوله", "أقوله", "اقولها", "أقولها", "اقولهم", "أقولهم",
            // owner, 19 December: «بكرة» after the message's boundary word (إن / قوله / أقول / تقول / بلغه / خبره)
            // is what the message says, not when it goes - so «تقول» is a message verb like «أقول»
            "تقول", "تقوله", "تقولها", "تقولهم", "تقولي"};

    /**
     * The names of the parts of an app, which are actions and never message bodies. «ابعت لفلان ستوري» used to
     * come out as a message to فلان whose text was the word «ستوري»: the app sending him a message that says
     * "story" instead of posting one (row 16). A part is what gets done, not what gets said.
     */
    private static final String[] PART_NAMES = {"ستوري", "ستورى", "ستوري", "ستاتس", "ستاتوس", "حاله", "حالة",
            "status", "story"};
    // «إني» was missing, and it is the word he actually uses: «ابعت لعبد الرحمن إني وصلت» cut the name at its first
    // word - the message went to a contact called «عبد» and the rest of the name became the message (measured
    // 20 December, sweeping every name with one letter slipped: 25 of 298 rows, all the two-word name)
    private static final String[] BODY_MARKERS = {"يقول", "بتقول", "نصها", "فيها", "مكتوب", "انه", "ان", "بتاع", "عن",
            "اني", "إني", "انى", "إنّي", "اني", "saying", "say", "that", "telling", "with", "text"};
    private static final String[] SKIP_IN_STATUS = {"في", "علي", "بتاع", "جديده", "الجديده", "ع", "ال", "الجديد",
            "on", "to", "for", "in", "the", "a"};

    private static final class T {
        String w;
        int s, e;
    }

    private static List<T> tokens(String s) {
        List<T> out = new ArrayList<T>();
        int i = 0;
        while (i < s.length()) {
            while (i < s.length() && s.charAt(i) == ' ') i++;
            int st = i;
            while (i < s.length() && s.charAt(i) != ' ') i++;
            if (i > st) {
                T t = new T();
                t.w = s.substring(st, i);
                t.s = st;
                t.e = i;
                out.add(t);
            }
        }
        return out;
    }

    private static boolean eq(String w, String... set) {
        for (String x : set) {
            if (w.equals(x)) return true;
            // tolerate the Arabic conjunction "و" / "ف" glued to the front of a word
            if (w.length() > 3 && (w.charAt(0) == 'و' || w.charAt(0) == 'ف') && w.substring(1).equals(x)) return true;
            // and the definite article: «الحالة» is «حالة» with «ال» in front, and the same is true of every list
            // here. Word identity is kept - it is a whole word on both sides, never a substring.
            if (w.length() > x.length() && w.startsWith("ال") && w.substring(2).equals(x)) return true;
        }
        return false;
    }

    /** Whether any word of the sentence names a part of an app. */
    static boolean partNameIn(List<T> ts) {
        for (int i = 0; i < ts.size(); i++) {
            if (isPartName(ts.get(i).w)) return true;
        }
        return false;
    }

    static boolean isPartName(String w) {
        if (w == null) return false;
        String t = ArabicText.normText(w).trim();
        for (int i = 0; i < PART_NAMES.length; i++) {
            if (t.equals(ArabicText.normText(PART_NAMES[i]).trim())) return true;
        }
        return false;
    }

    private static boolean isWa(String w) { return eq(w, WA_WORDS); }

    private static boolean isConnector(String w) { return eq(w, CONNECTORS); }

    /** True when a reminder or alarm verb comes before the call verb: the reminder is the request, the call is its subject. */
    private static boolean reminderBefore(String raw) {
        if (raw == null) return false;
        String n = NameSlot.norm(Normalize.of(raw)).trim();
        String[] words = {"ذكرني", "ذكرنى", "فكرني", "فكرنى", "نبهني", "نبهنى", "صحيني", "صحينى", "ذكرنى"};
        for (String r : words) {
            String rn = NameSlot.norm(Normalize.of(r));
            if (n.startsWith(rn + " ") || n.startsWith("و" + rn + " ") || n.startsWith("ه" + rn + " ")) return true;
        }
        return false;
    }

    /**
     * Whether the word at this place sits inside an app name the phone ships.
     *
     * <p>«جهات الاتصال» holds the call word «الاتصال» and «كلم» sits inside no app, so the test is the name, not the
     * word: the app's own name is read as one thing before any verb is looked for inside it.
     */
    static boolean inAppName(String raw, List<T> ts, int i) {
        if (raw == null || ts == null) return false;
        Inside.Place p = Inside.of(raw, Sections.shipped());
        if (p.app.length() == 0) return false;
        String[] a = p.app.split("\\s+");
        for (int s = 0; s + a.length <= ts.size(); s++) {
            boolean all = true;
            for (int k = 0; k < a.length && all; k++) {
                if (!a[k].equals(NameSlot.norm(Normalize.of(ts.get(s + k).w)))) all = false;
            }
            if (all) return i >= s && i < s + a.length;
        }
        return false;
    }

    private static int find(List<T> ts, int from, String... words) {
        for (int i = Math.max(0, from); i < ts.size(); i++) {
            if (eq(ts.get(i).w, words)) return i;
        }
        return -1;
    }

    /**
     * The same three send verbs with the ت that makes them a request: «ممكن تبعت لطارق رسالة».
     *
     * <p>«تبعت» is not a fourth verb, it is «ابعت» said after «ممكن» or «عايز», and the table held only the bare
     * forms - so the whole sentence fell past the message branch to the fallback question «أبعت لمين، وأقول إيه؟»
     * while the recipient was in it (measured 26 December, the seven held-out rows of this shape). The match is a
     * start, not a word, because the attached forms («تبعتها»، «تبعته») carry the thing being sent.
     */
    private static final String[] MSG_T_FORMS = {"تبعت", "تبعث", "ترسل"};

    /**
     * The trigger of a send is its verb, not the noun «رسالة» that follows it.
     *
     * <p>The table holds both, and `find` returns the first one in the sentence: «ممكن تبعت لطارق رسالة» matched the
     * noun at the end, so the name search started after it and found nobody - the recipient was in the sentence and
     * the app asked «أبعت لمين، وأقول إيه؟» (measured 26 December). A verb form found earlier than the noun wins.
     */
    private static int sendTrig(List<T> ts) {
        int trig = find(ts, 0, MSG_TRIGGERS);
        int tForm = findTForm(ts);
        if (tForm >= 0 && (trig < 0 || trig > tForm)) trig = tForm;
        return trig;
    }

    private static int findTForm(List<T> ts) {
        for (int i = 0; i < ts.size(); i++) {
            String w = ts.get(i).w;
            for (int k = 0; k < MSG_T_FORMS.length; k++) if (w.startsWith(MSG_T_FORMS[k])) return i;
        }
        return -1;
    }

    public static Command parse(String raw) {
        Command c = parseOnce(raw);
        // «الـ WhatsApp»: a bare «ال» in front of a name is the article, not the name - the app asked «تكلم مين؟» for
        // «كلم ال WhatsApp» (owner's blind set, 18 December)
        // «على الموبايل» / «على التليفون» is how he says where to call, not part of the name: «كلم الدكتور على الموبايل»
        // rang with the whole phrase as the name (owner's measurement, 18 December)
        if (c != null && (c.type == Command.CALL || c.type == Command.DIAL) && c.target != null) {
            String t = c.target.trim();
            String[] tail = {" على الموبايل", " على الموبايل؟", " على التليفون", " على التلفون", " على الأرضي",
                " على الواتس", " على الواتساب", " بالموبايل", " على الموبيل",
                // a word for when is not part of the name: «اكلم طارق حالا» looked for a contact called «طارق حالا»
                " حالا", " دلوقتي", " بسرعة", " بكرة", " بكره", " النهارده", " النهاردة"};
            for (int k = 0; k < tail.length; k++) {
                if (t.endsWith(tail[k])) { t = t.substring(0, t.length() - tail[k].length()).trim(); break; }
            }
            c.target = t;
        }
        // the same on a message: a time phrase is not part of the name he is sending to, and the rule has to be one
        // rule for calls and messages alike (BUILD DECISION, 18 December) - the phone is what matters, not the mirror
        // a time word after the name is not part of the name, for a call as for a message: «اكلم طارق حالا» was
        // looking for a contact called «طارق حالا» (measured 19 December)
        if (c != null && (c.type == Command.WA_MESSAGE || c.type == Command.CALL) && c.target != null
                && TimeInName.has(c.target)) {
            c.target = TimeInName.without(c.target).trim();
        }
        if (c != null && c.target != null) {
            String t = c.target.trim();
            if (t.equals("ال") || t.equals("الـ")) t = "";
            else if (t.startsWith("ال ") || t.startsWith("الـ ")) t = t.substring(t.indexOf(' ') + 1).trim();
            c.target = t;
        }
        // two names in one call is a question, not a dial: «كلم ماما ومحمود» (Muse's fifth set, S32, 19 December)
        if (c != null && c.type == Command.CALL && TwoPeople.asks(raw)) c.text = TwoPeople.ONE_AT_A_TIME;
        return c;
    }

    static Command parseOnce(String raw) {
        Command c = new Command();
        c.raw = raw == null ? "" : raw;
        ArabicText.Norm n = ArabicText.norm(raw);
        List<T> ts = tokens(n.text);
        if (ts.isEmpty()) return c;

        // taking the last thing back is read before anything else: «ارجع اللي عملته» has no verb the app acts on, and it
        // used to end as «مش فاهم» (owner's fifth list, 19 December)
        // a picture of the screen is read here too: no verb the app acts on, and it used to end as «مش فاهم»
        // «اقفل الشاشة» is the power button, said out loud; a lock setting is refused and named (BUILD DECISION,
        // 19 December)
        // a setting is not an app: «افتح الإشعارات» opens the phone's own screen (R41/R21, 19 December)
        String settingKey = Setting.of(raw);
        if (settingKey.length() > 0) {
            c.type = Command.SETTING;
            c.target = settingKey;
            return c;
        }
        // a switch he asked for on something that has no switch: refused, and the thing named in the refusal (main,
        // 31 December). Read before the app table, because «اطفي الكاميرا» is not a camera to open - it is a program
        // that cannot be switched off - and read after Setting, because a thing with a screen the phone publishes
        // opens that screen instead.
        // A SWITCH VERB IN FRONT OF A WORD WITH NO SWITCH IS A QUESTION (main, 31 December): «شغل التحديث» and «اطفي
        // حول» were answered with nothing at all. Read before the refusal table, because a refusal names a thing that
        // is not there, and these words name nothing switchable at all.
        String ambiguous = NoSwitch.ambiguous(raw);
        if (ambiguous.length() > 0) {
            c.type = Command.SAY;
            c.text = ambiguous;
            return c;
        }
        String noSwitch = NoSwitch.answer(raw);
        if (noSwitch.length() > 0) {
            c.type = Command.SAY;
            c.text = noSwitch;
            return c;
        }
        if (LockNow.asks(raw)) {
            c.type = Command.LOCK;
            // a lock setting is refused and named: the app locks the screen, it does not touch the fingerprint, the PIN
            // or the lock delay
            if (LockNow.touchesSettings(raw)) c.text = LockNow.NOT_SETTINGS;
            return c;
        }
        if (Shot.asks(raw)) {
            c.type = Command.SHOT;
            return c;
        }
        // a voice message he asks to send: the app cannot send one, and «فويس» is not the person it is going to. Read
        // here, at the source, so the app and the measure both get it (found in the blind slice, 21 December)
        if (Addressed.voiceMessage(raw)) {
            c.type = Command.SAY;
            c.text = Addressed.CANNOT_VOICE;
            return c;
        }
        // the two call-log questions (S11, S12): read before the general call reading
        String callKind = CallAsk.kind(raw);
        if (CallAsk.OUTGOING.equals(callKind)) {
            c.type = Command.LAST_OUT;
            return c;
        }
        if (CallAsk.FROM.equals(callKind)) {
            c.type = Command.CALLS_FROM;
            c.target = CallAsk.person(raw);
            return c;
        }
        // «كمّل من غير ما تقولها من الأول»: the app keeps no half-spoken line, and says so (S17)
        if (Repeat.asksHalf(raw)) {
            c.type = Command.SAY;
            c.text = Repeat.NO_HALF;
            return c;
        }
        // the undo's own limits: an alarm, a sent message, two things (S20, S23)
        String undoLimit = Undo.limit(raw);
        if (undoLimit.length() > 0) {
            c.type = Command.UNDO;
            c.text = undoLimit;
            return c;
        }
        if (Undo.asks(raw)) {
            c.type = Command.UNDO;
            // a day that has passed is not the last thing: the app says so instead of undoing something recent
            if (Undo.pastDay(raw)) c.text = Undo.PAST;
            return c;
        }
        // call log questions first: «كلمني» would otherwise be read as the verb "call"
        boolean missedWord = find(ts, 0, "مردتش", "مرديتش", "ماردتش", "فايتة", "فايته", "فايتين", "فاتتني", "missed",
                "فاتة", "فاتوا", "مقريتهاش", "مقريتها", "مقريته") >= 0;
        // «فاتت» on its own is any hour he lost («فاتت عليا ساعة»), so it is a missed call only next to the word
        // «مكالمة/مكالمات»: «المكالمات اللي فاتت» is the question, and «فاتت عليا ساعة» is not (18 December)
        // the word he uses for a call that passed is «فاتة» as often as «فاتت», and the tokeniser keeps its own form of
        // it, so the stem is what is checked here - a whole word that starts with «فات»، «جديد» or «مقريت» after the
        // article or the conjunction comes off. The stem alone is not enough: «فاتورة» is a bill, so the call word has
        // to be in the sentence too
        if (!missedWord && find(ts, 0, "مكالمات", "مكالمة", "مكالم", "calls", "رنات", "رنة", "اتصالات") >= 0
                && (find(ts, 0, "فاتت", "فاتوا", "فات") >= 0 || n.text.contains("فات")
                    || n.text.contains("جديد") || n.text.contains("مقريت"))) missedWord = true;
        if (missedWord) {
            c.type = Command.MISSED_CALLS;
            return c;
        }
        // A CALL WORD WITH NOBODY TO CALL IS THE CALL LOG, NOT A CALL (23 December, from the set nobody here wrote).
        // «في رنات؟», «حد كلمني؟», «قولي المكالمات», «اعرفني الاتصالات» and «في اتصالات واردة؟» all asked «تكلم مين؟»,
        // because the only way into the call log was the word for a call that was missed. "Who called me" is one of
        // the few things a person asks a phone for over and over, and asking back is the wrong answer to it.
        // The guards are what keep a real call a call: a number in the sentence («كلمني على ٠١٠…»), a person named
        // after «من», or an outgoing marker («كلمته»، «رنيت»، «اتصلت») all leave it alone.
        boolean callWord = find(ts, 0, "مكالمات", "مكالمة", "مكالم", "اتصالات", "اتصال", "رنات", "رنة", "calls") >= 0
                || find(ts, 0, "كلمني", "كلمنى", "اتصلوا", "رنوا") >= 0;
        boolean asksAbout = find(ts, 0, "في", "فيه", "قولي", "قول", "اعرفني", "اعرف", "وريني", "حد", "ايه", "إيه") >= 0;
        boolean outgoingMark = find(ts, 0, "كلمته", "كلمتها", "رنيت", "اتصلت", "كلمت") >= 0;
        boolean aNumber = raw.matches(".*[0-9٠-٩].*");
        boolean personNamed = find(ts, 0, "من") >= 0 && CallAsk.person(raw).length() > 0;
        // «مين آخر حد كلمني» asks who, and the last-call reading below owns that question: the suite caught this
        // rule swallowing it on its first run (Check, 23 December), which is what the guard is for.
        boolean whoAsked = find(ts, 0, "مين", "آخر", "اخر", "اخيره") >= 0;
        // «جهات الاتصال» is the contact book, and its «اتصال» is not a call: the suite caught this rule swallowing
        // «وريني جهات الاتصال» on its second run (EndToEndTest, 23 December). The phrase names the book, not a call.
        boolean contactBook = find(ts, 0, "جهات", "جهة", "كونتاكت", "contact") >= 0;
        if (callWord && asksAbout && !outgoingMark && !aNumber && !personNamed && !whoAsked && !contactBook) {
            c.type = Command.MISSED_CALLS;
            return c;
        }
        boolean lastWord = find(ts, 0, "اخر", "آخر", "اخيره", "last") >= 0;
        boolean callerWord = find(ts, 0, "متصل", "كلمني", "كلمنى", "اتصل", "اتصلوا", "caller", "called") >= 0;
        // «شوف مين اتصل» is the same question as «آخر واحد اتصل»: the word «مين» asks for the person, and the app already
        // knows how to answer it - it just never got the sentence (owner's fourth set, 18 December)
        boolean whoWord = find(ts, 0, "مين", "مينو", "who") >= 0;
        if ((lastWord || whoWord) && callerWord) {
            c.type = Command.LAST_CALL;
            return c;
        }

        // his own memory: «افتكر إن الشقة رقم سبعة» keeps it, «فاكر إيه عن الشقة» asks for it back. The word
        // that makes it memory has to be there, so an ordinary question is never read as one.
        int rememberIdx = find(ts, 0, "افتكر", "احفظ", "خليك");
        boolean aboutWord = find(ts, 0, "عن") >= 0;
        if (rememberIdx >= 0 && find(ts, 0, "إن", "ان", "اني", "إني") >= 0 && Facts.body(c.raw).length() > 0) {
            c.type = Command.REMEMBER;
            c.text = Facts.body(c.raw);
            return c;
        }
        int recallIdx = find(ts, 0, "فاكر", "افتكر", "محفوظ");
        if (recallIdx >= 0 && (find(ts, 0, "ايه", "إيه", "ايوه", "عن") >= 0 || ts.size() <= 3)) {
            c.type = Command.RECALL;
            c.text = Facts.topic(c.raw);
            return c;
        }

        // updating the app itself: «حدّث نفسك», «فيه تحديث؟», «نزّل التحديث». «حدّثني عن …» is asking to be told
        // about something, so a sentence with «عن» in it is never an update unless it says the word itself.
        boolean updWord = find(ts, 0, "تحديث", "التحديث", "update") >= 0;
        boolean updVerb = find(ts, 0, "حدث", "حدّث", "حدثي", "حدّثي", "نزل", "اعمل", "عمل") >= 0;
        boolean updSelf = find(ts, 0, "نفسك", "البرنامج", "برنامج", "التطبيق", "تطبيق", "انجوبيا", "إنجوبيا", "ingobia") >= 0;
        boolean aboutSomething = find(ts, 0, "عن", "about") >= 0;
        if (updWord || (updVerb && updSelf && !aboutSomething)) {
            c.type = Command.UPDATE;
            return c;
        }

        int searchIdx = find(ts, 0, "دور", "ابحث", "بحث", "search", "find");
        int inIdx = find(ts, 0, "في", "جوه", "داخل", "in", "inside");
        if (searchIdx >= 0 && inIdx > searchIdx) {
            int onIdx = find(ts, inIdx + 1, "على", "عن", "علي", "about", "for");
            int appStart = inIdx + 1;
            int appEnd = onIdx > inIdx ? onIdx : ts.size();
            if (appStart < appEnd) {
                c.type = Command.SEARCH_IN;
                c.target = n.rawSlice(c.raw, ts.get(appStart).s, ts.get(appEnd - 1).e).trim();
                if (onIdx > inIdx && onIdx + 1 < ts.size()) {
                    c.text = n.rawSlice(c.raw, ts.get(onIdx + 1).s, ts.get(ts.size() - 1).e).trim();
                }
                if (c.target.length() > 0 && (c.text == null || c.text.trim().length() == 0)) {
                    // «افتح البحث في التليجرام» is not «ابحث في التليجرام عن حلاق»: with no words to search for,
                    // he is asking to be taken to the search inside the app. A search with nothing in it ended at
                    // «مفيش كلمة للبحث» and opened nothing (measured 17 December on the held-out section rows:
                    // 35 of them, the biggest wrong bucket left on the full path). The place walk opens the app
                    // and presses search, which is what he asked for.
                    c.type = Command.OPEN_APP;
                    c.text = "";
                    c.target = n.rawSlice(c.raw, ts.get(searchIdx).s, ts.get(ts.size() - 1).e).trim();
                    return c;
                }
                if (c.target.length() > 0) return c;
            }
        }

        // reading about something on the web: «اقرا عن …», «اقرأ عن …», «اتصفح …». It needs the «عن» after the
        // verb, so «اقرا الشاشة» - reading the screen in front of him - stays what it was.
        int readIdx = find(ts, 0, "اقرا", "اقرأ", "read", "اتصفح", "browse");
        int aboutIdx = readIdx < 0 ? -1 : find(ts, readIdx + 1, "عن", "على", "علي", "about", "for");
        if (readIdx >= 0 && aboutIdx > readIdx && aboutIdx + 1 < ts.size()) {
            String goal = n.rawSlice(c.raw, ts.get(aboutIdx + 1).s, ts.get(ts.size() - 1).e).trim();
            if (goal.length() > 0) {
                c.type = Command.BROWSE;
                c.target = goal;
                return c;
            }
        }

        boolean hasWa = find(ts, 0, WA_WORDS) >= 0;
        boolean publish = find(ts, 0, PUBLISH_WORDS) >= 0;
        int statusIdx = find(ts, 0, STATUS_WORDS);
        // «الستوري بتاعت الواتساب» is a place inside the app, not a status he wants to post: a status word followed
        // by «بتاعت» and an app name opens that app (17 December - it was read as posting a WhatsApp status)
        int belongs = find(ts, 0, "بتاعت", "بتاع", "بتاعة", "بتوع");
        if (statusIdx >= 0 && belongs > statusIdx && belongs + 1 < ts.size() && KnownApps.loaded()) {
            String place = n.rawSlice(c.raw, ts.get(belongs + 1).s, ts.get(ts.size() - 1).e).trim();
            if (place.length() > 0 && KnownApps.names(place)) {
                c.type = Command.OPEN_APP;
                c.target = place;
                c.text = "";
                return c;
            }
        }
        if (statusIdx >= 0 && (hasWa || publish)) {
            parseStatus(c, n, ts, statusIdx);
            return c;
        }
        int msgTrig = sendTrig(ts);
        // «ممكن تبعت لطارق رسالة» is the same request as «ابعت لطارق رسالة», said with the ت that «ممكن» puts on the
        // verb (26 December). The table holds the bare forms, so the request form is read here.
        int tForm = findTForm(ts);
        boolean sendTForm = tForm >= 0 && tForm == msgTrig;
        boolean msgWord = find(ts, 0, "رساله", "مسج") >= 0;
        // A SEND SAID WITH THE THING ATTACHED NEEDS SOMEBODY TO SEND IT TO (23 December). «بعته لسارة إنّي مش هاجي» is
        // the imperative with the object on the verb, and reading it as past tense made thirteen rows of the set
        // nobody here wrote come back CANNOT. But «بعته امبارح» is a man telling the app he sent it yesterday, and
        // without this guard it became a message to a contact called «امبارح». So the attached forms count only when
        // a «لـ» recipient is in the sentence; a past report has none and stays out.
        boolean attachedSend = msgTrig >= 0 && eq(ts.get(msgTrig).w, "بعته", "بعتهم", "بعتلها");
        // A SEND THAT IS ALREADY IN THE PAST IS NOT A SEND (main, 23 December). «بعته لسارة إنّي مش هاجي امبارح» says
        // the message went yesterday; opening a send plan for it is one press away from sending it twice. The marker
        // is a word that can only point backwards - «امبارح», «امس», «البارح», «قبل كده», «من شوية» - and not a day
        // word like «النهاردة», which is just as likely to be what the message says.
        boolean pastMarker = find(ts, 0, "امبارح", "امس", "أمس", "البارح", "قبل كده", "من شويه", "من شوية") >= 0;
        // A REPORT ABOUT A MESSAGE THAT WENT GETS AN ACKNOWLEDGEMENT (main, 23 December), not «مش بعرف أعملها» and
        // not a send plan: an acknowledgement, with no claim that anything was stored and no question on the end.
        if (attachedSend && pastMarker) {
            c.type = Command.SAY;
            c.text = SendWords.NOTHING_TO_DO;
            return c;
        }
        if (attachedSend && !hasRecipientLam(ts)) msgTrig = -1;
        boolean strongMsg = msgWord || sendTForm || eq(ts.get(msgTrig < 0 ? 0 : msgTrig).w, "قول", "بلغ", "send", "tell", "message", "text", "ابعت", "بعت",
                "بعته", "بعتهم", "بعتلها",
                "اقول", "أقول", "اقوله", "أقوله", "اقولها", "أقولها", "اقولهم", "أقولهم",
                "تقول", "تقوله", "تقولها", "تقولهم", "تقولي");
        if (msgTrig >= 0 && (hasWa || strongMsg)) {
            // an open verb before the message word makes the sentence an open, not a message: «افتح رسالة خاصة في
            // الواتساب» names a place inside WhatsApp, and it was read as a message to a contact called «خاصة» and
            // handed to the phone (measured 20 December, sweeping every section word inside the apps he uses)
            int openBeforeMsg = find(ts, 0, OPEN_WORDS);
            int showBeforeMsg = find(ts, 0, SHOW_WORDS);
            if (showBeforeMsg >= 0 && (openBeforeMsg < 0 || showBeforeMsg < openBeforeMsg)) openBeforeMsg = showBeforeMsg;
            if (openBeforeMsg < 0 || openBeforeMsg > msgTrig) {
                parseMessage(c, n, ts);
                if (c.type == Command.WA_MESSAGE && partNameIn(ts)) {
                    // a part is the action, not the words: either he asked for a part with nothing else, or the app
                    // does not know what he wants and asks instead of sending him a message that says «ستوري»
                    boolean nothingElse = (c.text == null || c.text.trim().length() == 0 || isPartName(c.text))
                            && (c.target == null || c.target.trim().length() == 0 || isPartName(c.target));
                    if (nothingElse) {
                        c.type = Command.WA_STATUS;
                        c.text = "";
                        c.target = "";
                    } else {
                        c.type = Command.UNKNOWN;
                        c.target = "";
                        c.text = "";
                    }
                }
                return c;
            }
        }
        int callIdx = find(ts, 0, CALL_WORDS);
        // a reminder to call someone tomorrow is a reminder, not a call now: «ذكرني أكلم طارق بكرة» became a CALL the
        // moment «أكلم» was added to the call words (measured 19 December, GatesTest caught it)
        if (callIdx >= 0 && reminderBefore(raw)) callIdx = -1;
        // an app's own name is not a verb: «جهات الاتصال» carries the call word «الاتصال», and reading it as one made
        // «افتح جهات الاتصال» a call with nobody in it - the app said «هفتح جهات», half the name - and «وريني
        // الجروبات في جهات الاتصال» asked «أفتح إيه؟» although he had named the app (measured 20 December)
        if (callIdx >= 0 && inAppName(raw, ts, callIdx)) callIdx = -1;
        if (callIdx >= 0) {
            parseCall(c, n, ts, callIdx);
            return c;
        }
        int openIdx = find(ts, 0, OPEN_WORDS);
        if (openIdx >= 0) {
            parseOpen(c, n, ts, openIdx);
            return c;
        }
        // «وريني» is show-me, and it is an open only when the sentence names an app the phone ships:
        // «وريني الجروبات في الالة الحاسبة» names an app and a place in it, and it asked «أفتح إيه؟» because the
        // parser knew no such verb (decision 162, 19 December). «وريني أخبار النهاردة» names a subject, not an app,
        // and stays what it was; putting «وريني» in OPEN_WORDS with no guard turned two rows into searches.
        int showIdx = find(ts, 0, SHOW_WORDS);
        // a word the shipped table does not know after «وريني» is left to the corrector, and that is deliberate:
        // «وريني الانستتجرام» is one letter from the app and the app opens it, while a fallback that handed every
        // unknown word to the phone took four rows the corrector already got right (measured 20 December: 1000 right
        // before it, 997 after). What survives the corrector ends at the app's own answer, never at silence.
        if (showIdx >= 0 && showIdx + 1 < ts.size() && KnownApps.loaded()
                && Inside.of(c.raw, Sections.shipped()).app.length() > 0) {
            // «وريني الشت في التليجرام» is the same silence as «افتح الشت في التليجرام», and the same answer: a
            // question that names the app, not an open with the place dropped (measured 20 December)
            if (unreadPlace(c.raw).length() > 0) {
                c.type = Command.UNKNOWN;
                c.target = "";
                return c;
            }
            c.type = Command.OPEN_APP;
            c.target = n.rawSlice(c.raw, ts.get(showIdx + 1).s, ts.get(ts.size() - 1).e).trim();
            c.text = "";
            return c;
        }
        // a post in another app: «انشر بوست ع الفيسبوك» names the app it goes to, and that is not a WhatsApp status
        Command post = parsePost(c.raw, n, ts);
        if (post != null) return post;
        // nothing said a verb: a name on its own is still a request, and it is the whole sentence or nothing
        String bare = bareAppName(c.raw);
        if (bare != null) {
            c.type = Command.OPEN_APP;
            c.target = bare;
        }
        return c;
    }

    /**
     * A post aimed at a named app: «انشر بوست ع الفيسبوك», «بوست على فيسبوك», «انشر بوست في تويتر». The app after the
     * preposition is the target; the words are the body when he gave any. Null when the sentence is not this shape,
     * so a WhatsApp status («انشر حالة») stays a status.
     */
    static Command parsePost(String raw, ArabicText.Norm n, List<T> ts) {
        int post = -1;
        for (int i = 0; i < ts.size(); i++) {
            if (isPostWord(ts.get(i).w)) { post = i; break; }
        }
        if (post < 0) return null;
        int at = -1;
        for (int i = post + 1; i < ts.size(); i++) {
            if (eq(ts.get(i).w, "ع", "علي", "على", "في", "الي", "الى", "to", "on", "in")) { at = i; break; }
        }
        if (at < 0 || at + 1 >= ts.size()) return null;
        // the app is the word after the preposition, and one continuation word when the app really has two
        // («فيسبوك لايت»). Everything after it is what he wants posted — before this, the whole rest of the
        // sentence became the app's name and his words were thrown away, so «انشر بوست ع الفيسبوك الجو حلو»
        // went looking for an app called «الفيسبوك الجو حلو».
        int last = at + 1;
        if (at + 2 < ts.size() && isAppContinuation(ts.get(at + 2).w)) last = at + 2;
        String app = n.rawSlice(raw, ts.get(at + 1).s, ts.get(last).e).trim();
        if (app.length() == 0) return null;
        String words = last + 1 < ts.size()
                ? n.rawSlice(raw, ts.get(last + 1).s, ts.get(ts.size() - 1).e).trim() : "";
        Command c = new Command();
        c.raw = raw == null ? "" : raw;
        c.type = Command.POST;
        c.target = app;
        c.text = words;
        return c;
    }


    /** The words that finish a two-word app name, so «فيسبوك لايت» is one app and «الجو حلو» is his words. */
    static boolean isAppContinuation(String w) {
        return eq(w, "لايت", "بزنس", "lite", "business", "ماسنجر", "شات");
    }

    /** The words that mean "a post" rather than a WhatsApp status. */
    static boolean isPostWord(String w) {
        if (w == null) return false;
        String t = ArabicText.normText(w).trim();
        return "بوست".equals(t) || "post".equals(t) || "بوستات".equals(t);
    }

    /** The sentence when it is nothing but the name of an app on this phone, else null. */
    static String bareAppName(String said) {
        if (said == null) return null;
        String t = said.trim().replaceAll("\\s+", " ");
        if (t.length() == 0 || t.length() > 40) return null;
        // a name can be two words: «فيس بوك» and «جوجل كروم» are names on his phone, and refusing every name with
        // a space in it left 29 bare app names unanswered (measured 17 December). It is still only a name when the
        // whole sentence is one, so nothing else changes.
        if (t.split(" ").length > 4) return null;
        AppNames.Answer a = NAMES.find(t);
        return a.found() ? t : null;
    }

    private static void parseStatus(Command c, ArabicText.Norm n, List<T> ts, int stIdx) {
        c.type = Command.WA_STATUS;
        // THE BODY CAN COME BEFORE THE STATUS WORD: «انشر بالتوفيق للجميع في الحالة». Until 22 December only the
        // words after the status word were read, so that sentence posted «وشغل الانستجرام» - the second request, as
        // the status text - and dropped the open. Four rows of the phone corpus (69-73) were that shape, and a status
        // that has left the phone cannot be taken back.
        String before = "";
        // the body before the status word belongs to the publish verb that introduced it: «انشر بالتوفيق للجميع في
        // الحالة» has one, and «افتح واتساب وانشر الحالة صلي على النبي» has its words after the status word - the
        // words before it there are the first request, and taking them as the body would post «افتح واتساب»
        int verb = -1;
        for (int k = 0; k < stIdx; k++) if (eq(ts.get(k).w, PUBLISH_WORDS)) verb = k;
        if (verb >= 0 && stIdx > verb + 1) {
            int from = verb + 1;
            int to = stIdx;
            // the connectors that only join the body to the status word («في الحالة», «على الحالة») are not body
            while (to - 1 >= from && eq(ts.get(to - 1).w, SKIP_IN_STATUS)) to--;
            if (to > from) before = n.rawSlice(c.raw, ts.get(from).s, ts.get(to - 1).e).trim();
        }
        int i = stIdx + 1;
        while (i < ts.size() && (isWa(ts.get(i).w) || eq(ts.get(i).w, SKIP_IN_STATUS))) i++;
        String after = i >= ts.size() ? "" : n.rawSlice(c.raw, ts.get(i).s, ts.get(ts.size() - 1).e).trim();
        if (before.length() > 0 && after.length() > 0) {
            // words on both sides of the status word: the app cannot tell the body from the rest of the sentence, and
            // posting the wrong words is worse than asking - an empty body asks «أنشر إيه؟»
            c.text = "";
            return;
        }
        // a second request is not part of the body, whichever side of the status word it was said on
        c.text = Split.beforeSecond(before.length() > 0 ? before : after);
    }

    /** True when the sentence carries a «لـ» recipient: «لماما», «ل سارة», «إلى سارة». */
    private static boolean hasRecipientLam(List<T> ts) {
        for (int i = 0; i < ts.size(); i++) {
            String w = ts.get(i).w;
            if (w == null) continue;
            if (w.equals("ل") || w.equals("الى") || w.equals("إلى")) return true;
            if (w.length() > 2 && w.charAt(0) == '\u0644') return true;   // «لماما», «لسارة»
        }
        return false;
    }

    private static void parseCall(Command c, ArabicText.Norm n, List<T> ts, int callIdx) {
        int i = callIdx + 1;
        while (i < ts.size() && isConnector(ts.get(i).w)) i++;
        if (i >= ts.size()) {
            c.type = Command.CALL;
            c.target = "";
            return;
        }
        int start = ts.get(i).s;
        String first = ts.get(i).w;
        // «بابا» and «بنتي» begin with «ب» and are not «بـ» + a name: the preposition comes off a name, and one of the
        // words he calls his family by is the whole name (found 20 December, sweeping every call form against every
        // person word: «كلم بابا» was spoken back as «ابا»)
        if (first.length() > 3 && first.startsWith("ب") && !Target.kin(first)) start += 1;
        String name = n.rawSlice(c.raw, start, ts.get(ts.size() - 1).e).trim();
        if (name.matches("[0-9+ ]+")) {
            c.type = Command.DIAL;
            c.target = name.replaceAll("[^0-9+]", "");
            return;
        }
        c.type = Command.CALL;
        // a word from his command language is never a person: it becomes no name, so the app asks
        c.target = NameSlot.clean(name);
    }

    private static void parseOpen(Command c, ArabicText.Norm n, List<T> ts, int openIdx) {
        int i = openIdx + 1;
        // an app's name can begin with a word that looks like a preposition: «علي اكسبريس» is one app, and skipping
        // «علي» handed the phone the word «اكسبريس» - an app that is not on it (measured 20 December). The shipped
        // table is asked before the connectors are skipped, so a name is never cut in half.
        boolean named = startsAppName(ts, i);
        while (!named && i < ts.size() && isConnector(ts.get(i).w)) i++;
        if (i >= ts.size()) {
            c.type = Command.OPEN_APP;
            c.target = "";
            return;
        }
        String name = n.rawSlice(c.raw, ts.get(i).s, ts.get(ts.size() - 1).e).trim();
        name = name.replaceAll("\\s+(برنامج|التطبيق|تطبيق|ابليكيشن)$", "").trim();
        // «شغل المؤقت ساعتين» sets a timer, it does not open an app called «مؤقت»: a length in the sentence is the
        // difference, and without it the assistant asks for the length (Muse's timer family, 16 December)
        String normName = NameSlot.norm(c.raw);
        if ((normName.indexOf("مؤقت") >= 0 || normName.indexOf("موقت") >= 0) && Clock.duration(c.raw) > 0) {
            c.type = Command.UNKNOWN;
            c.target = "";
            return;
        }
        // a word the section table cannot read, sitting between the open verb and an app he named:
        // «افتح الشت في التليجرام». Opening Telegram's home and saying nothing about the part it could not read is
        // silence, and silence is the worst answer (measured 20 December, 176 of 1104 section words with one letter
        // slipped). The app asks what to open inside the app he named instead of pretending it did what he asked.
        if (unreadPlace(c.raw).length() > 0) {
            c.type = Command.UNKNOWN;
            c.target = "";
            return;
        }
        c.type = Command.OPEN_APP;
        // «شغل النور» is the torch, not an app called النور: the same shape as «يوتيوب» alone, from the other side.
        // The capability is what the executor acts on, and it is what the intent path would have said anyway.
        // «شغل دي» is not an app called «دي»: the word after the verb is a pointer, and a pointer names nothing, so
        // the app has to ask which one. (Reported 14 December 22:46, measured on the model's own reading.)
        if (isPointer(name)) {
            c.target = "";
            return;
        }
        String cap = Utilities.capability(name);
        // «شغل الكشاف لما أخرج» names the torch and then adds a condition the app cannot do. The capability
        // wins over the whole sentence, because the alternative was opening an app called «الكشاف لما أخرج»
        // which does not exist: a dead press instead of the torch.
        if (cap.length() == 0) cap = Utilities.capabilityPrefix(name);
        c.target = cap.length() > 0 ? cap : name;
    }

    /**
     * The app he named, when the word before it is a place the section table cannot read at all: «افتح الشت في
     * التليجرام». Empty when the sentence is not that shape.
     *
     * <p>It is only this shape when an open verb leads, «في» sits in the middle, and the tail is an app name the
     * phone ships, whole: «افتح المحادثة مع سارة في الواتساب» has a section in it («المحادثة») and is not this
     * shape, and a sentence with no «في» and no app is not either. A table that is not loaded answers empty: no
     * table, no rule, never a blind question. The mirror asks the same question in the same place, so what it
     * measures is what the phone does.
     */
    public static String unreadPlace(String said) {
        if (said == null || said.length() == 0 || !KnownApps.loaded()) return "";
        String n = NameSlot.norm(Normalize.of(said)).trim();
        String[] w = n.split("\\s+");
        if (w.length < 4) return "";
        boolean opens = false;
        for (int i = 0; i < OPEN_WORDS.length && !opens; i++) opens = eq(w[0], OPEN_WORDS[i]);
        for (int i = 0; i < SHOW_WORDS.length && !opens; i++) opens = eq(w[0], SHOW_WORDS[i]);
        if (!opens) return "";
        int at = n.indexOf(" في ");
        if (at <= 0) return "";
        String head = n.substring(0, at).trim();
        String tail = n.substring(at + 4).trim();
        if (head.length() == 0 || tail.length() == 0 || !KnownApps.names(tail)) return "";
        String rest = head.substring(w[0].length()).trim();
        if (rest.length() == 0) return "";
        Sections sec = Sections.shipped();
        if (sec == null || sec.size() == 0) return "";
        String first = rest.split("\\s+")[0];
        if (sec.resolve(rest).length() > 0 || sec.resolve(first).length() > 0) return "";
        if (sec.near(first).length() > 0) return "";
        return tail;
    }

    /** The words that point at something instead of naming it. Nothing after an open verb but one of these. */
    private static final String[] POINTERS = {"دي", "ده", "ديه", "ده كده", "دي كده", "دول", "الحاجه دي",
            "الحاجه ده", "الحاجه ديه", "بتاعتي", "بتاعي"};

    static boolean isPointer(String name) {
        String n = NameSlot.norm(name);
        if (n.length() == 0) return false;
        for (int i = 0; i < POINTERS.length; i++) if (POINTERS[i].equals(n)) return true;
        return false;
    }

    /**
     * Whether the words from this place begin a name the phone ships.
     *
     * <p>«علي اكسبريس» is a name whose first word is also a preposition, so the open path may not drop it. The test is
     * the name as a phrase, never a word inside it.
     */
    static boolean startsAppName(List<T> ts, int i) {
        if (!KnownApps.loaded() || ts == null || i < 0) return false;
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < 3 && i + k < ts.size(); k++) {
            if (k > 0) b.append(' ');
            b.append(NameSlot.norm(Normalize.of(ts.get(i + k).w)));
            if (KnownApps.names(b.toString())) return true;
        }
        return false;
    }

    /**
     * The words that name the channel or the kind of thing being sent. They are never the person and never the words.
     *
     * <p>main, 26 December: «ابعت رسالة لماما على واتساب» sent the word «واتساب» as the message, «ابعت واتساب لعمي
     * سامي» sent «سامي»، «ابعت رابط لمحمد» looked for a contact called «رابط» and «ابعت صوت لأحمد» for one called
     * «صوت». The channel word is the app's own vocabulary, so it is read once here and the guard in SendChannelTest
     * walks this table instead of a list of the four bad sentences.
     */
    public static final String[] CHANNEL = {"واتس", "واتساب", "وتساب", "الواتس", "الواتساب", "whatsapp", "whats", "wa",
            "رساله", "رسالة", "مسج", "مسدج", "message", "text", "sms", "صوت", "فويس", "voice", "رابط", "لينك",
            "link", "فون", "تليفون", "call", "ايميل", "email", "mail"};

    /** Whether this word names a channel or a kind of message rather than a person or words. */
    static boolean isChannel(String w) {
        String n = NameSlot.norm(Normalize.of(w)).trim();
        for (int i = 0; i < CHANNEL.length; i++) {
            if (n.equals(NameSlot.norm(Normalize.of(CHANNEL[i])).trim())) return true;
        }
        return false;
    }

    /** «كابتن» and «دكتور» are titles: a title on its own is not the person, and the name after it belongs to it. */
    static boolean isTitle(String w) {
        for (int i = 0; i < Target.ROLE.length; i++) {
            String r = NameSlot.norm(Target.ROLE[i]);
            if (w.equals(r)) return true;
            if (r.startsWith("ال") && w.equals(r.substring(2))) return true;
        }
        return false;
    }

    /** «بكرة» and «النهاردة» are days, and a day is not part of a name either. */
    static boolean isDayWord(String w) {
        for (int i = 0; i < TimeInName.DAYS.length; i++) if (TimeInName.DAYS[i].equals(w)) return true;
        return false;
    }

    private static void parseMessage(Command c, ArabicText.Norm n, List<T> ts) {
        int trig = sendTrig(ts);
        int nameStart = -1;
        for (int i = trig + 1; i < ts.size(); i++) {
            String w = ts.get(i).w;
            if (isWa(w) || isChannel(w) || eq(w, "رساله", "مسج", "message", "text", "علي", "في", "ب", "ل", "الي", "to", "the", "a", "an", "on", "please")) continue;
            nameStart = i;
            break;
        }
        c.type = Command.WA_MESSAGE;
        if (nameStart < 0) {
            c.target = "";
            c.text = "";
            return;
        }
        int markerIdx = -1, timeIdx = -1;
        for (int i = nameStart + 1; i < ts.size(); i++) {
            if (eq(ts.get(i).w, "رساله", "مسج")) continue;
            if (timeIdx < 0 && (TimeInName.isStart(ts.get(i).w) || isDayWord(ts.get(i).w))) timeIdx = i;
            if (eq(ts.get(i).w, BODY_MARKERS)) {
                markerIdx = i;
                break;
            }
        }
        // a time is not part of a name: «ابعت لماما بكرة إني جاي» is «ماما» and a time, and the time stays in the
        // body so the app can ask «دلوقتي ولا أفكرك؟» - the first fix for the two-word name swallowed it and the
        // suite caught two rows asking nothing (measured 20 December)
        // a sentence with a time in it keeps the name to one word, exactly as it did before: «ابعت لماما بكرة إني
        // جاي» leaves the time in the body where the app asks «دلوقتي ولا أفكرك؟» (the suite caught two rows when the
        // name swallowed the time)
        boolean stopsAtTime = timeIdx >= 0 && (markerIdx < 0 || timeIdx < markerIdx);
        int nameEnd = (stopsAtTime || markerIdx < 0) ? nameStart + 1 : markerIdx;
        // a title is not the person: «ابعت رسالة لكابتن حسين» was cut at «كابتن» and «حسين» became the message, so the
        // note went to the wrong contact with the wrong words in it (found 20 December, sweeping every verb he uses
        // with a person). The title and the name after it are one name, and only when a word follows it.
        String firstW = ts.get(nameStart).w;
        if (firstW.length() > 2 && firstW.startsWith("ل")) firstW = firstW.substring(1);
        // A FAMILY WORD IS A ROLE TOO: «عمي سامي» and «خالتي منى» are one person, and the second word is the name -
        // read one word at a time it sent «سامي» as the message to a contact called «عمي» (main, 26 December)
        if (!stopsAtTime && markerIdx < 0 && nameEnd == nameStart + 1
                && (isTitle(firstW) || Addressed.family(firstW))
                && nameStart + 1 < ts.size() && !isDayWord(ts.get(nameStart + 1).w)
                && !isChannel(ts.get(nameStart + 1).w)
                && !eq(ts.get(nameStart + 1).w, "علي", "على", "في", "مع", "من", "عند", "بعد", "قبل")
                && !eq(ts.get(nameStart + 1).w, BODY_MARKERS)) {
            nameEnd = nameStart + 2;
        }
        int nameCharStart = ts.get(nameStart).s;
        String firstTok = ts.get(nameStart).w;
        if (firstTok.length() > 2 && firstTok.startsWith("ل")) nameCharStart += 1;
        if (firstTok.length() > 2 && firstTok.startsWith("to")) nameCharStart += 2;
        c.target = NameSlot.clean(n.rawSlice(c.raw, nameCharStart, ts.get(nameEnd - 1).e).trim());
        // «إني» is part of what he wants said, not an introducer: «ابعت لماما إني وصلت» sends «إني وصلت», and
        // dropping the word sent «وصلت» - his words, changed. «يقول» and «نصها» are introducers and stay out.
        int bodyStart = stopsAtTime ? ts.get(nameEnd - 1).e
                : markerIdx >= 0
                    ? (eq(ts.get(markerIdx).w, "اني", "إني", "انى", "إنّي") ? ts.get(markerIdx).s : ts.get(markerIdx).e)
                    : ts.get(nameEnd - 1).e;
        c.text = n.rawSlice(c.raw, bodyStart, n.text.length()).trim();
        // THE CHANNEL IS NOT THE WORDS (main, 26 December): whatever he says about the channel or the kind of thing
        // stays out of the body, however many of those words he puts in front of it - «على واتساب»، «رسالة واتساب».
        for (int round = 0; round < 4; round++) {
            String bodyNorm = ArabicText.normText(c.text);
            String[] lead = {"علي الواتس", "علي الواتساب", "الواتس", "الواتساب", "واتس", "واتساب", "علي", "في"};
            boolean cut = false;
            for (int i = 0; i < lead.length && !cut; i++) {
                if (bodyNorm.startsWith(lead[i] + " ")) {
                    int at = ArabicText.norm(c.text).map[0] + (c.text.length() - bodyNorm.length()) + lead[i].length();
                    c.text = c.text.substring(Math.min(at, c.text.length())).trim();
                    cut = true;
                }
            }
            if (!cut) {
                String first = bodyNorm.split(" ")[0];
                if (isChannel(first) && bodyNorm.indexOf(' ') > 0) {
                    int at = ArabicText.norm(c.text).map[0] + (c.text.length() - bodyNorm.length()) + first.length();
                    c.text = c.text.substring(Math.min(at, c.text.length())).trim();
                    cut = true;
                }
            }
            if (!cut) break;
        }
        // and a body that is only the channel's own word is no words at all: «على واتساب» alone leaves nothing to say
        if (isChannel(ArabicText.normText(c.text).trim())) c.text = "";
    }
}
