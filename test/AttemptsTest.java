import ai.ingobia.voice.Attempts;

/**
 * المحاولة مش الجملة: كام مرة قال الطلب، وهل ساب.
 *
 * <p>موس، مراجعة الأرقام ١٦ ديسمبر: «سأل» عندنا أمان، وعند اللي بيتكلم فشل. الصنف ده بيعدّ المحاولات، والفحص ده
 * بيثبت إن العدّ بيعرف الفرق بين طلب اتنفذ من أول مرة، وطلب احتاج سؤال، وطلب اللي بيتكلم سابه.
 */
public class AttemptsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        long t0 = 1000000L;

        // طلب اتنفذ من أول مرة
        Attempts.reset();
        Attempts.start("نبهني ٧ الصبح", t0);
        t(Attempts.turns() == 1, "a new request starts at one turn: " + Attempts.turns());
        Attempts.acted(t0 + 1000);
        t(!Attempts.waiting(), "and it is closed once it is done");
        t(Attempts.gaveUpCount() == 0, "nothing was given up");
        t(Attempts.report().contains("من أول مرة"), "the report names the first time: " + Attempts.report());

        // طلب احتاج سؤال واحد
        Attempts.reset();
        Attempts.start("نبهني", t0);
        Attempts.asked(t0 + 500);
        t(Attempts.turns() == 2, "a question makes it two turns: " + Attempts.turns());
        Attempts.acted(t0 + 3000);
        t(Attempts.report().contains("من تاني مرة"), "and the report says it took a second time: " + Attempts.report());

        // طلب اللي بيتكلم سابه: عدّى الوقت من غير رد
        Attempts.reset();
        Attempts.start("فكرني", t0);
        Attempts.asked(t0 + 500);
        Attempts.check(t0 + 500 + Attempts.TTL_MS);
        t(!Attempts.waiting(), "the question runs out after its time");
        t(Attempts.gaveUpCount() == 1, "and the request is counted as given up: " + Attempts.gaveUpCount());

        // وبدأ طلب تاني وهو لسه بيسأل = ساب الأول
        Attempts.reset();
        Attempts.start("فكرني", t0);
        Attempts.asked(t0 + 500);
        Attempts.start("نبهني ٧ الصبح", t0 + 1000);
        t(Attempts.gaveUpCount() == 1, "a new request while a question is open counts the first as given up: "
                + Attempts.gaveUpCount());
        Attempts.acted(t0 + 2000);
        t(Attempts.gaveUpCount() == 1, "and the new one is counted on its own");

        // طلب تعب: تلات محاولات
        Attempts.reset();
        Attempts.start("حاجة", t0);
        Attempts.asked(t0 + 100);
        Attempts.asked(t0 + 200);
        Attempts.acted(t0 + 300);
        t(Attempts.tiringCount() == 1, "three turns is counted as a tiring request: " + Attempts.tiringCount());

        // والأرقام بتتقال بالمقام
        Attempts.reset();
        Attempts.start("أ", t0);
        Attempts.acted(t0 + 1);
        Attempts.start("ب", t0 + 2);
        Attempts.asked(t0 + 3);
        Attempts.check(t0 + 3 + Attempts.TTL_MS);
        String r = Attempts.report();
        t(r.contains("من ٢ طلب"), "every number carries its denominator: " + r);
        t(r.contains("٥٠"), "and the percentages are his digits: " + r);

        System.out.println(bad == 0 ? "ATTEMPTS: PASS" : "ATTEMPTS: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
