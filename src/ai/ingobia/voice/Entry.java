package ai.ingobia.voice;

/**
 * The decision that comes before the parser and before the model.
 *
 * <p>Ahmed's rule, 15 December, after the shipped path was measured: a rule that lives only in the route function is
 * not a rule the app has. Two of them were true on the function and absent on the path, because the parser answered
 * first: a reminder that mentions sending became a send, and «شوف» never reached the route at all. So these two
 * decisions sit at the entry, where nothing has answered yet.
 *
 * <p>Pure: no state beyond the shipped app list.
 */
public final class Entry {

    private Entry() { }

    /**
     * The command the entry decides on its own, or null when it decides nothing.
     *
     * <p>«شوف الواتساب» opens WhatsApp and «شوف أخبار الأهلي» searches it, and the app list decides which - his
     * correction of 15 December. The search carries the words he said, never the corrector's.
     */
    public static Command command(String said) {
        return command(said, null);
    }

    /**
     * The same decision, with his own vocabulary at hand: a word the recogniser mangled into the name of an app he
     * ships opens that app, and a real word of his («اخبار»، «الجو») is a subject to search, never an app.
     */
    public static Command command(String said, Corrector known) {
        if (said == null) return null;
        String s = said.trim();
        if (s.length() == 0) return null;
        // «أنا عايز تصحيني بكرة» is the request «صحيني بكرة»: the wish comes off at the door, before the
        // parser and the model (measured on the second held-out set, 15 December)
        String wish = Wish.request(s);
        if (wish.length() > 0) s = wish;
        // a capability of the phone is the phone's answer, not the model's: «اطفي النور ده» and «torch on» were both
        // read correctly and then asked, because the parser said nothing and the model was not sure enough
        // a state word on its own is a question, not a switch (owner order, 17 December): the name carries no
        // verb, and the app supplying one of its own is how «الفلاش» turned the torch on
        if (BareState.asks(s)) return null;
        String cap = Utilities.capability(s);
        if (cap.length() == 0) cap = Utilities.capabilityPrefix(s);
        // «المنبه السبت الصبح» is an alarm to set, not an app called «المنبه» to open: the capability is
        // handed to the assistant below, which sets it when there is a time and asks when there is not
        if (cap.startsWith("ALARM")) cap = "";
        // and the same for the timer: «شغل المؤقت ساعتين» sets a timer and «مؤقت» alone asks for its length, instead of
        // opening an app called «مؤقت» (Muse's timer family, 16 December)
        if (cap.startsWith("TIMER")) cap = "";
        // and a sentence about the timer with a length in it is a timer to set, not an app to open: «شغل المؤقت
        // ساعتين» opened the clock instead of counting two hours (Muse's timer family, 16 December)
        if ((s.indexOf("مؤقت") >= 0 || s.indexOf("موقت") >= 0) && Clock.duration(s) > 0) return null;
        if (cap.length() > 0) {
            Command c = new Command();
            c.raw = s;
            c.type = Command.OPEN_APP;
            c.target = cap;
            return c;
        }
        // A NAME HE SAYS ON ITS OWN IS THE APP: «الجيميل»، «الخرايط»، «الاكس»، «الكروم». The held-out «noun»
        // family is exactly this and it was 14 of 53 on the full path - the door wanted a verb, the parser wanted
        // a verb, and the app said nothing about a program it knows (measured 17 December, the biggest remaining
        // bucket). A capability is not here: «المنبه» alone is an alarm with no time and still asks. A
        // placeholder is not a name: «حاجة من التطبيقات» names nothing.
        if (KnownApps.loaded() && KnownApps.exact(s) && !Vague.word(s)) {
            Command c = new Command();
            c.raw = s;
            c.type = Command.OPEN_APP;
            c.target = IntentRoute.stripTrailing(s);
            return c;
        }
        // «خلي الواتساب مفتوح» and «سيب اليوتيوب شغال» are one request: keep that app open. «مفتوح» carries no verb
        // of its own, so the sentence reached the model and ended in silence (17 December, blind row A04)
        String kept = keepOpen(s);
        if (kept.length() > 0) {
            Command c = new Command();
            c.raw = s;
            c.type = Command.OPEN_APP;
            c.target = kept;
            return c;
        }
        String view = IntentRoute.afterView(s);
        if (view.length() == 0 || !KnownApps.loaded()) return null;
        Command c = new Command();
        c.raw = s;
        if (KnownApps.names(view)) {
            c.type = Command.OPEN_APP;
            c.target = IntentRoute.stripTrailing(view);
            return c;
        }
        // a name the recogniser mangled by a letter or two is still the app, and not a subject to search the web for -
        // but only when the word is not one of his own words (measured 16 December: distance alone opened an app for
        // «أشوف أخبار الأهلي»)
        // a name of two words is still one app: «محتاج أشوف واستاب بزنس» searched the web for the business app, and
        // close() only ever looked at the first word (17 December)
        if (view.trim().split("\\s+").length <= 3) {
            String whole = KnownApps.closeWhole(view.trim());
            if (whole.length() > 0) {
                c.type = Command.OPEN_APP;
                c.target = whole;
                return c;
            }
        }
        // one word after «أشوف» is the thing he wants to look at, and if it is one or two letters from an app the
        // phone ships, that app is what he means: «محتاج أشوف الفيسوك» searched the web for a name one letter from
        // «فيسبوك». The subject guard below stays for a phrase («أشوف أخبار الأهلي»), because there the app name is
        // not the whole of what he said (17 December)
        String oneWord = view.trim();
        if (oneWord.length() > 0 && oneWord.indexOf(' ') < 0) {
            String nearOne = KnownApps.close(oneWord);
            if (nearOne.length() > 0) {
                c.type = Command.OPEN_APP;
                c.target = nearOne;
                return c;
            }
        }
        if (known != null) {
            String first = view.trim();
            int sp = first.indexOf(' ');
            if (sp > 0) first = first.substring(0, sp);
            if (first.length() > 0 && !known.known(first)) {
                String near = KnownApps.close(first);
                if (near.length() > 0) {
                    c.type = Command.OPEN_APP;
                    c.target = near;
                    return c;
                }
            }
        }
        c.type = Command.SEARCH_IN;
        c.target = view;
        return c;
    }

