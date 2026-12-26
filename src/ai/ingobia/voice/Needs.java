package ai.ingobia.voice;

/**
 * What it says when it heard him and did not understand: a question, never silence.
 *
 * <p>Silence is the worst answer this app can give. He says «افتحه» and nothing happens, so he cannot tell
 * whether it heard him, misunderstood him, or died — and a man who cannot tell stops using the thing. A question
 * costs him one word and tells him the app is alive and listening.
 *
 * <p>So every sentence it heard and did not understand gets a question, and the question names the one thing
 * missing when the verb says which thing that is: «كلمه» asks who, «افتحه» asks what, «ابعتله» asks who and what,
 * an alarm with no time asks what time. When the verb says nothing, it says it did not understand and asks him to
 * say it again in his own words — which is still an answer, and still not silence.
 */
public final class Needs {

    /** The last resort, when the sentence names no verb it knows. */
    public static final String GENERIC = "مفهمتش — قولها تاني بكلامك";

    /** Every word that opens a request the app knows, so a sentence carrying one is never read as a bare name. */
    static final java.util.Set<String> VERB_WORDS = new java.util.HashSet<String>(java.util.Arrays.asList(
            "كلم", "كلمه", "كلمها", "كلمهم", "اتصل", "رن", "كلمني", "ابعت", "ابعث", "ابعتله", "ابعتلها", "ارسل",
            "رسالة", "رساله", "افتح", "افتحه", "افتحها", "افتحلي", "شغل", "شغله", "شغلها", "وريني", "ورينى",
            "دور", "ابحث", "بحث", "نبهني", "نبهنى", "فكرني", "فكرنى", "ذكرني", "افتكرني", "اكتب", "سجل", "سجلها",
            "احسب", "احسبلي", "كام", "اضرب", "اقسم", "اطرح", "اجمع", "حط", "حطلي", "ضيف", "ضيفلي", "زود", "نزل",
            "علي", "وطي", "اقفل", "طفي", "قول", "قوله", "روح", "هات", "جيب", "اعمل", "الغي", "الغى",
            // the past forms: he says «بعت» and «بعتت» for the same request, and without them «عايز ابعت واتس لـهدير»
            // was read as a program called «بعت واتساب لهدير» (main, 25 December, found by the question sweep)
            "بعت", "بعتت", "بعتله", "بعتلها", "بعتلهم", "بعته", "بعتتله"));

    /**
     * The words that make a short sentence a sentence rather than a name: times, pronouns, the softeners he opens with,
     * the adjectives he answers with. «الجو حر النهاردة» is three words with no verb and it is not a program; «سي أي
     * بي» is three words and it is. The list is what separates them, and it is deliberately short and Arabic - a name
     * that happens to be an Arabic common word is the phone's to find, and the phone is asked before this line runs.
     */
    static final java.util.Set<String> SENTENCE_WORDS = new java.util.HashSet<String>(java.util.Arrays.asList(
            "الجو", "جو", "حر", "برد", "النهاردة", "النهارده", "انهارده", "بكرة", "بكره", "امبارح", "دلوقتي", "دلوقتى",
            "قوي", "قوى", "شوية", "شويه", "خالص", "اوي", "جدا", "لسه", "خلاص", "معلش", "ممكن", "عايز", "عايزة",
            "محتاج", "محتاجة", "في", "على", "علي", "من", "عن", "ان", "اني", "انه", "انها", "هو", "هي", "انا", "احنا",
            "انت", "حاضر", "تمام", "ماشي", "الصبح", "الضهر", "الظهر", "المغرب", "بالليل", "بليل", "العصر", "الفجر",
            "امتى", "امتي", "فين", "ليه", "ازاي", "ايه", "إيه", "كده", "كدا", "ده", "دي", "اللي", "الذي", "ولا", "او",
            "أو", "و", "بس", "بعد", "قبل", "النهاردة", "الليل", "النهار"));

