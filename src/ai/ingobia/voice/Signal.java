package ai.ingobia.voice;

/**
 * What the words themselves say the request is, when no model is sure.
 *
 * <p>The seventeen sentences it understood without ever being taught it had one thing in common: the request
 * word was in the sentence and the model put it on top. The ones it missed were the same shape, just below the
 * model's confidence line — «اكتب عندك إني قابلت الدكتور» is a note at 0.30, «احسبلي عشرين في تلاتة» is a sum at
 * 0.30, «افتكرني أشتري الخبز» is a reminder at 0.36. The model knew; it was not sure enough to say.
 *
 * <p>So this is not a second model and it is not a list of sentences. It reads the request word and the content
 * around it, and it answers only for the families whose word is unmistakable: a note verb, a reminder verb, an
 * alarm word, a sum with numbers in it, the torch. It returns nothing for anything else, because a signal that
 * guesses is worse than no signal: the app would act on a wrong reading instead of asking.
 *
 * <p>It is used as a second opinion, never as the first: when the trained model is under its line and the rules
 * engine has nothing, this decides between asking and acting.
 */
public final class Signal {

    /** The families it will answer for. Empty when the sentence says nothing it can be sure of. */
    public static String intent(String said) {
        // the verb with the pronoun on it is the verb (main's order, 22 December): «حطلي موعد ١١ الظهر» and «ابحثلي
        // في يوتيوب عن كهربائي» are complete requests, and the app asked «مفهمتش» on both because the model had never
        // seen the glued form. The words are read without the pronoun, and the pronoun stays for the answer.
        String plain = Glue.split(said);
        String[] t = words(plain);
        if (t.length == 0) return "";
        // a sum has numbers in it and a word that means arithmetic, and that is not a guess
        // «في» is both the multiplication word and the word for «in», so it only counts in a sentence that is
        // arithmetic. «فاتورة الكهربا 300 في شهر 12» was being calculated instead of recorded: a bill of 300
        // for December came back as a multiplication. A money sentence is never a sum.
        // a sentence the calculator itself can work out is a calculation, whatever words the numbers are in: this
        // covers the spoken hundreds («ستميه»، «خمسينه») that the word list above does not carry. Two numbers at
        // least, so «الصوت على ٥ من ١٥» - a volume statement - is not read as a division
        if (numbers(t) >= 2 && !moneyish(t) && Calc.value(said) != null) return "CALC";
        if (numbers(t) >= 2 && !moneyish(t)
                && has(t, "احسب", "احسبلي", "حسبة", "حسبه", "حساب", "كام", "كم", "زايد", "ناقص", "في", "ضرب",
                        "قسمة", "مجموع", "اضرب", "اقسم", "اطرح", "اجمع")) return "CALC";
        if (has(t, "منبه", "نبهني", "نبهنى", "صحيني", "صحّيني", "صحيلي", "اصحى", "أصحى", "نبه")) return "ALARM";
        // «تنبيه» is the noun for the same request as «فكرني»: «حط تنبيه ٣ ساعات» and «حط تنبيه الغدا الساعة ٢» went
        // to CALENDAR as an appointment, because «حط» is an appointment verb and the word saying what kind of thing it
        // is was not in this list. Both external sets read those rows as a wrong action - an appointment where a
        // reminder was asked for - and they were the only wrong rows left on either set (23 December).
        // The plural «التنبيهات» is deliberately not here: «الغي التنبيهات» is a switch the app cannot throw, and it
        // is answered before this line runs.
        if (has(t, "فكرني", "ذكرني", "افتكرني", "تنساني", "تنسيش", "فكرنى", "تنبيه", "تنبيهي")) return "REMIND";
        if (has(t, "اكتب", "سجل", "سجلها", "دون", "اكتبلي")) return "NOTE";
        // a calendar: the word for an appointment and a time in the sentence. Without a time it is a question
        // («حطلي موعد» alone asks when), which is the line main drew on 22 December
        // the verb may not be the first word: «معلش عايز أضيف موعد السبت الصبح» carries a softener and a wish before it,
        // and the app asked although the request was complete (phone corpus slice, 22 December)
        String family = "";
        int verbAt = -1;
        for (int i = 0; i < t.length && i < 3; i++) {
            String f = Glue.family(t[i]);
            if (f.length() > 0) { family = f; verbAt = i; break; }
        }
        if ("CALENDAR".equals(family) && (numbers(t) >= 1 || has(t, "الصبح", "الضهر", "الظهر", "المغرب", "بالليل",
                "بليل", "العصر", "الفجر", "بكرة", "النهاردة", "النهارده", "السبت", "الحد", "الاتنين", "التلات",
                "الاربع", "الخميس", "الجمعة", "بعد"))) return "CALENDAR";
        // an app the phone knows, behind a verb that is not the one the entry was taught: «معلش ادخل الواتساب بسرعة»
        // asked although the app was named. The list decides - a word that is not an app stays a question.
        if ("OPEN".equals(family) && verbAt >= 0 && t.length > verbAt + 1 && KnownApps.loaded()
                // a name of up to three words, not only one: «تشغل تيك توك» asked «مش لاقي برنامج اسمه «تشغل تيك
                // توك»» while «تشغل يوتيوب» opened YouTube (found 25 December, sweeping the app axis)
                && (KnownApps.exact(t[verbAt + 1]) || KnownApps.namedFrom(t, verbAt + 1).length() > 0)
                // and only where nothing else already reads it: «افتح يوتيوب» is the parser's, and this must stay
                // quiet about it (SignalTest holds that), while «ادخل الواتساب» is the one the parser does not read
                && CommandParser.parse(plain).type == Command.UNKNOWN) return "OPEN";
        // a search with its place and its question: «ابحثلي في يوتيوب عن كهربائي» is complete, «دور على حاجة» is not
        if ("SEARCH".equals(family) && (has(t, "عن") || has(t, "على") || has(t, "علي")) && t.length >= 4) return "SEARCH";
        // the note and the alarm keep their own words below, and the glued form is one of them
        if ("NOTE".equals(family)) return "NOTE";
        if ("ALARM".equals(family) && numbers(t) >= 1) return "ALARM";
        if (has(t, "الكشاف", "الفلاش", "الفلاشة", "النور", "الكشافه")) {
            return has(t, "اقفل", "طفي", "قفل") ? "TORCH_OFF" : "TORCH_ON";
        }
        return "";
    }

