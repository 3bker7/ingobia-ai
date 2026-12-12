import ai.ingobia.voice.IngobiaModel;

/**
 * The regional sets, kept in the suite so coverage cannot quietly disappear in a later retrain.
 *
 * Three sets of twenty in the dialects he actually hears around him (Cairene, rural Delta, Upper Egyptian),
 * and two sets of ten in the harder half: regional words that are not in the trainer's tables at all. Every
 * sentence and every gold label is the model agent's, hand-written, and none of them was in training.
 *
 * The floor is what the current weights score, set once and then held: 80 of 80. A retrain that loses a
 * dialect fails here instead of shipping.
 */
public class DialectTest {

    /** All five sets in one list, for measurement scripts. */
    static String[][] all() {
        String[][][] sets = {CAIRENE, RURAL, SAIDI, HARD_RURAL, HARD_SAIDI};
        java.util.List<String[]> all = new java.util.ArrayList<String[]>();
        for (int i = 0; i < sets.length; i++) for (int j = 0; j < sets[i].length; j++) all.add(sets[i][j]);
        return all.toArray(new String[0][]);
    }

    static String[][] unusedConcat() {
        java.util.List<String[]> all = new java.util.ArrayList<String[]>();
        String[][][] sets = {CAIRENE, RURAL, SAIDI, HARD_RURAL, HARD_SAIDI};
        for (int i = 0; i < sets.length; i++) for (int j = 0; j < sets[i].length; j++) all.add(sets[i][j]);
        return all.toArray(new String[0][]);
    }

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static int score(IngobiaModel m, String name, String[][] rows) {
        int right = 0;
        for (int i = 0; i < rows.length; i++) {
            String got = m.classify(rows[i][1]).intent;
            if (rows[i][0].equals(got)) right++;
            else System.out.println("     miss [" + name + "] " + rows[i][1] + "  gold " + rows[i][0] + " got " + got);
        }
        System.out.println("     " + name + ": " + right + "/" + rows.length);
        return right;
    }