    private Needs() { }

    /** Personal questions cannot be answered by a public search or by guessing what's in his calendar. */
    public static String personalQuestion(String said) {
        String n = NameSlot.norm(Normalize.of(said == null ? "" : said)).trim();
        // Match the whole question, not the noun inside a public lookup: «فين أقرب محل مفاتيح» stays a search.
        if (n.matches("فين (المفاتيح|مفاتيحي|العربيه|عربيتي|المحفظه|محفظتي|الشاحن|شاحني|فلوسي)( بتاعتي| بتاعي)?"))
            return "مش عارف مكان الحاجة دي. لو كنت كاتب مكانها، قوللي «اقرا الملاحظات».";
        if (n.matches("امت[ىي] (الاجتماع|الامتحان|معادنا|ميعادنا|ميعاد الدكتور|معاد الدكتور)"))
            return "مش عارف ميعادها. لو كنت مسجلها في التقويم، بص عليه.";
        return "";
    }

    /** The question for a sentence it heard and could not understand. Never empty. */
    public static String ask(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return "ماسمعتش حاجة — قولها تاني";
        String[] t = words(s);
        boolean call = has(t, "كلم", "كلمه", "كلمها", "كلمهم", "اتصل", "رن", "كلمني");
        // the past forms are the same request: «عايز ابعت واتس لـهدير» and «بعت واتس لهدير» are one send, and without
        // them the sentence fell to «مفهمتش» while a name and a verb were both in it (25 December)
        boolean send = has(t, "ابعت", "ابعث", "ابعتله", "ابعتلها", "ارسل", "رسالة", "بعت", "بعتت", "بعتله", "بعتلها");
        boolean open = has(t, "افتح", "افتحه", "افتحها", "افتحلي", "شغل", "شغله", "شغلها", "وريني");
        boolean search = has(t, "دور", "ابحث", "بحث");
        boolean alarm = has(t, "منبه", "نبهني", "صحيني", "صحيلي", "اصحى", "أصحى", "نبه");
        boolean remind = has(t, "فكرني", "ذكرني", "افتكرني");
        boolean note = has(t, "اكتب", "سجل", "سجلها");
        boolean calc = has(t, "احسب", "احسبلي", "كام", "اضرب", "اقسم", "اطرح", "اجمع");
        boolean post = has(t, "بوست", "حالة");
        // the corpus holds the same verbs with a doubled or missing letter («شغلليها»، «تصحينني»، «تذرني»، «احسلي»)
        // and a pronoun that names nobody («قولهم اني جاي»): the word is matched by its start, not only whole
        boolean put = has(t, "حط") || starts(t, "حطلي", "حطلي");
        boolean told = starts(t, "قول", "قلو");
        call = call || starts(t, "كلم", "اتصل", "رن");
        send = send || starts(t, "ابعت", "ابعث", "ارسل", "رسال", "بعت");
        open = open || starts(t, "افتح", "شغل", "ورين");
        search = search || starts(t, "دور", "ابحث");
        alarm = alarm || starts(t, "نبه", "منبه", "صح", "تصح", "اصح", "أصح");
        remind = remind || starts(t, "فكر", "ذكر", "تذر", "افتكر");
        note = note || starts(t, "اكتب", "سجل");
        calc = calc || starts(t, "احس", "احسب", "اضرب", "اقسم", "اطرح", "اجمع");
        if (call) return "أكلم مين؟";
        // THE QUESTION NAMES WHAT IS MISSING, NOT BOTH HALVES (26 December): «ممكن تبعت لطارق رسالة» names طارق, and the
        // app asked «أبعت لمين، وأقول إيه؟» - a question about a person the sentence already gave. The reader's own
        // answer decides which half is missing, so the two can never disagree.
        if (send) {
            Command c = CommandParser.parse(s);
            boolean noOne = c == null || Actions.askForMissing(Action.SEND, c.target).length() > 0;
            boolean noWords = c == null || c.text == null || c.text.trim().length() == 0;
            // AND IT SAYS WHO IT UNDERSTOOD (main, 26 December): «أبعت إيه؟» alone leaves him guessing whether the
            // name landed, so the question says it back - «أبعت إيه لطارق؟».
            if (!noOne && noWords) return "أبعت إيه ل" + c.target.trim() + "؟";
            if (noOne && !noWords) return "أبعت لمين؟";
            return "أبعت لمين، وأقول إيه؟";
        }
        // the day he named belongs in the question: «صحيني يوم الأربع الصبح» was answered «المنبه الساعة كام؟» while
        // «نبهني يوم الأربع الصبح» set Wednesday at eight, so the same words got two different answers by the verb
        // he opened them with (swept 20 December, every wake and alarm verb)
        if (alarm) {
            // a day with a part of the day is a time he gave («يوم الأربع الصبح»), so the question names it back; a day
            // on its own still asks the hour (the ruling NeedsTest holds for «الأحد الجاي»)
            String day = When.dayWord(said);
            if (day.length() > 0 && Clock.hasDayPart(NameSlot.norm(said))) {
                // the hour of the part HE said, not a fixed eight: «صحيني يوم الأربع بالليل» was answered «أصحيك
                // الأربع الساعة ٨ الصبح؟» (parent, 20 December) - the question puts words in his mouth
                int h = When.dayPartHour(said);
                String part = Clock.dayPartWord(NameSlot.norm(said));
                if (h > 0 && part.length() > 0) {
                    return "أصحيك " + day + " الساعة " + Calc.toArabicDigits(String.valueOf(h)) + " " + part + "؟";
                }
            }
            return "المنبه الساعة كام؟";
        }
        if (remind) return "أفكرك بإيه، وإمتى؟";
        if (calc) return "أحسب إيه؟";
        if (note) return "أكتب إيه؟";
        if (post) return "أنشر إيه، وفين؟";
        if (search) return "أدور على إيه؟";
        if (has(t, "روح", "اذهب", "سافر")) return "أروح فين؟";
        if (has(t, "هات", "جيب", "جيبلي")) return "أجيب إيه؟";
        if (has(t, "اعمل", "اعملها", "اعملي", "سوي")) return "أعمل إيه؟";
        if (put) return "أحط إيه؟";
        if (open) {
            // the app he named is worth saying back: «أفتح إيه في التليجرام؟» is a question he can answer with one
            // word, where «أفتح إيه؟» makes him say the whole sentence again (measured 20 December, 176 of 1104)
            String app = namedApp(t);
            if (app.length() > 0) return "أفتح إيه في " + app + "؟";
            return "أفتح إيه؟";
        }
        if (told) {
            // the person he named is the one to tell: «... إن محمود قال لي إنه هيتأخر، قوله» was answered «أقوله لمين؟»
            // although محمود was in the sentence (owner's seventh set, V03, 20 December). The question asks the part
            // that is actually missing - what to say - and names him back in his own words.
            String who = toldWho(t);
            if (who.length() > 0) return "أقول ل" + who + " إيه؟";
            return "أقوله لمين؟";
        }
        // A BARE NAME IS A PROGRAM WE COULD NOT FIND, AND THE APP SAYS WHICH ONE (main, 23 December). «سي أي بي» and
        // «كول اوف ديوتي» were answered «مفهمتش — قولها تاني بكلامك», which tells him nothing he can act on and asks
        // him to repeat a sentence the app heard perfectly. The line names what it looked for, in the same words the
        // open path already uses (PlanRun), so he knows whether to say the name differently or stop asking for it.
        String bare = bareName(s);
        if (bare.length() > 0) {
            // A QUESTION, NOT A CLAIM (main, 25 December): «مش لاقي برنامج اسمه «كلام ملوش معنى»» tells him the app
            // understood him to be naming a program. The phrase passed the shape test, so the app asks about it and
            // keeps the name: an explicit «أيوه» opens it through the same path a spoken sentence takes, and the
            // line that says it cannot find the name comes then, as an answer to his yes.
            AppAsk.offer(bare, System.currentTimeMillis());
            return "تقصد برنامج اسمه «" + bare + "»؟";
        }
        return GENERIC;
    }

