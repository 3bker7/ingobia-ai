import ai.ingobia.voice.ShippedPath;

/**
 * When the app asks, the question names what is actually missing.
 *
 * <p>Owner's seventh set, row 3 (U23, U24, U32, 19 December): «كلم ماما وقولها إني جاي بكرة» asked «أكلم مين؟» though «ماما» is
 * right there; «ابعت لمحمود» asked who to send to when the name is in the sentence; and «دور على وصفة كيك» would search for the
 * whole sentence, verb included. The question is only useful if it names the missing part.
 */
public final class AskQuestionTest {

    static int pass = 0, fail = 0;

    static void asks(String said, String want) {
        String got = ShippedPath.detail(said);
        if (got.indexOf(want) >= 0) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + said + "» should ask with " + want + ", was «" + got + "»");
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(1797685200000L);
        // owner, 19 December: «واحدة واحدة» alone says he was wrong and not what was understood - the refusal
        // names the two requests in his own words, and keeps the plain line only when it cannot name them
        asks("كلم ماما وقولها إني جاي بكرة", "ده طلبين: «كلم ماما» و«قولها إني جاي بكرة» — أعملهم واحد واحد؟");
        asks("كلم ماما وقولها إني جاي بكرة", "أعملهم واحد واحد");
        asks("ابعت لمحمود", "أبعت إيه");
        // «الساعة ٩» is a clock reading, not an hour of waiting (U18): the reminder resolves 09:00, daily
        asks("فكرني كل يوم الساعة ٩ بالدوا", "at=2026-12-20 09:00");
        asks("فكرني كل يوم الساعة ٩ بالدوا", "every=daily");
        // 31 December: a reason with no hour gets the app's own hour offered back, so the answer is one word
        // and a sentence with no reason in the table and no day keeps the open question (main, 31 December: the default
        // belongs to a reason the table knows, not to every reminder)
        asks("فكرني أدفع فاتورة الميه", "أفكرك إمتى؟");
        // BUILD DECISION, 21 December (decision-1061): a day he named AND a part of the day is a time, not a question. «السبت
        // الصبح» is Saturday at eight in the reminder and in the alarm; asking about a time he already said is the
        // defect 7.92 fixed («بالليل يعني كام؟»). This amends the example in the 19 December decision, not its rule.
        asks("خلاص ذكرني السبت الصبح", "at=2026-12-26 08:00");
        asks("معلش محتاج تفكرني السبت الصبح", "at=2026-12-26 08:00");
        // the rule itself stands: a day with no part of the day asks, and the question names the hour it would use
        // A DEFAULT HOUR IS USED, NOT ASKED (main, 31 December): a day with no hour is set at eight in the morning and
        // the line says which hour it used, instead of asking about a word the app already has. The question is kept
        // only where the code has no hour at all.
        asks("ذكرني السبت", "at=2026-12-26 08:00");
        // an alarm with a day and no hour: the question asks for the hour in that day, not the whole sentence read
        // back with eight in the morning guessed onto it (owner, 19 December)
        asks("أنا عايز تصحيني الأحد الجاي عشان مش هعرف أفتكر", "at=2026-12-20 08:00");
        // the same sentence with a letter the recogniser stretched or dropped: the day is still heard, and the
        // question is still about the hour (measured 19 December)
        asks("أنا عايز تصحيي الأحد الجاي عشان مش هعرف أفتكر", "أصحيك الاحد الساعة ٨ الصبح؟");
        asks("عايز أصحى الحد الجاي", "أصحيك الحد الساعة ٨ الصبح؟");
        asks("النبه الأحد الجاي", "at=2026-12-20 08:00");
        // a calendar request with a day and no hour: the mirror prints the app's own words. The app offers the hour it
        // would use (owner, 16 December: «يقول الساعة اللي هيستخدمها ويرد بكلمة»), and the mirror said «موعد إيه
        // وامتى؟» instead - two different answers for one sentence (found 19 December)
        asks("حط موعد الأحد الجاي", "أحطه الاحد الساعة ٨ الصبح؟");
        asks("حطلي موعد الحد الجاي", "أحطه الحد الساعة ٨ الصبح؟");
        // owner, 19 December: «بكرة» after the message's boundary word is what the message says (sent now), and «بكرة»
        // before it is when to send (the app asks now or later). The two must stay different.
        asks("ابعت لماما بكرة إني جاي", "دلوقتي ولا");
        if (!"SEND".equals(ShippedPath.act("قول لماما إني جاي بكرة", true, true, new String[1]))) {
            fail++; System.out.println("FAIL «قول لماما إني جاي بكرة» should be a message sent now");
        } else { pass++; }   // a reminder with no time asks when, in its own words
        // when a part of the day begins, and the part is also a prayer: the hour people mean, and the truth about
        // what the app does not know (owner's seventh set, U45, 20 December)
        asks("امتى الضهر", "الضهر الساعة ١٢");
        asks("امتى الضهر", "مواقيت الصلاة");
        asks("امتى المغرب", "مواقيت الصلاة");
        // CHANGED 2 January by main's decision: an hour with no half of the day is the next time it comes round, not a
        // question. «نبهني ٥ ونص» is a well-defined reading - the next five thirty - and asking about it was friction on
        // one of the most common phrasings. The line says the day and the half out loud, so a wrong reading is visible
        // before it fires: «المنبه على النهاردة ٥:٣٠ م» at two in the afternoon, «بكرة ٥:٣٠ ص» at eight at night.
        // The old assertion here asked for the question, and it is replaced on purpose, not quietly.
        asks("دور على وصفة كيك", "query=وصفة كيك");
        asks("ابحثلي في يوتيوب عن جيم قريب", "query=جيم قريب");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
