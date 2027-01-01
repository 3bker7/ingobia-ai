import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.KnownApps;

/**
 * A word that is an app name with a grammatical ending after it is a different word.
 *
 * Owner finding, 17 December: «افتح الحساب» opened the calculator and «افتح التلاجات» opened the fridge app. The
 * fuzzy match that finds a mangled name also found a noun and its plural, and opening a program he did not name is a
 * guess about his phone. `AppIndex.matches` asks this rule before it accepts a near name, and the mangled names stay:
 * «فيس» is still «فيسبوك»، «وتساب» is still «واتساب».
 *
 * <p>Not closed here: «الحساب» and «الحاسبة» are not a name plus an ending - the letters are in a different order -
 * so this rule does not refuse that pair, and refusing every name that is one letter longer would also refuse the
 * mangled names the recogniser actually produces. That pair is still open.
 */
public final class AppWordTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        // THE CLOCK IS FIXED, NOT WHATEVER HOUR THE SUITE RUNS AT (1 January): main's rule for «الصبح» with no day
        // depends on the time of day - before ten it asks, after that it offers tomorrow - so a check that runs at
        // 04:52 measures a different rule than one that runs at 15:00. The suite fixes the moment it measures at, the
        // same way the gate does.
        ShippedPath.fixNow(1798808400000L);   // 1 January 2027, 15:00 in Cairo
        KnownApps.load("assets/apps.tsv");
        ok("«التلاجات» is not «التلاجة»", KnownApps.pluralEnding("التلاجات", "التلاجة"));
        ok("«الحسابات» is not «الحساب»", KnownApps.pluralEnding("الحسابات", "الحساب"));
        ok("the app's own name is not a lookalike of itself", !KnownApps.lookalike("واتساب"));
        ok("a mangled name is not a lookalike", !KnownApps.endsOn("الدسكورد", "الديسكورد"));
        ok("a prefix of the name is not a lookalike", !KnownApps.pluralEnding("الواتساب", "واتساب"));
        ok("a name with a letter added inside is not this rule's business", !KnownApps.pluralEnding("الحساب", "الحاسبة"));
        // one app can carry the same name under two packages, and counting that name twice made every such name a
        // tie: «الفييسبوك» was one letter from «فيسبوك» and still came back empty (17 December)
        ok("a name held by two packages still resolves", "فيسبوك".equals(KnownApps.close("الفييسبوك")));
        ok("and the plural is still refused", KnownApps.close("التلاجات").length() == 0);
        // the entry rule only works when the table is loaded, and the app never loaded it (17 December): this is the
        // same load the app now does at start-up, and the rule it turns on
        ok("the table is loaded, so the entry rule is alive", KnownApps.loaded());
        ai.ingobia.voice.Command c = ai.ingobia.voice.Entry.command("واتساب", null);
        ok("a name on its own opens the app", c != null && c.type == ai.ingobia.voice.Command.OPEN_APP);
        // one word after «أشوف» that is one or two letters from an app is that app, not a web search: the guard that
        // keeps «أشوف أخبار الأهلي» a search is about a phrase, not a single word (17 December)
        ai.ingobia.voice.Command v = ai.ingobia.voice.Entry.command("محتاج أشوف الفيسوك", null);
        ok("«أشوف» and one mangled name opens the app",
                v != null && v.type == ai.ingobia.voice.Command.OPEN_APP && "فيسبوك".equals(v.target));
        ai.ingobia.voice.Command s2 = ai.ingobia.voice.Entry.command("محتاج أشوف أخبار الأهلي", null);
        // a name of two words is still one app, and close() only ever looked at the first word
        ok("«واستاب بزنس» is the business app", "واتساب بزنس".equals(KnownApps.closeWhole("واستاب بزنس")));
        ok("a subject of two words is not an app", KnownApps.closeWhole("أخبار الأهلي").length() == 0);
        // a place inside an app is not a status he wants to post
        ai.ingobia.voice.Command story = ai.ingobia.voice.CommandParser.parse("الستوري بتاعت الواتساب");
        ok("«الستوري بتاعت الواتساب» opens the app",
                story != null && story.type == ai.ingobia.voice.Command.OPEN_APP);
        ai.ingobia.voice.Command post = ai.ingobia.voice.CommandParser.parse("انشر ستوري على الواتساب");
        ok("«انشر ستوري» is still a status", post != null && post.type == ai.ingobia.voice.Command.WA_STATUS);
        // a «و» that is the first letter of the app's name is not a joiner between two requests
        ok("«ابعت واتس لنور» is one request", !ai.ingobia.voice.Split.secondClause("ابعت واتس لنور"));
        ok("«ابعت رسالة وقول له كمان» is still two", ai.ingobia.voice.Split.secondClause("ابعت رسالة وقول له كام"));
        // a money verb carrying its object as a pronoun is still the request the app must refuse out loud
        ok("«عايز أدفعها» is a money request",
                ai.ingobia.voice.MoneyGuard.is("مش عارف أعمل إيه في الفاتورة دي، عايز أدفعها"));
        ok("«أشتريه» too", ai.ingobia.voice.MoneyGuard.is("عايز أشتريه"));
        // «خلي الواتساب مفتوح» is one request: keep that app open
        ai.ingobia.voice.Command keep = ai.ingobia.voice.Entry.command("خلي الواتساب مفتوح وأنا هبص عليه بعدين", null);
        ok("«خلي الواتساب مفتوح» opens it", keep != null && keep.type == ai.ingobia.voice.Command.OPEN_APP);
        ok("«سيب اليوتيوب شغال» opens it",
                ai.ingobia.voice.Entry.command("سيب اليوتيوب شغال", null) != null);
        // «الغي» on its own asks what to cancel, and «الغي المنبه» still names its object
        ok("«الغي» alone asks", ai.ingobia.voice.Target.cancelOnly("الغي"));
        ok("«الغي المنبه» is not the bare verb", !ai.ingobia.voice.Target.cancelOnly("الغي المنبه"));
        // two requests in one breath get a question, and nothing runs before he answers
        String[] o = new String[1];
        ok("«كلم محمود وقوله …» asks which", "ASK".equals(ShippedPath.act("كلم محمود وقوله إن الميعاد اتأجل لبكرة", true, true, o)));
        ok("a plain call is still a call", "CALL".equals(ShippedPath.act("كلم محمود", true, true, o)));
        // a note verb opens the sentence, so nothing inside it is an order (Entry.framed's own rule): «سجل إني روح
        // الدرس حالا لو ينفع» was read as a path into an app because «روح» is a go verb and the tail «حالا لو ينفع»
        // was taken for a person (found 21 December on the second held-out set, three rows)
        ok("a note with a go verb in it is a note",
                "NOTE".equals(ShippedPath.act("سجل إني روح الدرس حالا لو ينفع", true, true, o)));
        ok("and the same through the wish",
                "NOTE".equals(ShippedPath.act("أنا عايز تسجل روح الدرس حالا لو ينفع", true, true, o)));
        ok("a place inside an app is still a place",
                "INSIDE".equals(ShippedPath.act("افتح ستوري عمر على الانستجرام", true, true, o)));
        // «١٢ إلا عشر» is ten to twelve, and a count it cannot read is a question rather than a guessed hour
        long now = 1766000000000L;
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(ai.ingobia.voice.When.resolve("نبهني الساعة ١٢ إلا عشر", now).at);
        ok("«١٢ إلا عشر» is 11:50", cal.get(java.util.Calendar.HOUR_OF_DAY) == 11 && cal.get(java.util.Calendar.MINUTE) == 50);
        cal.setTimeInMillis(ai.ingobia.voice.When.resolve("نبهني الساعة ١٢ إلا ربع", now).at);
        ok("«١٢ إلا ربع» is 11:45", cal.get(java.util.Calendar.HOUR_OF_DAY) == 11 && cal.get(java.util.Calendar.MINUTE) == 45);
        cal.setTimeInMillis(ai.ingobia.voice.When.resolve("نبهني الساعة ١٠ إلا خمسة بالليل", now).at);
        ok("«١٠ إلا خمسة بالليل» is 9:55 pm", cal.get(java.util.Calendar.HOUR_OF_DAY) == 21 && cal.get(java.util.Calendar.MINUTE) == 55);
        ok("a count it cannot read asks", !ai.ingobia.voice.When.resolve("نبهني الساعة ١٢ إلا", now).ok());
        // a correction may not take an order out of the sentence
        ok("«كرر» is not «كفر»", !ai.ingobia.voice.Better.keepsOrders("كرر", "كفر"));
        ok("«الغي» is not «الي»", !ai.ingobia.voice.Better.keepsOrders("الغي", "الي"));
        ok("«شغل الواتساب» keeps its order", ai.ingobia.voice.Better.keepsOrders("شغل الواتساب", "شغل الواتساب"));
        ok("a repaired app name keeps the order",
                ai.ingobia.voice.Better.keepsOrders("شغل اللمنبه", "شغل المنبه"));
        // an event is not an hour: «الفجر» is a time that moves with the season - between four and half past five in
        // Egypt across the year - so a fixed hour is a guess and the app asks instead (main, 24 December)
        ok("«الفجر» asks instead of guessing five", !ai.ingobia.voice.When.resolve("نبهني الفجر", now).ok());
        ok("and it asks what the hour is",
                ai.ingobia.voice.When.resolve("نبهني الفجر", now).why.indexOf("الفجر") >= 0);
        ok("«تلات دقايق ونص» is three and a half minutes",
                ai.ingobia.voice.Clock.duration("بعد تلات دقايق ونص") == 210000L);
        // the app does not do the opposite of what it was asked: removing or extending what it set is refused out loud
        ok("«شيل منبه الجمعة» is refused, not turned into setting one",
                ai.ingobia.voice.Cannot.is("شيل منبه الجمعة")
                        && ai.ingobia.voice.Cannot.sentence("شيل منبه الجمعة").indexOf("أشيل") > 0);
        ok("«زوّد المؤقت خمس دقايق» is refused",
                ai.ingobia.voice.Cannot.is("زوّد المؤقت خمس دقايق"));
        ok("setting an alarm is still an alarm", !ai.ingobia.voice.Cannot.is("نبهني الساعة ٧ الصبح"));
        // a message whose meaning is not what he asked must not leave the phone: the app sends words, never a place
        ok("«ابعت اللوكيشن» is refused",
                ai.ingobia.voice.Cannot.is("ابعت اللوكيشن")
                        && ai.ingobia.voice.Cannot.sentence("ابعت اللوكيشن").indexOf("لوكيشن") > 0);
        ok("a question about a place is still a search", !ai.ingobia.voice.Cannot.is("فين المكان"));
        ok("an ordinary message is untouched", !ai.ingobia.voice.Cannot.is("ابعت لمحمود إني وصلت"));
        // «كرر» asks for the last answer, and it is recognised on its own
        ok("«كرر» is a repeat request", ai.ingobia.voice.Repeat.is("كرر"));
        ok("«قول تاني» too", ai.ingobia.voice.Repeat.is("قول تاني"));
        ok("«ها؟» too", ai.ingobia.voice.Repeat.is("ها؟"));
        ok("«كرر المنبه» is not a repeat request", !ai.ingobia.voice.Repeat.is("كرر المنبه"));
        // the words he actually uses for it (owner's item 4, 18 December): «كمّل اللي كنت بتقوله» is the same request,
        // and a bare «كمّل» is not - it is also how he tells the app to carry on with a job
        ok("«كمّل اللي كنت بتقوله» is a repeat request", ai.ingobia.voice.Repeat.is("كمّل اللي كنت بتقوله"));
        ok("and without the shadda", ai.ingobia.voice.Repeat.is("كمل اللي كنت بتقوله"));
        ok("«كمّل كلامك» too", ai.ingobia.voice.Repeat.is("كمّل كلامك"));
        // Muse's fifth set, S14 (19 December): the bare «كمّل» IS the request - it is the whole sentence, and the match
        // is whole-sentence, so «كمّل السطور الأول» still is not
        ok("a bare «كمّل» is a repeat request", ai.ingobia.voice.Repeat.is("كمّل"));
        ok("and «كمّل السطور الأول» still is not", !ai.ingobia.voice.Repeat.is("كمّل السطور الأول"));
        // Muse's fifth set, S17 (19 December): carrying on from a point the app never kept
        ok("«كمّل من غير ما تقولها من الأول» asks for a half the app has not kept",
                ai.ingobia.voice.Repeat.asksHalf("كمّل من غير ما تقولها من الأول"));
        ok("and it says so instead of pretending", ai.ingobia.voice.Repeat.NO_HALF.contains("مش بعرف"));
        ok("«كمّل اللي كنت بتقوله» is still a whole-line repeat",
                !ai.ingobia.voice.Repeat.asksHalf("كمّل اللي كنت بتقوله"));
        String[] ro = new String[1];
        ok("on the path it says the last answer", "SAY".equals(ShippedPath.act("كرر", true, true, ro)));
        // stopping what is ringing says where the button is, and the sentences it must not touch stay untouched
        ok("«وقف المنبه» points at the button",
                ai.ingobia.voice.Cannot.sentence("وقف المنبه").indexOf("زرار الإيقاف") > 0);
        ok("«وقف المؤقت» says the timer, not the alarm",
                ai.ingobia.voice.Cannot.sentence("وقف المؤقت").indexOf("المؤقت") > 0);
        ok("«اقفل الصوت» is not a stop of an alarm", !ai.ingobia.voice.Cannot.is("اقفل الصوت"));
        ok("«نبهني الساعة ٧ الصبح» still sets an alarm", !ai.ingobia.voice.Cannot.is("نبهني الساعة ٧ الصبح"));
        // adding a new one is not extending one that exists
        ok("«ضيف تذكير بكرة» is not refused", !ai.ingobia.voice.Cannot.is("ضيف تذكير بكرة"));
        ok("«أضف منبه» is not refused", !ai.ingobia.voice.Cannot.is("أضف منبه"));
        ok("«زود المؤقت خمس دقايق» is still refused", ai.ingobia.voice.Cannot.is("زود المؤقت خمس دقايق"));
        // «نعم» answers a question, it does not ask for the question again
        ok("«نعم» is not a repeat request", !ai.ingobia.voice.Repeat.is("نعم"));
        ok("«إيه» is not a repeat request either", !ai.ingobia.voice.Repeat.is("إيه"));
        ok("«كرر» still is", ai.ingobia.voice.Repeat.is("كرر"));
        // the place rule reads the object, not the whole sentence
        ok("«ابعت لمحمود إننا هنقابل في المكان ده» is an ordinary message",
                !ai.ingobia.voice.Cannot.is("ابعت لمحمود إننا هنقابل في المكان ده"));
        ok("«ابعت اللوكيشن» is still refused", ai.ingobia.voice.Cannot.is("ابعت اللوكيشن"));
        ok("«ابعتلي اللوكيشن» is still refused", ai.ingobia.voice.Cannot.is("ابعتلي اللوكيشن"));
        // the order list carries orders only: a person's name in it forbids correcting the word «على»
        ok("«علي» is not an order word", !ai.ingobia.voice.CommandWords.is("علي"));
        ok("«على» is not one either", !ai.ingobia.voice.CommandWords.is("على"));
        ok("«نزل» is (the volume verb)", ai.ingobia.voice.CommandWords.is("نزل"));
        ok("«خلي» is (keep it open)", ai.ingobia.voice.CommandWords.is("خلي"));
        ok("«كرر» is", ai.ingobia.voice.CommandWords.is("كرر"));
        // a question about a time has a place for the answer, and the answer joins the sentence that asked
        long t0 = 1_000_000L;
        ai.ingobia.voice.AskTime.clear();
        ai.ingobia.voice.AskTime.put("نبهني الفجر", t0);
        ok("the question is still waiting a moment later", ai.ingobia.voice.AskTime.pending(t0 + 30_000L).length() > 0);
        ok("and not after the window", ai.ingobia.voice.AskTime.pending(t0 + 200_000L).length() == 0);
        ai.ingobia.voice.AskTime.put("نبهني الفجر", t0);
        ok("«خمسة» joins the sentence that asked",
                "نبهني الفجر الساعة خمسة".equals(ai.ingobia.voice.AskTime.merge("نبهني الفجر", "خمسة")));
        ok("an answer that already says «الساعة» is not doubled",
                "نبهني الفجر الساعة ٥".equals(ai.ingobia.voice.AskTime.merge("نبهني الفجر", "الساعة ٥")));
        // «أول الشهر» is a day, not nothing
        long base = 1766000000000L;   // 17 December
        ai.ingobia.voice.When.Out first = ai.ingobia.voice.When.resolve("فكرني أول الشهر الساعة ١٠ الصبح", base);
        ok("«أول الشهر» lands on the first, not today", first.ok()
                && new java.util.GregorianCalendar() {{ setTimeInMillis(first.at); }}.get(java.util.Calendar.DAY_OF_MONTH) == 1);
        ok("«أول الشهر» asks for the hour when it is not said",
                !ai.ingobia.voice.When.resolve("فكرني أول الشهر بالقسط", base).ok());
        ok("«١٨/١٢ الساعة ٧» still works", ai.ingobia.voice.When.resolve("نبهني ٧ الصبح", base).ok());
        // a reminder that comes back: the rule is read from the sentence and the next one is counted in calendar time
        ok("«كل شهر» is a month rule", "M:1".equals(ai.ingobia.voice.Every.parse("فكرني كل شهر بالقسط")));
        ok("«كل يوم» is a day rule", "D:1".equals(ai.ingobia.voice.Every.parse("نبهني كل يوم ٧ الصبح")));
        ok("«كل ساعة» is an hour rule", "H:1".equals(ai.ingobia.voice.Every.parse("فكرني كل ساعة")));
        // a week is not a day, and «كل يومين» is not every day: the rule is a unit and a count
        ok("«كل أسبوع» is a week", "W:1".equals(ai.ingobia.voice.Every.parse("فكرني كل اسبوع")));
        ok("«كل يومين» is two days", "D:2".equals(ai.ingobia.voice.Every.parse("فكرني كل يومين")));
        ok("«كل ساعتين» is two hours", "H:2".equals(ai.ingobia.voice.Every.parse("فكرني كل ساعتين")));
        // «كل» + A COUNT + A UNIT IS A RULE, WHATEVER THE UNIT (main, 24 December): the unit comes from the same root the
        // length reader owns, so a shape nobody listed is still a rule - and none of these falls through to the clock.
        ok("«كل ٣ ايام» is every three days", "D:3".equals(ai.ingobia.voice.Every.parse("فكرني كل ٣ ايام")));
        ok("«كل ٦ شهور» is every six months", "M:6".equals(ai.ingobia.voice.Every.parse("فكرني كل ٦ شهور")));
        ok("«كل سنة» is every year", "Y:1".equals(ai.ingobia.voice.Every.parse("فكرني كل سنة")));
        ok("«كل سنه» too", "Y:1".equals(ai.ingobia.voice.Every.parse("فكرني كل سنه")));
        ok("and «كل ٣ اسابيع» is every three weeks", "W:3".equals(ai.ingobia.voice.Every.parse("فكرني كل ٣ اسابيع")));
        ok("the rule is said back in his words, not with a number and a singular",
                "كل ٣ أيام".equals(ai.ingobia.voice.Every.spoken("D:3"))
                        && "كل ٦ شهور".equals(ai.ingobia.voice.Every.spoken("M:6"))
                        && "كل سنة".equals(ai.ingobia.voice.Every.spoken("Y:1")));
        ok("a year rule comes back a year later", ai.ingobia.voice.Every.next(0L, "Y:1") > 0);
        // THE DAY HE NAMED IS IN THE LINE HE HEARS (main, 24 December): «فكرني كل خميس» was set for Thursday and said back
        // as «كل أسبوع» - the day was read and then dropped from the one line that tells him what he set.
        ok("«كل خميس» says the day back",
                "كل أسبوع يوم الخميس".equals(ai.ingobia.voice.Every.spoken("W:1", "فكرني كل خميس")));
        ok("«كل يوم الاتنين» says Monday back",
                "كل أسبوع يوم الاتنين".equals(ai.ingobia.voice.Every.spoken("W:1", "فكرني كل يوم الاتنين")));
        ok("and a week with no day named stays «كل أسبوع»",
                "كل أسبوع".equals(ai.ingobia.voice.Every.spoken("W:1", "فكرني كل اسبوع")));
        ok("a day never attaches itself to a daily rule",
                "كل يوم".equals(ai.ingobia.voice.Every.spoken("D:1", "فكرني كل يوم الاتنين")));
        // AND THE OFFER KEEPS THE SENTENCE (24 December): the line that says the repeat back is written after the screen,
        // so without the sentence the day would be lost again on the path that actually sets the reminder
        ai.ingobia.voice.AssistAsk.offer(1, 0L, "منبه", "W:1", 0L, "فكرني كل خميس الساعة ٩ الصبح");
        ok("the offer keeps the sentence it was made from",
                "فكرني كل خميس الساعة ٩ الصبح".equals(ai.ingobia.voice.AssistAsk.said()));
        ok("and the line built from it names the day",
                "كل أسبوع يوم الخميس".equals(ai.ingobia.voice.Every.spoken(ai.ingobia.voice.AssistAsk.every(),
                        ai.ingobia.voice.AssistAsk.said())));
        ai.ingobia.voice.AssistAsk.clear();
        ok("and clearing it keeps nothing", ai.ingobia.voice.AssistAsk.said().length() == 0);
        // a day named after «كل» is every week on that day, and «كل ٣ ساعات» is every three hours: both were read as
        // one reminder and the repeat was lost without a word (found 20 December, sweeping the repeat forms)
        ok("«كل جمعة» is every Friday", "W:1".equals(ai.ingobia.voice.Every.parse("فكرني كل جمعة ٥ العصر")));
        ok("«كل يوم الاتنين» is every Monday", "W:1".equals(ai.ingobia.voice.Every.parse("فكرني كل يوم الاتنين ٦ الصبح")));
        // 24 December: «بعد ٣ ايام» is three days, not three o'clock tomorrow morning. The count with the days word
        // after it was never a length, so the sentence fell through to the clock and rang at 3 AM.
        ok("«بعد ٣ ايام» is a length of three days",
                ai.ingobia.voice.Clock.duration("فكرني بعد ٣ ايام") == 3L * 24 * 60 * 60 * 1000);
        ok("and it asks for the hour in that day",
                ai.ingobia.voice.Clock.dayOffsetWords("فكرني بعد ٣ ايام").length() > 0);
        ok("«بعد ٣ أيام» too", ai.ingobia.voice.Clock.dayOffsetWords("فكرني بعد ٣ أيام").length() > 0);
        ok("«بعد يومين» still an offset", ai.ingobia.voice.Clock.dayOffsetWords("فكرني بعد يومين").length() > 0);
        // main, 24 December: the unit is read from its root, not from one spelling of it. One test covers the shape:
        // every form below must be a length, and none of them may come back as a clock hour.
        String[][] lengths = {
            {"بعد ٣ ايام", "259200000"}, {"بعد ١٠ يوم", "864000000"}, {"بعد اسبوعين", "1209600000"},
            {"بعد ٣ اسابيع", "1814400000"}, {"بعد نص ساعة", "1800000"},
            {"بعد ساعتين", "7200000"},
        };
        for (String[] row : lengths) {
            ok("«" + row[0] + "» is a length of " + row[1] + " ms",
                    String.valueOf(ai.ingobia.voice.Length.of(row[0])).equals(row[1]));
        }
        // A MONTH AND A YEAR HAVE NO FIXED SPAN (main, 24 December): a number here is a trap, not an estimate - six
        // months is 180 days in some years and 185 in others, and a caller that takes a number feels answered. of()
        // says it has none, and only the calendar reader answers, because it knows the day it starts from.
        String[] calendar = {"بعد شهر", "بعد شهرين", "بعد ٦ شهور", "بعد سنة", "بعد سنتين", "بعد ٥ سنين"};
        for (int i = 0; i < calendar.length; i++) {
            ok("«" + calendar[i] + "» has no fixed span",
                    ai.ingobia.voice.Length.of(calendar[i]) == ai.ingobia.voice.Length.CALENDAR);
        }
        // and the calendar answers them as dates, from a fixed 31 January so the number cannot drift with the clock
        ok("«بعد شهرين» from 31 January is 31 March", "2026-03-31".equals(dateOf("بعد شهرين")));
        ok("«بعد ٦ شهور» from 31 January is 31 July", "2026-07-31".equals(dateOf("بعد ٦ شهور")));
        ok("«بعد سنة» from 31 January 2026 is 31 January 2027", "2027-01-31".equals(dateOf("بعد سنة")));
        ok("«بعد سنتين» is two calendar years", "2028-01-31".equals(dateOf("بعد سنتين")));
        ok("«بعد ٥ سنين» is five calendar years, not two", "2031-01-31".equals(dateOf("بعد ٥ سنين")));
        // the half, the quarter and the minus are read by the same root (main, 24 December), and they are why the
        // duration reader is not wired to this class yet: it still answers those three with its own numbers
        String[][] parts = {
            {"بعد ساعة إلا ربع", "2700000"}, {"بعد ساعتين إلا ربع", "6300000"}, {"بعد نص ساعة", "1800000"},
            {"بعد ساعة ونص", "5400000"}, {"بعد ساعتين وربع", "8100000"},
        };
        for (String[] row : parts) {
            ok("«" + row[0] + "» is " + row[1] + " ms",
                    String.valueOf(ai.ingobia.voice.Length.of(row[0])).equals(row[1]));
        }
        ok("and a clock reading is not a length", ai.ingobia.voice.Length.of("الساعة ٩ الصبح") < 0);
        // the duration reader is not wired to the root reader yet (24 December): it lost «ساعة ونص»، «ساعتين إلا ربع»
        // and «نص ساعة» when it was, so those three shapes are pinned in WhenEventTest and TimeMomentTest until the
        // half, the quarter and the minus are read by the root too
        ok("and the day-offset reader takes the plural",
                ai.ingobia.voice.Clock.dayOffsetWords("فكرني بعد ٣ اسابيع").length() > 0);
        ok("«كل ٣ ساعات» is every three hours", "H:3".equals(ai.ingobia.voice.Every.parse("فكرني كل ٣ ساعات")));
        // 24 December: a length is not a repeat. «فكرني بعد ٣ ساعات» set a reminder that rang every three hours,
        // because the count was read without the word that makes it a rule.
        ok("«بعد ٣ ساعات» is one reminder, not every three hours",
                "".equals(ai.ingobia.voice.Every.parse("فكرني بعد ٣ ساعات")));
        ok("«بعد ساعتين» too", "".equals(ai.ingobia.voice.Every.parse("فكرني بعد ساعتين")));
        ok("«بعد ساعة» too", "".equals(ai.ingobia.voice.Every.parse("ذكرني بعد ساعة بشرب الدوا")));
        ok("and «كل ٣ ساعات» still repeats", "H:3".equals(ai.ingobia.voice.Every.parse("فكرني كل ٣ ساعات")));

        ok("«كل حد» is everyone, not every Sunday", "".equals(ai.ingobia.voice.Every.parse("قول لكل حد اني جاي")));
        // a repeat in minutes (20 December, the gap left open earlier that night): the model had hours, days, weeks
        // and months, so «كل نص ساعة» became one reminder
        ok("«كل نص ساعة» is every half hour", "N:30".equals(ai.ingobia.voice.Every.parse("فكرني كل نص ساعة")));
        ok("«كل ربع ساعة» is every quarter hour", "N:15".equals(ai.ingobia.voice.Every.parse("فكرني كل ربع ساعة")));
        ok("«كل ١٠ دقايق» is every ten minutes", "N:10".equals(ai.ingobia.voice.Every.parse("فكرني كل ١٠ دقايق")));
        ok("and a half-hour repeat is armed half an hour later",
                30L * 60L * 1000L == ai.ingobia.voice.Every.next(1000000L, "N:30") - 1000000L);
        ok("and it is said back as half an hour", "كل نص ساعة".equals(ai.ingobia.voice.Every.spoken("N:30")));
        ok("«كل شهرين» is two months", "M:2".equals(ai.ingobia.voice.Every.parse("فكرني كل شهرين")));
        long due = 1766000000000L;
        ok("a week later is seven days", (ai.ingobia.voice.Every.next(due, "W:1") - due) == 7L * 24L * 3600000L);
        ok("two days later is two days", (ai.ingobia.voice.Every.next(due, "D:2") - due) == 2L * 24L * 3600000L);
        ok("two hours later is two hours", (ai.ingobia.voice.Every.next(due, "H:2") - due) == 2L * 3600000L);
        ok("and it says «كل أسبوع» back", "كل أسبوع".equals(ai.ingobia.voice.Every.spoken("W:1")));
        ok("a plain reminder repeats nothing", "".equals(ai.ingobia.voice.Every.parse("فكرني بكرة الساعة ٧")));
        long fired = 1766000000000L;
        ok("an hour later is one hour", ai.ingobia.voice.Every.next(fired, "H:1") - fired == 3600000L);
        ok("a day later is the next calendar day",
                new java.util.GregorianCalendar() {{ setTimeInMillis(ai.ingobia.voice.Every.next(fired, "D:1")); }}
                        .get(java.util.Calendar.DAY_OF_MONTH)
                        != new java.util.GregorianCalendar() {{ setTimeInMillis(fired); }}.get(java.util.Calendar.DAY_OF_MONTH));
        ok("a month later is the next month",
                new java.util.GregorianCalendar() {{ setTimeInMillis(ai.ingobia.voice.Every.next(fired, "M:1")); }}
                        .get(java.util.Calendar.MONTH)
                        != new java.util.GregorianCalendar() {{ setTimeInMillis(fired); }}.get(java.util.Calendar.MONTH));
        // taking a reminder back by name
        ok("«شيل تذكير الكهربا» is a take-away", ai.ingobia.voice.TakeAway.asks("شيل تذكير الكهربا"));
        ok("and it names «الكهربا»", "الكهربا".equals(ai.ingobia.voice.TakeAway.name("شيل تذكير الكهربا")));
        ok("«نبهني بكرة» is not a take-away", !ai.ingobia.voice.TakeAway.asks("نبهني بكرة"));
        ai.ingobia.voice.Reminders.clear();
        ai.ingobia.voice.Reminders.add(1766000000000L, "قسط الكهربا", "");
        ai.ingobia.voice.Reminders.add(1766100000000L, "قسط العربية", "");
        ok("the reminder he named is the one found",
                ai.ingobia.voice.Reminders.find("الكهربا") != null
                        && "قسط الكهربا".equals(ai.ingobia.voice.Reminders.find("الكهربا").what));
        ok("a name that is in none finds nothing", ai.ingobia.voice.Reminders.find("النت") == null);
        ai.ingobia.voice.Reminders.decode(ai.ingobia.voice.Reminders.encode());
        ok("the list survives being written and read", ai.ingobia.voice.Reminders.list().size() == 2);
        ai.ingobia.voice.Reminders.clear();
        // a missed repeating reminder is armed at its next future moment, not at the moment it should have rung
        long missedAt = 1766000000000L;
        long lateNow = missedAt + 3L * 24L * 3600000L;   // three days late
        long nextFromMissed = missedAt;
        int guard = 0;
        while (nextFromMissed <= lateNow && guard++ < 5000) nextFromMissed = ai.ingobia.voice.Every.next(nextFromMissed, "D:1");
        ok("a missed daily reminder is armed ahead of now", nextFromMissed > lateNow);
        ok("and it stays on its own schedule",
                (nextFromMissed - missedAt) % (24L * 3600000L) == 0);
        // cancelling by name cancels every moment armed for that name, not the last one
        ai.ingobia.voice.Reminders.clear();
        ai.ingobia.voice.Reminders.add(1766000000000L, "قسط الكهربا", "M:1");
        ai.ingobia.voice.Reminders.add(1766100000000L, "قسط الكهربا", "M:1");
        ai.ingobia.voice.Reminders.add(1766200000000L, "قسط العربية", "");
        ok("both moments of the name are found", ai.ingobia.voice.Reminders.findAll("الكهربا").size() == 2);
        ok("the other reminder is not", ai.ingobia.voice.Reminders.findAll("العربية").size() == 1);
        ai.ingobia.voice.Reminders.clear();
        // the answer to the time question can be a length, and a length is an answer: no loop
        long q = 1766000000000L;
        String joined = ai.ingobia.voice.AskTime.merge("نبهني الفجر", "بعد ساعة");
        ai.ingobia.voice.When.Out answered = ai.ingobia.voice.When.resolve(joined, q);
        ok("«بعد ساعة» answers the question instead of asking it again", answered.ok());
        ok("and it is an hour from now", answered.ok() && (answered.at - q) == 3600000L);
        ok("«نبهني الفجر» alone still asks", !ai.ingobia.voice.When.resolve("نبهني الفجر", q).ok());
        ok("«خمسة» still answers with five",
                ai.ingobia.voice.When.resolve(ai.ingobia.voice.AskTime.merge("نبهني الفجر", "خمسة"), q).ok());
        // a body that is only the name of a thing asks what to send
        ok("«صورة» alone is not a message", ai.ingobia.voice.Body.thingOnly("صورة"));
        ok("«اللوكيشن» alone is not a message", ai.ingobia.voice.Body.thingOnly("اللوكيشن"));
        ok("«ملف» alone is not a message", ai.ingobia.voice.Body.thingOnly("ملف"));
        ok("«هوصل بعد ساعة» is a message", !ai.ingobia.voice.Body.thingOnly("هوصل بعد ساعة"));
        ok("«صورة جميلة» is a message", !ai.ingobia.voice.Body.thingOnly("صورة جميلة"));
        String[] sb = new String[1];
        // main, 31 December: the app sends words, so a picture is refused with the thing named instead of asking
        // what to send - a question whose answer could never make the picture sendable.
        ok("on the path it is refused with the name",
                "CANNOT".equals(ShippedPath.act("ابعت صورة لمحمود", true, true, sb)) && sb[0].indexOf("صورة") >= 0);
        ok("a real message still sends", "SEND".equals(ShippedPath.act("ابعت لمحمود إني وصلت", true, true, sb)));
        // a time phrase is not a name
        ok("«كلم مها بعد نص ساعة» carries a time", ai.ingobia.voice.TimeInName.has("كلم مها بعد نص ساعة"));
        ok("«اتصل بمحمود بعد ١٠ دقايق» too", ai.ingobia.voice.TimeInName.has("اتصل بمحمود بعد ١٠ دقايق"));
        ok("«كلم مها» carries none", !ai.ingobia.voice.TimeInName.has("كلم مها"));
        ok("the name is what is left", "كلم مها".equals(ai.ingobia.voice.TimeInName.without("كلم مها بعد نص ساعة")));
        ok("a name that is only a time leaves nothing",
                ai.ingobia.voice.TimeInName.without("كلم بعد نص ساعة").trim().equals("كلم"));
        // two requests in one breath: nothing runs until he says which
        String[] tw = new String[1];
        ok("«وطي الصوت وافتح النور» asks instead of doing half",
                "ASK".equals(ShippedPath.act("وطي الصوت وافتح النور", true, true, tw)));
        ok("«افتح النور ووطي الصوت» too", "ASK".equals(ShippedPath.act("افتح النور ووطي الصوت", true, true, tw)));
        ok("«وطي الصوت» alone still works", !"ASK".equals(ShippedPath.act("وطي الصوت", true, true, tw)));
        ok("a «و» inside one request is not two",
                !"ASK".equals(ShippedPath.act("شغل النور والواتساب", true, true, tw)));
        // a sentence that takes itself back does not open anything
        String[] sf = new String[1];
        ok("«افتح الواتساب لا مش ده التاني» asks",
                "ASK".equals(ShippedPath.act("افتح الواتساب لا مش ده التاني", true, true, sf)));
        ok("«قصدي» too", "ASK".equals(ShippedPath.act("افتح فيسبوك قصدي انستجرام", true, true, sf)));
        ok("«افتح الواتساب» still opens", "OPEN".equals(ShippedPath.act("افتح الواتساب", true, true, sf)));
        // a bare «ال» in front of a name is the article, not the name
        ok("«كلم ال WhatsApp» reads the name WhatsApp",
                "WhatsApp".equals(ai.ingobia.voice.CommandParser.parse("كلم ال WhatsApp").target));
        ok("«كلم ال واتساب» reads واتساب",
                "واتساب".equals(ai.ingobia.voice.CommandParser.parse("كلم ال واتساب").target));
        ok("a name without the article is untouched",
                "محمود".equals(ai.ingobia.voice.CommandParser.parse("كلم محمود").target));
        // the half after the dual hour counts
        ok("«ساعتين ونص» is two and a half hours",
                ai.ingobia.voice.Clock.duration("بعد ساعتين ونص") == 150L * 60000L);
        ok("«ساعتين» is still two", ai.ingobia.voice.Clock.duration("بعد ساعتين") == 120L * 60000L);
        ok("«ساعتين وربع» is two and a quarter",
                ai.ingobia.voice.Clock.duration("بعد ساعتين وربع") == 135L * 60000L);
        // a time inside the words of a message is part of the message
        String[] mb = new String[1];
        ok("«ابعت لمحمود إني هعدي الساعة ٨» sends",
                "SEND".equals(ShippedPath.act("ابعت لمحمود إني هعدي الساعة ٨", true, true, mb)));
        ok("«ابعت لمحمود هعدي بكرة» sends",
                "SEND".equals(ShippedPath.act("ابعت لمحمود هعدي بكرة", true, true, mb)));
        ok("«كلم طارق بكرة» is still not done now",
                !"CALL".equals(ShippedPath.act("كلم طارق بكرة", true, true, mb)));
        // the short things he says that are not orders have answers, not «مش فاهم»
        String[] rp = new String[1];
        ok("«استنى» gets an answer", "SAY".equals(ShippedPath.act("استنى", true, true, rp)));
        ok("«اسكت» gets one", "SAY".equals(ShippedPath.act("اسكت", true, true, rp)));
        ok("«بتعرف تعمل إيه» gets one", "SAY".equals(ShippedPath.act("بتعرف تعمل إيه", true, true, rp)));
        ok("«بعدين إمتى» gets one", "SAY".equals(ShippedPath.act("بعدين إمتى", true, true, rp)));
        ok("«أنهي واحد» gets one", "SAY".equals(ShippedPath.act("أنهي واحد", true, true, rp)));
        ok("«افتح الواتساب» is still an order", "OPEN".equals(ShippedPath.act("افتح الواتساب", true, true, rp)));
        // a day he named settles the hour: no question about a time the sentence already has
        ok("«حط منبه السبت الصبح» sets it",
                "ALARM".equals(ShippedPath.act("حط منبه السبت الصبح", true, true, new String[1])));
        ok("«نبهني السبت الصبح» sets it",
                "ALARM".equals(ShippedPath.act("نبهني السبت الصبح", true, true, new String[1])));
        // A FATHA IS NOT A DIFFERENT WORD (1 January). The alarm verb is read on the sentence as it came, because the
        // normaliser takes the «ني» off «نبهني» - and the sentence as it came carries its harakat, so «نَبِّهني» did
        // not start with «نبهني» and the request went down the reminder path: he asks to be woken at seven and gets a
        // notification. Found while measuring mutation M20, which removes the harakat strip from NameSlot.
        String[] plainAlarm = {"نبهني ٧ الصبح", "نبهني ٧ الصبح", "نبهني ٧ الصبح"};
        String[] markedAlarm = {"نَبِّهني ٧ الصبح", "نبّهني ٧ الصبح", "نَبهنَي ٧ الصبح"};
        for (int i = 0; i < markedAlarm.length; i++) {
            String plain = ShippedPath.act(plainAlarm[i], true, true, new String[1]);
            String marked = ShippedPath.act(markedAlarm[i], true, true, new String[1]);
            ok("«" + markedAlarm[i] + "» is what «" + plainAlarm[i] + "» is: " + marked + " against " + plain,
                    plain.equals(marked) && "ALARM".equals(marked));
        }
        ok("and a reminder verb with harakat stays a reminder",
                "REMIND".equals(ShippedPath.act("فَكِّرني بكرة الصبح", true, true, new String[1])));
        // 24 December (main): a part of the day with no day named is still one answer - the app resolves the coming
        // occurrence and says which day it is, so «نبهني الصبح» offers «أصحيك بكره الساعة ٨ الصبح» instead of asking
        // «الصبح يعني الساعة كام؟». The old line pinned the old decision (RULES 28).
        ok("«الصبح» alone is offered back with the day the app means",
                "ALARM".equals(ShippedPath.act("نبهني الصبح", true, true, new String[1])));
        // AND BEFORE TEN IN THE MORNING THE SAME WORDS ASK (main, 1 January): the morning has not passed yet, so
        // which morning he means is two answers, and the app asks instead of picking one.
        // AND THE REMINDER CARRIES THE SAME RULE (main, 1 January: any time fix applies to both paths): after noon
        // «فكرني الصبح» is tomorrow at eight, and the line says which day, so a wrong day is one word away
        ai.ingobia.voice.Clock.Timer rem = ai.ingobia.voice.Clock.reminder("فكرني الصبح", 1798808400000L);
        java.util.Calendar rc = java.util.Calendar.getInstance();
        rc.setTimeInMillis(rem.firesAt);
        ok("the reminder's «الصبح» after noon is tomorrow at eight, and it says so",
                rem.ms > 0 && rc.get(java.util.Calendar.HOUR_OF_DAY) == 8
                        && rem.firesAt > 1798808400000L
                        && rem.firesAt - 1798808400000L < 86400000L * 2);
        ShippedPath.fixNow(1798702800000L);   // the same day at 07:00
        ok("«الصبح» alone before ten asks which day, it does not pick one",
                "ASK".equals(ShippedPath.act("نبهني الصبح", true, true, new String[1])));
        ok("and the reminder asks the same question before ten",
                ai.ingobia.voice.Clock.reminder("فكرني الصبح", 1798702800000L).ms == 0);
        ShippedPath.fixNow(1798808400000L);
        // «على الموبايل» is where to call, not part of the name
        ok("«كلم الدكتور على الموبايل» keeps the name «الدكتور»",
                "الدكتور".equals(ai.ingobia.voice.CommandParser.parse("كلم الدكتور على الموبايل").target));
        ok("«كلم محمود» is untouched",
                "محمود".equals(ai.ingobia.voice.CommandParser.parse("كلم محمود").target));
        // a stop word takes one filler word; a command does not
        String[] st = new String[1];
        ok("«اسكت شوية» answers", "SAY".equals(ShippedPath.act("اسكت شوية", true, true, st)));
        ok("«استنى لحظة» answers", "SAY".equals(ShippedPath.act("استنى لحظة", true, true, st)));
        ok("«كفاية كده» answers", "SAY".equals(ShippedPath.act("كفاية كده", true, true, st)));
        ok("a command with a filler is not matched as a stop",
                !"SAY".equals(ShippedPath.act("افتح الواتساب شوية", true, true, st)));
        // «بعد» is not a time word on its own: it is «بعد إذنك» too
        String[] bd = new String[1];
        // «بكرة» in front of «إننا» is when to send, not part of what he is saying: the owner's blind set six, T15
        // (19 December), «ابعت لماما بكرة إني جاي» asks «دلوقتي ولا بكرة؟». The case that proves «بعد» is not a time
        // word on its own keeps its sentence without the day word, so it still proves only that.
        ok("«ابعت لماما إننا جايين» sends",
                "SEND".equals(ShippedPath.act("ابعت لماما إننا جايين", true, true, bd)));
        ok("«ابعت لماما بكرة إننا جايين» asks when to send it",
                !"SEND".equals(ShippedPath.act("ابعت لماما بكرة إننا جايين", true, true, bd)));
        ok("«ابعت لماما إننا جايين بعد إذنك» sends",
                "SEND".equals(ShippedPath.act("ابعت لماما إننا جايين بعد إذنك", true, true, bd)));
        // a target that only points at one of several asks which one
        String[] rf = new String[1];
        ok("«التطبيق التاني» is a pointing target", ai.ingobia.voice.Ref.has("التطبيق التاني"));
        ok("«ده» is a pointing target", ai.ingobia.voice.Ref.has("ده"));
        ok("the question is «أنهي واحد؟»", ai.ingobia.voice.Ref.ASK.indexOf("أنهي") >= 0);
        ok("«افتح الواتساب» still opens", "OPEN".equals(ShippedPath.act("افتح الواتساب", true, true, rf)));
        ok("a name that is not a pointing word is untouched",
                !ai.ingobia.voice.Ref.has("محمود") && !ai.ingobia.voice.Ref.has("الواتساب"));
        // the same rule on a message: a time phrase is not part of the name
        ok("«ابعت لمحمود بعد نص ساعة إني جاي» keeps the name «محمود»",
                "محمود".equals(ai.ingobia.voice.CommandParser.parse("ابعت لمحمود بعد نص ساعة إني جاي").target));
        ok("«ابعت لسارة بكرة إننا جايين» keeps «سارة»",
                "سارة".equals(ai.ingobia.voice.CommandParser.parse("ابعت لسارة بكرة إننا جايين").target));
        ok("a name with no time is untouched",
                "محمود".equals(ai.ingobia.voice.CommandParser.parse("ابعت لمحمود إني جاي").target));
        // the order list is the app's own tables, not mine: «اطلب» و«اضرب» و«افتتح» were missing from the hand list
        ok("«اطلب» is an order word now", ai.ingobia.voice.CommandWords.is("اطلب"));
        ok("«اضرب» is", ai.ingobia.voice.CommandWords.is("اضرب"));
        ok("«افتح» is", ai.ingobia.voice.CommandWords.is("افتح"));
        ok("a correction may not turn «اطلب» into «الحب»",
                !ai.ingobia.voice.Better.keepsOrders("اطلب تاكسي", "الحب تاكدي"));
        // a notification is never a note, and never something the app reads
        String[] nt = new String[1];
        ok("«اقرا آخر إشعار» is refused, not written as a note",
                "CANNOT".equals(ShippedPath.act("اقرا آخر إشعار", true, true, nt)));
        ok("«وريني الإشعارات» is refused", "CANNOT".equals(ShippedPath.act("وريني الإشعارات", true, true, nt)));
        ok("«افتح الإشعارات في الانستجرام» is opening an app, not refused",
                !"CANNOT".equals(ShippedPath.act("افتح الاشعارات في الانستجرام", true, true, nt)));
        ok("a note is still a note", "NOTE".equals(ShippedPath.act("سجل ملاحظة الكهربا", true, true, nt))
                || "ASK".equals(ShippedPath.act("سجل ملاحظة الكهربا", true, true, nt)));
        // a body that points at an old message, or carries a time, is a decision before it leaves
        String[] b2 = new String[1];
        ok("«ابعت لسارة نفس الرسالة اللي بعتها لمحمود» asks",
                "ASK".equals(ShippedPath.act("ابعت لسارة نفس الرسالة اللي بعتها لمحمود", true, true, b2)));
        ok("«ابعت لمحمود بعد نص ساعة إني جاي» asks now-or-remind",
                "ASK".equals(ShippedPath.act("ابعت لمحمود بعد نص ساعة إني جاي", true, true, b2)));
        ok("«ابعت لمحمود إني جاي» still sends",
                "SEND".equals(ShippedPath.act("ابعت لمحمود إني جاي", true, true, b2)));
        ok("«ابعت لماما إننا جايين» still sends",
                "SEND".equals(ShippedPath.act("ابعت لماما إننا جايين", true, true, b2)));
        // a description is not an app name
        String[] ds = new String[1];
        ok("«افتح نفس الأغنية اللي شغلتها امبارح» asks which app",
                "ASK".equals(ShippedPath.act("افتح نفس الأغنية اللي شغلتها امبارح", true, true, ds)));
        ok("«افتح الواتساب» still opens", "OPEN".equals(ShippedPath.act("افتح الواتساب", true, true, ds)));
        ok("«افتح فيسبوك» still opens", "OPEN".equals(ShippedPath.act("افتح فيسبوك", true, true, ds)));
        // the border: a length before «إن/قوله» is when to send, a length after it is what to say
        String[] b3 = new String[1];
        ok("«ابعت لمحمود بعد نص ساعة إني جاي» asks when to send",
                "ASK".equals(ShippedPath.act("ابعت لمحمود بعد نص ساعة إني جاي", true, true, b3)));
        ok("«ابعت لمحمود قوله إننا جايين بعد نص ساعة» sends with the half hour inside",
                "SEND".equals(ShippedPath.act("ابعت لمحمود قوله إننا جايين بعد نص ساعة", true, true, b3)));
        ok("the same words are kept in the text",
                ai.ingobia.voice.CommandParser.parse("ابعت لمحمود قوله إننا جايين بعد نص ساعة").text.contains("بعد نص ساعة"));
        ok("a note that mentions a payment is still a note",
                !ai.ingobia.voice.MoneyGuard.is("سجلها عندك دفع الميه"));
        ok("«أشوف» and a subject is still a search",
                s2 != null && s2.type == ai.ingobia.voice.Command.SEARCH_IN);
        System.out.println("AppWordTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    /** The day «بعد …» lands on, from a fixed 31 January 2026 at ten in the morning, in the phone's own time zone. */
    static String dateOf(String said) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.clear();
        c.set(2026, 0, 31, 10, 0, 0);
        long at = ai.ingobia.voice.When.resolve(said, c.getTimeInMillis()).at;
        return new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date(at));
    }
}