    /**
     * The sentence when it is only a name: one to three words, no verb the app knows, and not one of the words that
     * stand in for a name. Empty otherwise, so every sentence that does carry a verb keeps its own question.
     */
    public static String bareName(String said) {
        String s = NameSlot.norm(Normalize.of(said == null ? "" : said)).trim();
        if (s.length() == 0) return "";
        String[] w = s.split("\\s+");
        if (w.length > 3) return "";
        for (int i = 0; i < Actions.GENERIC_TARGETS.length; i++) {
            if (s.equals(NameSlot.norm(Normalize.of(Actions.GENERIC_TARGETS[i])).trim())) return "";
        }
        // A VERB IN FRONT IS A COMMAND, NOT A NAME (main, 26 December): «اطفي الوضع الصامت» is a device command and
        // the app asked «تقصد برنامج اسمه «اطفي الوضع الصامت»؟» - 120 of the 163 name questions the sweep found
        // were a command verb in front of a thing in the phone. One rule over the app's own verb tables, not a list
        // of the bad words: a phrase that opens with a command verb, or that names something the phone's own table
        // names, is never a program's name.
        for (int i = 0; i < Utilities.LEAD.length; i++) {
            if (w[0].equals(NameSlot.norm(Normalize.of(Utilities.LEAD[i])).trim())) return "";
        }
        for (int i = 0; i < Utilities.ON_VERB.length; i++) {
            if (w[0].equals(NameSlot.norm(Normalize.of(Utilities.ON_VERB[i])).trim())) return "";
        }
        for (int i = 0; i < Utilities.OFF_VERB.length; i++) {
            if (w[0].equals(NameSlot.norm(Normalize.of(Utilities.OFF_VERB[i])).trim())) return "";
        }
        // A WORD THE APP ALREADY READS IS NOT A NAME (main, 26 December): a time («نص ساعة»، «يوم الحد»)، a pronoun
        // («اكلمه»، «اقولهم») and an English command («open»، «search») each have a reader in the app, and none of
        // them is a program to ask about. The readers are asked, not a list of the bad words.
        if (Clock.duration(s) > 0 || NextTime.has(s)) return "";
        if (When.dayWord(s).length() > 0) return "";
        if (PronounTarget.isPronounWord(s)) return "";
        if (Say.looksLikeCommand(s)) return "";
        // AND A SENTENCE THE APP ALREADY READS AS TALK IS NOT A NAME (main, 26 December, the third of the three:
        // «جملة مش أمر» gets a reply or «مش فاهم»، and never the program question). Talk.declarative is the app's
        // own reader for «هو بيحكي عن نفسه» - «ماما قالتلي أكلمك»، «نسيت اكلم محمود» - and the ask path was not
        // asking it.
        if (Talk.declarative(s)) return "";
        for (int i = 0; i < w.length; i++) {
            if (VERB_WORDS.contains(w[i])) return "";
            // a word that makes the phrase a sentence rather than a name: «الجو حر النهاردة» is not a program
            if (SENTENCE_WORDS.contains(w[i])) return "";
            // A FUNCTION WORD IS THE MARK OF A SENTENCE (main, 25 December): «كلام ملوش معنى» is three words, none of
            // them a verb, and answering it with «مش لاقي برنامج اسمه كلام ملوش معنى» tells him the app thought he was
            // naming a program. A phrase carrying a preposition, a pronoun or a word like «ملوش» is what he said, not
            // a name, and it goes to «مفهمتش» with nothing named.
            for (int k = 0; k < NOT_A_NAME.length; k++) if (NOT_A_NAME[k].equals(w[i])) return "";
            // a word the phone's own table names is a thing in the phone, not a program: «البيانات»، «الصوت»
            if (Utilities.names(w[i])) return "";
        }
        return said.trim();
    }