    public static void main(String[] a) throws Exception {
        IngobiaModel m = IngobiaModel.load("assets/model.bin");
        int cairene = score(m, "Cairene", CAIRENE);
        int rural = score(m, "rural Delta", RURAL);
        int saidi = score(m, "Upper Egyptian", SAIDI);
        int hardRural = score(m, "rural, harder", HARD_RURAL);
        int hardSaidi = score(m, "Saidi, harder", HARD_SAIDI);
        ok("Cairene 20/20", cairene == 20);
        ok("rural Delta 20/20", rural == 20);
        ok("Upper Egyptian 20/20", saidi == 20);
        ok("the harder rural ten", hardRural == 10);
        ok("the harder Saidi ten", hardSaidi == 10);
        int total = cairene + rural + saidi + hardRural + hardSaidi;
        System.out.println("     dialect total: " + total + "/80");
        ok("the regional floor holds at 80/80", total == 80);
        System.out.println("DialectTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    /** The model agent's cairene set, verbatim: intent, sentence. */
    static final String[][] CAIRENE = {
        {"CALL","كلم محمود"},
        {"CALL","اتصل بماما"},
        {"OPEN","افتح الواتس"},
        {"OPEN","شغل يوتيوب"},
        {"SEND","ابعت رسالة لسارة"},
        {"SEND","قول لمحمود اني جاي"},
        {"TORCH","شغل الكشاف"},
        {"TORCH","طفي النور"},
        {"VOLUME","وطي الصوت"},
        {"VOLUME","علي الصوت"},
        {"SEARCH","دور على صيدلية"},
        {"SEARCH","ابحث عن مطعم قريب"},
        {"CALC","احسب ٢٥ في ٤"},
        {"ALARM","نبهني الساعة ٧"},
        {"CALENDAR","ضيف موعد بكرة"},
        {"NOTE","اكتب ملاحظة اشتري عيش"},
        {"STATUS","انشر حالة"},
        {"REMIND","فكرني بعد ساعة"},
        {"TIMER","مؤقت ١٠ دقايق"},
        {"OPEN","افتح الكاميرا"},
    };

    /** The model agent's rural set, verbatim: intent, sentence. */
    static final String[][] RURAL = {
        {"CALL","هات محمود على التليفون"},
        {"CALL","كلملي ماما بسرعة"},
        {"OPEN","افتح الواتس حالا"},
        {"OPEN","شغل يوتيوب عشان عاوز أشوف حاجة"},
        {"SEND","ابعت رسالة لسارة حالا"},
        {"SEND","قوله لمحمود اني جاي"},
        {"TORCH","شغل النور الكشاف"},
        {"TORCH","طفي النور خالص"},
        {"VOLUME","وطي الصوت شوية"},
        {"VOLUME","علي الصوت للآخر"},
        {"SEARCH","دورلي على صيدلية قريبة"},
        {"SEARCH","فتش على مطعم قريب"},
        {"CALC","احسبلي ٢٥ في ٤"},
        {"ALARM","نبهني على ٧ الصبح"},
        {"CALENDAR","ضيف موعد بكرة العصر"},
        {"NOTE","اكتب ملاحظة عشان أشتري عيش"},
        {"STATUS","انشر حالة على الواتس"},
        {"REMIND","فكرني بعد ساعة بالحاجة دي"},
        {"TIMER","مؤقت عشر دقايق"},
        {"OPEN","افتح الكاميرا شوية"},
    };

    /** The model agent's saidi set, verbatim: intent, sentence. */
    static final String[][] SAIDI = {
        {"CALL","نادي محمود على التليفون"},
        {"CALL","كلم ماما يا ولد"},
        {"OPEN","افتح الواتس يا ابني"},
        {"OPEN","شغل يوتيوب هنا"},
        {"SEND","ابعت رسالة لسارة"},
        {"SEND","قول لمحمود اني جاي من هنا"},
        {"TORCH","شغل الكشاف هنا"},
        {"TORCH","طفي النور دح"},
        {"VOLUME","وطي الصوت دح"},
        {"VOLUME","علي الصوت قوي"},
        {"SEARCH","فتشلي على صيدلية"},
        {"SEARCH","دور على مطعم هنا"},
        {"CALC","احسب ٢٥ في ٤"},
        {"ALARM","نبهني ٧ الصبح"},
        {"CALENDAR","ضيف موعد بكرة"},
        {"NOTE","اكتب ملاحظة اشتري عيش"},
        {"STATUS","انشر حالة"},
        {"REMIND","فكرني بعد ساعة"},
        {"TIMER","مؤقت عشر دقايق"},
        {"OPEN","افتح الكاميرا يا ولد"},
    };

    /** The model agent's hard rural set, verbatim: intent, sentence. */
    static final String[][] HARD_RURAL = {
        {"CALL","دق على محمود"},
        {"CALL","طلع لي محمود في السلك"},
        {"VOLUME","دنّي الصوت"},
        {"TORCH","شيل النور"},
        {"SEARCH","روح جيب لي صيدلية"},
        {"SEND","ودّي رسالة لسارة"},
        {"ALARM","صحّيني على ٧"},
        {"OPEN","فك الواتس"},
        {"NOTE","حوّل لي ملاحظة"},
        {"CALENDAR","سجّل موعد بكرة"},
    };

    /** The model agent's hard saidi set, verbatim: intent, sentence. */
    static final String[][] HARD_SAIDI = {
        {"CALL","دق على محمود"},
        {"CALL","عايز أهدر مع محمود"},
        {"VOLUME","دنّي الصوت دح"},
        {"TORCH","شيل الكشاف"},
        {"SEARCH","فتّش لي على حداد"},
        {"SEND","وصّل رسالة لسارة"},
        {"ALARM","صحّيني ٧"},
        {"OPEN","فك يوتيوب"},
        {"NOTE","اكتب لي حاجة في الملاحظات"},
        {"CALENDAR","سجّل موعد بكرة"},
    };
}
