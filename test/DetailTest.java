import ai.ingobia.voice.ShippedPath;

/**
 * The answer's detail, not only its kind.
 *
 * <p>Owner's rule through Muse, 19 December: a mirror that prints «ALARM» for both «نبهني ٧ الصبح» and «نبهني ٧ بالليل»
 * cannot say whether the hour was read right, and 20 of his blind rows came back «unclear» for that reason alone. The
 * detail names the moment, the repetition, the number and the app.
 */
public final class DetailTest {

    static final long NOW = 1797685200000L;   // Saturday 19 December 2026, 15:00 Cairo
    static int pass = 0, fail = 0;

    static void has(String said, String want) {
        String got = ShippedPath.detail(said);
        if (got.indexOf(want) >= 0) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + said + "» detail should hold " + want + ", was «" + got + "»");
    }

    static void differs(String a, String b) {
        if (!ShippedPath.detail(a).equals(ShippedPath.detail(b))) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + a + "» and «" + b + "» read the same: " + ShippedPath.detail(a));
    }

    public static void main(String[] x) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(NOW);

        has("نبهني ٧ الصبح", "07:00");
        has("نبهني ٧ بالليل", "19:00");
        differs("نبهني ٧ الصبح", "نبهني ٧ بالليل");
        has("نبهني كل يوم ٧ الصبح", "every=daily");
        has("نبهني ٧", "الصبح ولا بالليل");
        has("فكرني بعد ساعتين أروح للدكتور", "17:00");
        has("احسب ٤٥ في ٢", "٩٠");
        has("افتح واتساب", "واتساب");
        has("ابعت لماما إني جاي", "ماما");
        has("وطي الصوت", "VOL_DOWN");
        has("الصوت واطي", "level");

        has("ابحث عن", "ask=أدور على إيه؟");
        has("افتح البرنامج", "ask=أفتح إيه؟");   // a placeholder is not an app's name     // the app's own question for a sentence that leaves something out
        has("احسب لي", "ask=أحسب إيه؟");
        has("ابحثلي في يوتيوب عن جيم قريب", "query=جيم قريب");
        // AMENDED 25 December (BUILD DECISION, written in the same PLAN row): this row wanted at=, and the sentence
        // names a day and an hour but not the half of it - «بكرة الساعة ٥» is five in the morning or five in the
        // afternoon, and the app now asks the question the alarm and the reminder already asked for the same words.
        // The old expectation pinned the guess (RULES 28).
        has("ضيف موعد بكرة الساعة ٥ اجتماع", "الصبح ولا بالليل");
        // THE SPLIT COMES BEFORE ANY DETAIL QUESTION (main, 25 December): two requests in one sentence is the first
        // thing he hears, and the hour of one half is asked after it, never before
        has("حط منبه ٧ الصبح وذكرني ادفع الكهربا الساعة ٩", "ده طلبين");
        has("اكتب في الملاحظات اشتري لبن واضبط منبه الساعة ٧", "أكتر من طلب");
        has("وريني يوتيوب", "app=");   // an app the mirror's own table holds
        has("سجلها عندك اشتري لبس", "note=");

        // «الساعة سبعة» names the clock and asks for nothing (T20); a time inside a message is part of the message
        String[] out = new String[1];
        if ("ASK".equals(ShippedPath.act("الساعة سبعة", true, true, out)) && out[0].indexOf("مش فاهم") >= 0) pass++;
        else { fail++; System.out.println("FAIL «الساعة سبعة» should ask what he means, was " + out[0]); }
        if ("SEND".equals(ShippedPath.act("ابعت لمحمود إني هعدي الساعة ٨", true, true, out))) pass++;
        else { fail++; System.out.println("FAIL a time inside a message is part of the message, was " + out[0]); }

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