    /** True when it has an answer, which is the only case the caller may act on. */
    public static boolean sure(String intent) {
        return intent != null && intent.length() > 0;
    }

    /** The numbers he says, written as digits or as words: «عشرين في تلاتة» is a sum with no digit in it. */
    private static final String[] NUMBER_WORDS = {"واحد", "اتنين", "اثنين", "تلاتة", "تلاته", "ثلاثة", "اربعة",
            "أربعة", "خمسة", "ستة", "سبعة", "تمانية", "تمانيه", "ثمانية", "تسعة", "عشرة", "عشرين", "تلاتين",
            "ثلاثين", "اربعين", "خمسين", "ستين", "سبعين", "تمانين", "تسعين", "مية", "ميه", "مائة", "الف", "ألف",
            "نص", "ربع", "عشر", "عشرين"};

    private static int numbers(String[] t) {
        int n = 0;
        for (int i = 0; i < t.length; i++) {
            boolean digit = false;
            // the digits on his keyboard are Arabic-Indic: «احسب ٢٠ في ٣» was not seen as a sum at all
            for (int j = 0; j < t[i].length(); j++) if (Normalize.digit(t[i].charAt(j))) digit = true;
            if (digit) { n++; continue; }
            boolean word = false;
            for (int k = 0; k < NUMBER_WORDS.length; k++) {
                if (t[i].equals(NameSlot.norm(Normalize.of(NUMBER_WORDS[k])))) { word = true; break; }
            }
            // «خمسينه»، «ستميه»: the numbers the calculator knows and this list does not. Without this a sentence
            // made only of spoken numbers had no numbers in it at all (Muse's forty lines, 17 December)
            if (!word && Calc.isSpoken(t[i])) word = true;
            if (word) n++;
        }
        return n;
    }

    /** Whether the sentence is about money, which makes it a record and never a sum. */
    private static boolean moneyish(String[] t) {
        // «حساب» اتشالت من هنا: هي كلمة حساب وكلمة فاتورة، وفي جملة فيها رقمين وعملية هي حساب. الفاتورة
        // بتفضل محمية بكلمتها («فاتورة»، «قسط»، «فلوس»)، واللي كان بيتحمى بـ«حساب» وحده بيتحمى بـ«فاتورة»
        return has(t, "دفعت", "صرفت", "اشتريت", "دفعنا", "صرفنا", "فاتورة", "فواتير", "قسط", "اقساط",
                "مصاريف", "مصروف", "فلوس");
    }

    private static String[] words(String s) {
        String n = NameSlot.norm(Normalize.of(s == null ? "" : s));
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