    /** The app he named, when the phone's own table knows it: the name as he said it, never a translation. */
    private static String namedApp(String[] t) {
        try {
            if (!KnownApps.loaded()) return "";
            // one window rule, in KnownApps: the same search Signal and the open route use (25 December)
            for (int i = 0; i < t.length; i++) {
                String found = KnownApps.namedFrom(t, i);
                if (found.length() > 0) return found;
            }
        } catch (Throwable ignored) { }
        return "";
    }

    /** Words that follow «إن» and are nobody's name: the pronoun, the day, what he is saying. */
    /**
     * THE WORDS THAT ARE NEVER A NAME (main, 25 December). One list, used by both rules that have to tell a name from
     * a sentence: the pronoun rule after «إن» (toldWho) and the bare-name rule (bareName). It is pronouns, the
     * prepositions, and the words that carry a sentence's grammar - a phrase made of these is a sentence he said, and
     * a phrase with none of them can be a name.
     */
    private static final String[] NOT_A_NAME = {"انا", "انت", "انتي", "هو", "هي", "احنا", "هم", "انه", "انها",
        "انهم", "لي", "ليه", "لها", "لهم", "ده", "دي", "كوه", "كده", "بكره", "النهارده", "وصلت", "جاي", "هيتاخر",
        "معلش", "يعني", "كنت", "عايز", "عايزه", "اقولك", "بقولك", "الموضوع", "الكلام",
        // the prepositions: «من»، «على»، «في» carry a relation, never a name
        "من", "على", "علي", "في", "عن", "مع", "الى", "إلى", "لحد", "عند", "بعد", "قبل", "زي", "ولا", "او", "أو",
        // and the words that make a phrase a sentence rather than a name
        "مش", "ملوش", "مالهاش", "ماله", "بتاع", "بتاعة", "حاجة", "كلام", "معنى", "فيه", "فيها", "كان", "كانت",
        "بقى", "بقت", "لسه", "خلاص", "تاني", "تانى", "جدا", "قوي", "شوية", "معلش"};

