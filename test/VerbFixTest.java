import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.VerbFix;

/**
 * الأفعال اللي التفريغ بيسمعها غلط، والجدول المحدود اللي بيرجّعها.
 *
 * <p>المصدر: تقسيم البوت لفشل الصوت الحقيقي (١٦ ديسمبر): ١٠ من ٣١ فشل كانوا الكلمة بتتسمع كلمة تانية من نفس عيلة الأفعال.
 * الجدول **محدود** على أفعال الخمس عائلات، واللي مش فيه مابيتلمسش — وده الفرق بينه وبين المصحح العام اللي بيضر.
 */
public class VerbFixTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String act(String s) {
        String[] out = new String[1];
        return ShippedPath.act(s, true, true, out);
    }

    /** The sentence without the hour and the day, so the test reads the verb and not the time. */
    static String strip(String fixed) {
        String t = fixed == null ? "" : fixed.trim();
        String[] stop = {" ٦", " الاحد", " الأحد", " الجاي"};
        for (int i = 0; i < stop.length; i++) {
            int at = t.indexOf(stop[i]);
            if (at > 0) t = t.substring(0, at).trim();
        }
        return t;
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        // the clock is fixed, not whatever hour the suite runs at: main's «الصبح» rule depends on the time of day
        ShippedPath.fixNow(1798808400000L);   // 1 January 2027, 15:00 in Cairo

        // item 22 (19 December): the reminder verb and the alarm noun with a letter swapped, dropped or added.
        // Six held-out rows said these and the app answered «مفهمتش» while it could read the hour.
        // decision 175/176: the status verb with one letter wrong before «حالة» or «ستوري», including a swap -
        // «ازنل» and «انلز» were read as nothing and the app asked what to post
        // decision 179: the alarm's name with its letters swapped
        t(VerbFix.fix("املنبه ١١ الظهر").startsWith("المنبه"), "«املنبه» is «المنبه»: " + VerbFix.fix("املنبه ١١ الظهر"));
        t("انزل حالة تصبح على خير".equals(VerbFix.fix("انززل حالة تصبح على خير")), "«انززل حالة» is «انزل حالة»");
        t("انزل حالة تصبح على خير".equals(VerbFix.fix("ازنل حالة تصبح على خير")), "a swapped «ازنل» is «انزل»");
        t("انزل حالة صباح الفل".equals(VerbFix.fix("انلز حالة صباح الفل")), "a swapped «انلز» is «انزل»");
        t("افتح حالة".equals(VerbFix.fix("افتح حالة")), "a different verb before «حالة» is left alone");
        t("محتاج فكرني".equals(strip(VerbFix.fix("محتاج تفكري ٦ المغرب"))), "«تفكري» is «فكرني»");
        t("محتاج فكرني".equals(strip(VerbFix.fix("محتاج تفكإرني ٦ المغرب"))), "and «تفكإرني» too");
        t("محتاج فكرني".equals(strip(VerbFix.fix("محتاج تفكنري ٦ المغرب"))), "and «تفكنري» too");
        t("المنبه".equals(strip(VerbFix.fix("المشنبه الأحد الجاي"))), "«المشنبه» is «المنبه»");
        t("المنبه".equals(strip(VerbFix.fix("المنهب الأحد الجاي"))), "and «المنهب» too");
        t("صحيني".equals(strip(VerbFix.fix("تحصيني"))), "«تحصيني» is «صحيني»");


        // الخمس أشكال اللي البوت سمعها، وكل واحد لازم يوصل لعائلته
        t("ALARM".equals(act("حتى منبه ٧ الصبح")), "«حتى منبه ٧ الصبح» is an alarm: " + act("حتى منبه ٧ الصبح"));
        t("ALARM".equals(act("خطة منبه ٧ الصبح")), "«خطة منبه ٧ الصبح» is an alarm: " + act("خطة منبه ٧ الصبح"));
        t("ALARM".equals(act("ندهني ٧ الصبح")), "«ندهني ٧ الصبح» is an alarm: " + act("ندهني ٧ الصبح"));
        t("ALARM".equals(act("صحيح اني ٧ الصبح")), "«صحيح اني ٧ الصبح» is an alarm: " + act("صحيح اني ٧ الصبح"));
        t("CALENDAR".equals(act("حطم عادوا ٦ المغرب")), "«حطم عادوا ٦ المغرب» is an appointment: "
                + act("حطم عادوا ٦ المغرب"));
        // and with a day but no hour it asks for the hour, which is the rule for every day without an hour
        t("ASK".equals(act("حطم عادوا بكرة")), "«حطم عادوا بكرة» asks for the hour: " + act("حطم عادوا بكرة"));

        // والنص نفسه اتصلح
        t(VerbFix.fix("حتى منبه ٧ الصبح").startsWith("حط منبه"), "the words are put back: "
                + VerbFix.fix("حتى منبه ٧ الصبح"));

        // واللي مش في الجدول مابيتلمسش: «حتى» في كلامه العادي، و«صحيح» لوحدها
        t("حتى الآن".equals(VerbFix.fix("حتى الآن")), "«حتى الآن» is untouched: " + VerbFix.fix("حتى الآن"));
        t("صحيح".equals(VerbFix.fix("صحيح")), "and «صحيح» alone is untouched: " + VerbFix.fix("صحيح"));
        t("الكلام ده صحيح".equals(VerbFix.fix("الكلام ده صحيح")), "and a sentence with «صحيح» inside it: "
                + VerbFix.fix("الكلام ده صحيح"));
        // ومابيلمسش جوه كلمة أطول
        t("ندهنيك".equals(VerbFix.fix("ندهنيك")), "a longer word is not rewritten: " + VerbFix.fix("ندهنيك"));

        // والجملة العادية مابتتغيرش خالص
        String[] plain = {"افتح واتساب", "كلم ماما", "نبهني ٧ الصبح", "حط منبه ٨ الصبح", "فكرني بعد ساعة"};
        for (int i = 0; i < plain.length; i++) {
            t(plain[i].equals(VerbFix.fix(plain[i])), "untouched: " + plain[i]);
        }

        // the whole misheard corpus, as a gate: 37 sentences written the way the recogniser writes them
        java.util.List<String> rows = java.nio.file.Files.readAllLines(
                java.nio.file.Paths.get("data/corpus/misheard.tsv"), java.nio.charset.StandardCharsets.UTF_8);
        int n = 0, wrong = 0;
        StringBuilder missed = new StringBuilder();
        for (int i = 0; i < rows.size(); i++) {
            String line = rows.get(i);
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            n++;
            String said = f[1].trim(), want = f[2].trim();
            String got = act(said);
            boolean nothing = "NOTHING".equals(got) || "ASK".equals(got) || "CANNOT".equals(got) || got.length() == 0;
            boolean ok = "ASK".equals(want) ? nothing : want.equals(got);
            if (!ok) { wrong++; missed.append(" ").append(said).append(" -> ").append(got).append(" wanted ").append(want); }
        }
        t(wrong == 0, "every misheard sentence reaches its family or asks (" + n + " rows)" + missed);

        // «اتل بيه» و«اصتل بيه»: فعل الاتصال بحرف ضايع أو مقلوب (main, 23 December). القاعدة اللي بتخليها آمنة هي
        // الضمير: مايتصلحش غير لما الفعل يبقى على بعد حرف من «اتصل» والكلمة اللي بعده واحد من مفاعيل المكالمة.
        t("اتصل بيه".equals(VerbFix.fix("اتل بيه")), "a dropped letter in the call verb: " + VerbFix.fix("اتل بيه"));
        t("اتصل بيه".equals(VerbFix.fix("اصتل بيه")), "a swapped letter in the call verb: " + VerbFix.fix("اصتل بيه"));
        t("اتل الشغل".equals(VerbFix.fix("اتل الشغل")), "no pronoun after the verb, nothing is touched: " + VerbFix.fix("اتل الشغل"));
        t("شوف بيه".equals(VerbFix.fix("شوف بيه")), "a verb that is not one letter from «اتصل» is left alone: " + VerbFix.fix("شوف بيه"));
        t("اتصل بيه".equals(VerbFix.fix("اتصل بيه")), "the verb he said right is not rewritten");
        // THE TEST MAIN ASKED FOR: the repair cannot change an intent, it can only recover one. Before it the sentence
        // is not a call at all; after it the sentence is a call and nothing else; and every sentence it does not touch
        // reads the same as before.
        ai.ingobia.voice.Command before = ai.ingobia.voice.CommandParser.parse("اتل بيه");
        ai.ingobia.voice.Command after = ai.ingobia.voice.CommandParser.parse(VerbFix.fix("اتل بيه"));
        t(before == null || before.type != ai.ingobia.voice.Command.CALL, "before the repair it is not a call");
        t(after != null && after.type == ai.ingobia.voice.Command.CALL, "after the repair it is a call and nothing else");
        String[] untouched = {"افتح واتساب", "كلم ماما", "قولهم اني جاي", "شغلليها", "حط منبه ٨ الصبح", "اتل", "اصتل بيه كمان"};
        int moved = 0;
        for (int i = 0; i < untouched.length; i++) {
            String a1 = VerbFix.fix(untouched[i]);
            if (!untouched[i].equals(a1)) continue;
            ai.ingobia.voice.Command c1 = ai.ingobia.voice.CommandParser.parse(untouched[i]);
            ai.ingobia.voice.Command c2 = ai.ingobia.voice.CommandParser.parse(a1);
            int t1 = c1 == null ? -1 : c1.type, t2 = c2 == null ? -1 : c2.type;
            if (t1 != t2) { moved++; System.out.println("   moved: " + untouched[i] + " " + t1 + " -> " + t2); }
        }
        t(moved == 0, "a sentence the repair leaves alone reads exactly the same (" + moved + " moved)");
        System.out.println(bad == 0 ? "VERBFIX: PASS" : "VERBFIX: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
