import ai.ingobia.voice.*;
public class Check {
    static int bad = 0;
    static void t(String phrase, int want) {
        Command c = CommandParser.parse(phrase);
        boolean ok = c.type == want;
        if (!ok) bad++;
        System.out.println((ok ? "OK   " : "BAD  ") + want + " got " + c.typeName() + " | " + phrase);
    }
    static void e(String text, boolean wantReject) {
        boolean got = Echo.reject(text);
        if (got != wantReject) bad++;
        System.out.println((got == wantReject ? "OK   " : "BAD  ") + "reject(" + text + ")=" + got);
    }

    static void s(String a, String b, boolean want) {
        boolean got = Translit.same(a, b);
        if (got != want) bad++;
        System.out.println((got == want ? "OK   " : "BAD  ") + "same(" + a + "," + b + ")=" + got);
    }
    public static void main(String[] a) {
        t("مين آخر حد كلمني", Command.LAST_CALL);
        t("مين اخر حد اتصل عليا", Command.LAST_CALL);
        t("المكالمات اللي مردتش عليها", Command.MISSED_CALLS);
        t("مكالمات فايتة", Command.MISSED_CALLS);
        t("اتصل على محمود", Command.CALL);
        t("افتح انستجرام", Command.OPEN_APP);
        t("call Mahmoud", Command.CALL);
        t("انشر حالة صلي على النبي", Command.WA_STATUS);
        s("محمود", "Mahmoud", true);
        s("أحمد", "Ahmed", true);
        s("محمد", "Mohamed", true);
        s("سارة", "Sara", true);
        s("مصطفى", "Mostafa", true);
        s("محمود", "Mostafa", false);
        t("اقرا عن الذكاء الاصطناعي", Command.BROWSE);
        t("اقرأ عن تعلم الآلة", Command.BROWSE);
        t("اتصفح عن الشبكات العصبية", Command.BROWSE);
        t("دور في يوتيوب على قرآن", Command.SEARCH_IN);
        t("ابحث في سبوتيفاي عن سورة البقرة", Command.SEARCH_IN);
        t("شغل قرآن", Command.OPEN_APP);
        e("هتتكلم مع محمود", true);
        e("مش قادر أفتح واتساب", true);
        e("مش فاهم الأمر", true);
        e("خلصت الشغل، اتصل على محمود", false);
        e("بسمعك", false);
        e("بتكلم محمود", false);
        e("شكرا للمشاهده", true);
        e("اتصل على محمود", false);
        e("", true);
        e("ا", true);
        System.out.println(bad == 0 ? "ALL PASS" : (bad + " FAILED"));
    }
}