    /** The person after «إن» in a sentence that asks him to tell somebody: «إن محمود قال لي … قوله». */
    private static String toldWho(String[] t) {
        for (int i = 0; i + 1 < t.length; i++) {
            if (!"ان".equals(t[i])) continue;
            String w = t[i + 1];
            if (w.length() < 3) continue;
            boolean no = false;
            for (int k = 0; k < NOT_A_NAME.length; k++) if (NOT_A_NAME[k].equals(w)) no = true;
            if (no) continue;
            return w;
        }
        return "";
    }

    /** True when the question names a specific missing thing, rather than the last resort. */
    public static boolean specific(String question) {
        return question != null && question.length() > 0 && !GENERIC.equals(question);
    }

    /** True when one of the sentence's words starts with any of these: the verb with its letters stretched or dropped. */
    private static boolean starts(String[] t, String... pre) {
        for (String w : t) {
            // «النبه» carries the article and still names the verb
            String bare = w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
            for (String p : pre) {
                if (w.length() >= p.length() + 1 && w.startsWith(p)) return true;
                if (bare.length() >= p.length() && bare.startsWith(p)) return true;
            }
        }
        return false;
    }

    private static String[] words(String s) {
        String n = NameSlot.norm(Normalize.of(s));
        return n.length() == 0 ? new String[0] : n.split("\\s+");
    }

    private static boolean has(String[] tokens, String... wanted) {
        for (int i = 0; i < tokens.length; i++) {
            for (int j = 0; j < wanted.length; j++) {
                if (tokens[i].equals(NameSlot.norm(Normalize.of(wanted[j])))) return true;
            }
        }
        return false;
    }
}
