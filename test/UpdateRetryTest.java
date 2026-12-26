import ai.ingobia.voice.UpdateNotice;

/**
 * The update that arrives damaged: one retry by itself, then the browser, and a cache the CDN cannot argue with.
 *
 * <p>main, 27 December: «إعادة محاولة واحدة على الأقل قبل الرسالة النهائية» and «كاش-باستر على المانيفست ورابط
 * الـAPK». The sentences are pinned here word for word, because the difference between them is the whole point: the
 * first one still has hope in it, the second one tells him where else to go, and neither one is «نزّل من المتصفح»
 * after a single failure.
 */
public class UpdateRetryTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        // 1. the three states, in the words he reads
        t(UpdateNotice.RETRY_AGAIN.equals("الملف اللي نزل مش سليم، هجرّب تاني"),
                "after one failure it says the file was not sound and that it will try again - got «" + UpdateNotice.RETRY_AGAIN + "»");
        t(UpdateNotice.RETRY_GIVE_UP.equals("مش قادر أنزّل التحديث دلوقتي — جرّب من المتصفح"),
                "after two it says it cannot download now and points at the browser - got «" + UpdateNotice.RETRY_GIVE_UP + "»");
        t(UpdateNotice.RETRY_BUTTON.equals("جرّب تاني"), "the button says «جرّب تاني», not «نزّل من المتصفح»");
        t(!UpdateNotice.RETRY_AGAIN.contains("المتصفح"), "the first failure does not send him to the browser");

        // 2. the rule: exactly one retry
        t(UpdateNotice.retryAfter(1), "the first failure retries by itself");
        t(!UpdateNotice.retryAfter(2), "the second failure does not");
        t(UpdateNotice.attempt(1).equals(UpdateNotice.RETRY_AGAIN), "one failure reads the first sentence");
        t(UpdateNotice.attempt(2).equals(UpdateNotice.RETRY_GIVE_UP), "two failures read the second");
        t(UpdateNotice.attempt(3).equals(UpdateNotice.RETRY_GIVE_UP), "and it stays the second after that");

        // 3. the cache-buster
        t(UpdateNotice.stamped("https://x/y.json", 123L).equals("https://x/y.json?x=123"),
                "the manifest address carries the time");
        t(UpdateNotice.stamped("https://x/y.apk?a=1", 9L).equals("https://x/y.apk?a=1&x=9"),
                "an address that already has a query keeps it and adds the time");
        t(UpdateNotice.stamped("", 9L).equals("") && UpdateNotice.stamped(null, 9L).equals(""),
                "nothing stays nothing");
        t(!UpdateNotice.stamped("https://x/y.json", 1L).equals(UpdateNotice.stamped("https://x/y.json", 2L)),
                "two downloads at two times are two different addresses");

        System.out.println(bad == 0 ? "PASS UpdateRetryTest" : "FAIL UpdateRetryTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