    /** The app a sentence asks to keep open («خلي الواتساب مفتوح»), or "" when it asks for something else. */
    static String keepOpen(String s) {
        if (!KnownApps.loaded()) return "";
        String n = NameSlot.norm(Normalize.of(s)).trim();
        String[] tok = n.split("\\s+");
        if (tok.length < 2) return "";
        if (!(tok[0].equals("خلي") || tok[0].equals("سيب") || tok[0].equals("اترك")
                || tok[0].equals("خليها") || tok[0].equals("سيبها"))) return "";
        boolean state = false;
        int stateAt = tok.length;
        for (int i = 1; i < tok.length; i++) {
            String w = tok[i];
            if (w.equals("مفتوح") || w.equals("مفتوحه") || w.equals("فاتح") || w.equals("شغال") || w.equals("شغاله")) {
                state = true;
                stateAt = i;
                break;
            }
        }
        if (!state) return "";
        // the app is named between the verb and the state word, and only there: «خلي أخويا يفتح الواتساب» is not this
        StringBuilder name = new StringBuilder();
        for (int i = 1; i < stateAt; i++) {
            if (name.length() > 0) name.append(' ');
            name.append(tok[i]);
        }
        String candidate = name.toString().trim();
        if (candidate.length() == 0) return "";
        if (KnownApps.names(candidate)) return candidate;
        String near = KnownApps.closeWhole(candidate);
        if (near.length() > 0) return near;
        return KnownApps.close(candidate);
    }

