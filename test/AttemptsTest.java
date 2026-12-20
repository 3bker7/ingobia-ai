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
        Attempts.turnStarted();          // the app asked inside the request turn, as it really does
        Attempts.start("نبهني", t0);
        Attempts.asked(t0 + 500);
        t(Attempts.turns() == 2, "a question makes it two turns: " + Attempts.turns());
        Attempts.finished(t0 + 3000, true);
        Attempts.turnEnded();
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
        Attempts.turnStarted();
        Attempts.start("حاجة", t0);
        Attempts.asked(t0 + 100);
        Attempts.asked(t0 + 200);
        Attempts.finished(t0 + 300, true);
        Attempts.turnEnded();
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
        t(Attempts.report().contains("فشلت بعد ما بدأت"), "and the report says so: " + Attempts.report());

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
        t(r2.contains("فشلت بعد ما بدأت"), "and the failed-after-starting number stands on its own: " + r2);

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
        t(Attempts.unprovenCount() == 1, "a started command with no verdict counts as started-with-no-proof: "
                + Attempts.unprovenCount());
        t(Attempts.gaveUpCount() == 0, "and it is not counted as giving up on a question: " + Attempts.gaveUpCount());
        // The same distinction holds when the timer closes a request, not just when a new request replaces it.
        Attempts.reset();
        Attempts.start("افتح واتساب", t0);
        Attempts.started(t0 + 100);
        long cutoff = t0 + 100 + Attempts.TTL_MS;
        Attempts.check(cutoff - 1);
        t(Attempts.waiting() && Attempts.unprovenCount() == 0, "a started request can still get its result before timeout");
        Attempts.check(cutoff);
        t(!Attempts.waiting() && Attempts.unprovenCount() == 1 && Attempts.gaveUpCount() == 0
                && Attempts.successCount() == 0 && Attempts.startedNotFinishedCount() == 0,
                "without a result, an expired started request is unproven, not a dropped question or a failure");
        Attempts.check(cutoff + 1000);
        t(Attempts.unprovenCount() == 1 && Attempts.report().contains("بدأت من غير دليل ١٠٠٪ (١)"),
                "checking again leaves the single simulated request counted once with its real outcome");

        // أربع حالات، أربع أرقام، مفيش جمع بينهم
        Attempts.reset();
        Attempts.start("أ", t0); Attempts.finished(t0 + 1, true);            // نجحت
        Attempts.start("ب", t0 + 2); Attempts.started(t0 + 3); Attempts.finished(t0 + 4, false);  // فشلت بعد ما بدأت
        Attempts.start("ج", t0 + 5); Attempts.started(t0 + 6); Attempts.start("د", t0 + 7);       // بدأت من غير دليل
        Attempts.start("هـ", t0 + 8); Attempts.asked(t0 + 9); Attempts.check(t0 + 9 + Attempts.TTL_MS); // ساب
        String r3 = Attempts.report();
        t(r3.contains("فشلت بعد ما بدأت") && r3.contains("بدأت من غير دليل") && r3.contains("٩٠ ثانية"),
                "the four outcomes are four numbers: " + r3);
        t(r3.contains("من ٥ طلب"), "with one denominator for all of them: " + r3);
        // دليل الفتح: الحزمة اللي قدامي هي اللي طلبتها، والفراغ مش نجاح
        t(ai.ingobia.voice.Launcher.opened("com.whatsapp", "com.whatsapp"), "the front package is the one asked for");
        t(ai.ingobia.voice.Launcher.opened("com.whatsapp", "com.whatsapp."), "and a trailing dot is the same package");
        t(!ai.ingobia.voice.Launcher.opened("", "com.whatsapp"), "an empty front is not a success");
        t(!ai.ingobia.voice.Launcher.opened("com.facebook.katana", "com.whatsapp"), "another app is not a success");
        t(!ai.ingobia.voice.Launcher.opened(null, "com.whatsapp"), "and nothing seen at all is not a success");
        // the same request said again after a question is one request, not two (owner review, 17 December):
        // before this it closed the first as «ساب» and counted the second as new, so one request with one question
        // read as two requests with one abandoned
        Attempts.reset();
        Attempts.attach(null);
        Attempts.start("افتح الواتساب", 1000L);
        Attempts.turnStarted(); Attempts.asked(2000L); Attempts.turnEnded();
        Attempts.start("افتح الواتساب", 3000L);
        String one = Attempts.dump();
        t(one.contains("|1|0|0|0|") || one.split("\\|")[5].equals("0"),
                "the same request again does not count the first as abandoned: " + one);
        Attempts.turnStarted(); Attempts.started(3500L); Attempts.finished(4000L, true); Attempts.turnEnded();
        String rep = Attempts.report();
        t(rep.startsWith("الطلبات: ١"), "and it is one request in the report: " + rep.split("\n")[0]);
        // two different requests are two
        Attempts.reset();
        Attempts.attach(null);
        Attempts.start("افتح الواتساب", 1000L);
        Attempts.turnStarted(); Attempts.started(1200L); Attempts.finished(1400L, true); Attempts.turnEnded();
        Attempts.start("كلم طارق", 2000L);
        Attempts.turnStarted(); Attempts.started(2200L); Attempts.finished(2400L, true); Attempts.turnEnded();
        t(Attempts.report().startsWith("الطلبات: ٢"), "two different requests are two: " + Attempts.report().split("\n")[0]);
        System.out.println(bad == 0 ? "ATTEMPTS: PASS" : "ATTEMPTS: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
