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
        Attempts.finished(t0 + 1000, true);
        t(!Attempts.waiting(), "and it is closed once it is done");
        t(Attempts.gaveUpCount() == 0, "nothing was given up");
        t(Attempts.report().contains("من أول مرة"), "the report names the first time: " + Attempts.report());

        // طلب احتاج سؤال واحد
        Attempts.reset();
        Attempts.start("نبهني", t0);
        Attempts.asked(t0 + 500);
        t(Attempts.turns() == 2, "a question makes it two turns: " + Attempts.turns());
        Attempts.finished(t0 + 3000, true);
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
        Attempts.finished(t0 + 2000, true);
        t(Attempts.gaveUpCount() == 1, "and the new one is counted on its own");

        // طلب تعب: تلات محاولات
        Attempts.reset();
        Attempts.start("حاجة", t0);
        Attempts.asked(t0 + 100);
        Attempts.asked(t0 + 200);
        Attempts.finished(t0 + 300, true);
        t(Attempts.tiringCount() == 1, "three turns is counted as a tiring request: " + Attempts.tiringCount());

        // والأرقام بتتقال بالمقام
        Attempts.reset();
        Attempts.start("أ", t0);
        Attempts.finished(t0 + 1, true);
        Attempts.start("ب", t0 + 2);
        Attempts.asked(t0 + 3);
        Attempts.check(t0 + 3 + Attempts.TTL_MS);
        String r = Attempts.report();
        t(r.contains("من ٢ طلب"), "every number carries its denominator: " + r);
        t(r.contains("٥٠"), "and the percentages are his digits: " + r);

        // «بدأ» مش «نجح»: تلات حالات لازم يتسجلوا «بدأ ومكملش»
        Attempts.reset();
        Attempts.start("ابعت لمحمود", t0);
        Attempts.started(t0 + 100);
        Attempts.finished(t0 + 200, false);            // الأمر بدأ وبعدين فشل
        t(Attempts.successCount() == 0, "a command that started and failed is not a success");
        t(Attempts.startedNotFinishedCount() == 1, "it is counted as started and not finished: "
                + Attempts.startedNotFinishedCount());
        t(Attempts.report().contains("بدأت ومكملتش"), "and the report says so: " + Attempts.report());

        Attempts.reset();
        Attempts.start("افتح واتساب", t0);
        Attempts.started(t0 + 100);
        Attempts.finished(t0 + 200, false);            // التأكيد اتلغى
        t(Attempts.successCount() == 0, "a cancelled confirmation is not a success");

        Attempts.reset();
        Attempts.start("شغل الكشاف", t0);
        Attempts.started(t0 + 100);
        Attempts.finished(t0 + 200, false);            // التطبيق مافتحش
        t(Attempts.successCount() == 0, "an app that did not open is not a success");

        // والرقمين مش بيتجمعوش: «ساب السؤال» ليه مقامه لوحده
        Attempts.reset();
        Attempts.start("أ", t0);
        Attempts.finished(t0 + 1, true);
        Attempts.start("ب", t0 + 2);
        Attempts.asked(t0 + 3);
        Attempts.check(t0 + 3 + Attempts.TTL_MS);
        String r2 = Attempts.report();
        t(r2.contains("٩٠ ثانية"), "the give-up rule is named with its own number: " + r2);
        t(r2.contains("بدأت ومكملتش"), "and the started-not-finished number stands on its own: " + r2);

        // وأمانة: لو النجاح مش متوصل بدليل، التقرير بيقول كده بدل ما يبان كأن التطبيق فشل في كل حاجة
        Attempts.reset();
        Attempts.start("افتح واتساب", t0);
        Attempts.started(t0 + 100);
        t(Attempts.report().contains("مفيش نتيجة متأكدة"), "the report admits when no success proof is wired: "
                + Attempts.report());
        // أمر بدأ ومحدش أكد نتيجته: «بدأ ومكملش»، مش «ساب السؤال»
        Attempts.reset();
        Attempts.start("ابعت لمحمود", t0);
        Attempts.started(t0 + 100);
        Attempts.start("افتح واتساب", t0 + 5000);
        t(Attempts.startedNotFinishedCount() == 1, "a started command that never closed counts as started-not-finished: "
                + Attempts.startedNotFinishedCount());
        t(Attempts.gaveUpCount() == 0, "and it is not counted as giving up on a question: " + Attempts.gaveUpCount());
        System.out.println(bad == 0 ? "ATTEMPTS: PASS" : "ATTEMPTS: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