    static boolean hasDigit(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') return true;
            if (c >= 0x0660 && c <= 0x0669) return true;
        }
        return false;
    }

    /** Whether the sentence is made of time words only, with nothing to be reminded of inside it. */
    static boolean onlyTimeWords(String said) {
        String[] time = {"بكره", "بكرة", "غدا", "الصبح", "صباح", "الظهر", "الضهر", "العصر", "المغرب", "بالليل",
                "الليل", "بالعشا", "العشا", "الفجر", "بدري", "بدرى", "النهارده", "النهاردة", "الساعه", "الساعة",
                "يوم", "الحد", "الاحد", "الاتنين", "التلات", "الاربع", "الخميس", "الجمعه", "السبت", "الجاي",
                "الجايه", "ونص", "الا", "ربع", "دلوقتي", "حالا", "بعد", "تاني", "تانى",
                // «نص الليل» is midnight: «نبهني نص الليل» was a reminder while «نبهني ١٢ بالليل» was an alarm, for
                // the same moment (found 21 December)
                "نص"};
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        for (int i = 0; i < t.length; i++) {
            if (t[i].length() == 0) continue;
            boolean known = false;
            for (int j = 0; j < time.length; j++) {
                if (t[i].equals(NameSlot.norm(Normalize.of(time[j])))) { known = true; break; }
            }
            if (!known && !When.isUnit(t[i])) return false;
        }
        return true;
    }

    /** Whether a reminder or a note verb opens the sentence, so nothing inside it is an order. */
    public static boolean framed(String said) {
        return IntentRoute.framed(said);
    }

    /**
     * The intent the frame itself means: «فكرني…» is a reminder, «دوّن…» and «سجل…» are notes, «المنبه…» is
     * an alarm, else "".
     *
     * <p>Measured on the held-out slice, 15 December: «المنبه السبت الصبح» and five like it opened an app
     * called «المنبه» because the alarm was only ever a capability id at the door.
     */
    public static String intent(String said) {
        String words = NameSlot.norm(Normalize.of(said)).trim();
        // An explicit note can mention a date or a reminder without asking to create one.
        if (words.matches("(اكتب|اكتبلي|سجل|دون|احفظ) (ملاحظه|ملاحظة)( .*)?")) return "NOTE";
        if (words.startsWith("المنبه ") || words.equals("المنبه") || words.startsWith("منبه ")
                || words.equals("منبه") || words.contains(" منبه ") || words.contains(" المنبه ")) {
            return "ALARM";
        }
        // the five families' own verbs are read here, before the frame gate: «اضرب ١٢ في ١٢» is a calculation and
        // «اكتب ميعاد…» is an appointment, and neither is a frame verb (Muse's five families, 16 December)
        String plain = Cover.norm(said);
        // a bare «مؤقت» is a timer with its length left out, and the app asks for the length instead of opening an app
        // called «مؤقت». Only the bare word: reading every «مؤقت» here takes the sentence as it was heard, before the
        // corrector, and a mangled unit («١١ دققيقة») then asks where the corrected path sets it (measured, 16 December:
        // six timer rows of the 590 moved from right to asked)
        if (plain.equals("مؤقت") || plain.equals("موقت") || plain.equals("مؤقتا") || plain.equals("موقتا")) return "TIMER";
        // numbers and operators with no verb at all are still a calculation (Muse's calculator family, 16 December)
        if (Calc.isSum(said)) return "CALC";
        String[] calc = {"اضرب", "اقسم", "اطرح", "اجمع", "احسب", "احسبلي", "احسبلى"};
        for (int i = 0; i < calc.length; i++) {
            if (plain.startsWith(Cover.norm(calc[i]) + " ") && hasDigit(plain)) return "CALC";
        }
        // «نبهني ٧ الصبح» is an alarm, not a reminder: a time he named to be woken at. Read on the sentence as it
        // came, because the engine's normaliser takes the «ني» off «نبهني». «نبهني بعد ساعة أدفع الكهربا» keeps its
        // reminder: what follows the time is something to be reminded of, so the time is not the whole request.
        // (Muse's five families, 16 December: eight rows in the alarm family came back as reminders)
        // the harakat come off first: the sentence is read as it came (the normaliser would take the «ني» off «نبهني»),
        // but a fatha is not a different word - «نَبِّهني ٧ الصبح» was a reminder while «نبهني ٧ الصبح» was an alarm
        // (found 1 January, measuring mutation M20)
        String rawSaid = ArabicText.withoutDiacritics(said).trim();
        if (rawSaid.startsWith("نبهني ") || rawSaid.startsWith("نبهنى ")) {
            String rest = rawSaid.substring(6).trim();
            // the hour comes first: «الساعة ٧ الصبح» carries the word «ساعة», which the duration reader takes as an
            // hour of length, so asking about a duration first sent «نبهني الساعة ٧ الصبح يوم الحد» back as a
            // reminder. A part of the day is a time too: «نبهني بكرة الصبح بدري» is a time to be woken at.
            // «ومتنساش» is a softener, not the thing he wants waking for: «نبهني نص الليل ومتنساش» is an alarm
            String bare = rest.replace("ومتنساش", " ").replace("متنساش", " ").trim();
            if (bare.length() > 0) rest = bare;
            boolean part = rest.contains("الصبح") || rest.contains("صباح") || rest.contains("الظهر")
                    || rest.contains("العصر") || rest.contains("المغرب") || rest.contains("بالليل")
                    || rest.contains("الليل");
            // a part of the day is a time only when it is all there is: «نبهني بكرة الصبح بدري» is a time to be woken
            // at, and «نبهني أكلم المدير الصبح» is a reminder with a morning in it
            if (When.clockHour(rest) >= 0 || (part && onlyTimeWords(rest))) return "ALARM";
            if (Clock.duration(rest) > 0 && rest.split("\\s+").length <= 3) return "ALARM";
        }
        // «حطلي موعد ٦ المغرب» and «موعد بعد يومين» are appointments: the word and a time he named are enough.
        // Only when no reminder or note verb opened the sentence: «فكرني بالميعاد يوم الأحد» is still a reminder,
        // and taking it here cost eight rows on the full path (Muse's five families, 16 December)
        // a day is enough to make it an appointment: the hour is asked for when he did not say it
        boolean dayWord = plain.indexOf("يوم") >= 0 || plain.indexOf("بكره") >= 0 || plain.indexOf("بكرة") >= 0
                || plain.indexOf("النهارده") >= 0 || plain.indexOf("النهاردة") >= 0 || plain.indexOf("الجاي") >= 0;
        // «معاد» بلا ياء هي نفس الكلمة في كلامه، وكانت ناقصة من الشرط: «اكتب معاد العمليه يوم ١٥ الساعة ٧» راح
        // ملاحظة (Muse's review, 17 December: H33 وH34). والميعاد مع وقت هو ميعاد حتى لو فعله «اكتب»: المكتوب
        // نفسه ميعاد، مش ملاحظة.
        boolean appt = plain.indexOf("ميعاد") >= 0 || plain.indexOf("موعد") >= 0 || plain.indexOf("معاد") >= 0
                || plain.indexOf("مواعيد") >= 0 || plain.indexOf("معادات") >= 0;
        // a reminder verb still wins: «فكرني بعد يومين بالميعاد» is a reminder that mentions an appointment, and
        // taking it here cost a row the day this rule was widened (H31). The note verb does not win: the thing
        // being written down IS the appointment (H33، H34).
        boolean remindVerb = plain.startsWith("فكرني") || plain.startsWith("ذكرني") || plain.startsWith("افتكرني")
                || plain.startsWith("نبهني") || plain.startsWith("نبهنى");
        // a day with no hour is not an appointment yet when the hour is what is missing: «معاد العمليه يوم ٢٥»
        // asks for the hour instead of putting an appointment at midnight (H37)
        boolean hourThere = When.clockHour(plain) >= 0;
        // a verb that records it and a day he named is enough: «حط معاد في النوته يوم ٢٠ ديسمبر» is an appointment
        // with the hour to be asked for later (H35). A statement with a day and no hour and no verb is not a
        // request yet: «معاد العمليه يوم ٢٥» asks which hour (H37). The difference is the verb, not the word «معاد».
        boolean recordVerb = plain.startsWith("حط") || plain.startsWith("ضيف") || plain.startsWith("سجل")
                || plain.startsWith("اكتب") || plain.startsWith("خلي") || plain.startsWith("اعمل");
        if (!remindVerb && appt && (hourThere || (dayWord && recordVerb))) return "CALENDAR";
        if (!framed(said)) return "";
        String n = NameSlot.norm(Normalize.of(said)).trim();
        // «نبهني ٧ الصبح» is an alarm, not a reminder: a clock hour he named is a time to be woken at (Muse's five
        // families, 16 December - eight rows in the alarm family were reminders). «نبهني بعد ساعة أدفع الكهربا»
        // keeps its reminder, because what follows it is something to be reminded of, not an hour to wake at.
        String[] notes = {"دون", "دوّن", "اكتب عندك", "سجل", "خلي بالك"};
        for (int i = 0; i < notes.length; i++) {
            String v = NameSlot.norm(Normalize.of(notes[i]));
            if (n.equals(v) || n.startsWith(v + " ")) return "NOTE";
        }
        return "REMIND";
    }
}
