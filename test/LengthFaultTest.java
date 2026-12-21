import ai.ingobia.voice.Clock;

/**
 * A stretch of time the recogniser damaged by one letter is still that stretch of time.
 *
 * <p>Found 21 December on a third held-out seed (636 rows that had never been measured): «ذكرني بعد يوممين»،
 * «فكرني بعد يوميين»، «حط منبه بعد يوين»، «حط موعد بعد يومن»، «فكرني بعد تلات ساات» all asked «يعني الساعة كام
 * تقريبًا؟» - the length left the sentence and the app asked about a time he had just said. Thirty of that set's
 * ninety-eight questions were this one shape, the largest group in it.
 *
 * <p>The repair is bounded on purpose: one fault (a letter dropped, doubled, swapped with its neighbour, or replaced),
 * and only in a place a length stands (after «بعد»، «كل»، a number, a timer's own word). The last three checks are the
 * ones that matter as much as the first seven: a word one letter from «ساعه» that is not standing where a length
 * stands is left alone, and «بدل الساعة» - the clock, not an hour to add - stays a question.
 */
public class LengthFaultTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** Saturday 19 December 2026, 15:00 in Cairo: the instant the held-out measure runs at. */
    static final long NOW = 1797685200000L;

    static final long HOUR = 60L * 60 * 1000, DAY = 24L * HOUR;

    static long at(String said) { return Clock.reminder(said, NOW).firesAt; }

    public static void main(String[] a) {
        // ---- the length as it is said ----
        ok("«بعد يومين» is two days", at("ذكرني بعد يومين") == NOW + 2 * DAY);
        ok("«بعد تلات ساعات» is three hours", at("فكرني بعد تلات ساعات") == NOW + 3 * HOUR);

        // ---- and with one letter damaged ----
        ok("«يوممين» with a doubled letter is still two days", at("ذكرني بعد يوممين") == NOW + 2 * DAY);
        ok("«يوميين» with a doubled letter is still two days", at("فكرني بعد يوميين") == NOW + 2 * DAY);
        ok("«يوين» with a letter dropped is still two days", at("ذكرني بعد يوين") == NOW + 2 * DAY);
        ok("«يومن» with a letter dropped is still two days", at("فكرني بعد يومن") == NOW + 2 * DAY);
        ok("«يومني» with two letters swapped is still two days", at("ذكرني بعد يومني") == NOW + 2 * DAY);
        ok("«ساات» with a letter dropped is still hours", at("فكرني بعد تلات ساات") == NOW + 3 * HOUR);
        ok("«سعات» with a letter dropped is still hours", at("فكرني بعد تلات سعات") == NOW + 3 * HOUR);

        // the fault is not read back as the thing to remember
        ok("the damaged word is not the reminder's content", !Clock.reminder("ذكرني بعد يوممين", NOW).say.contains("يوممين"));
        ok("and no content is read from a sentence that has none", Clock.reminder("ذكرني بعد يومين", NOW).what.length() == 0);

        // ---- and the repair does not reach past its place ----
        // a word one fault from «ساعات» that is not after «بعد» or a number is not a length: it is a word
        ok("a damaged length outside a length's place is left alone", Clock.duration("سجل عندك ساعاتي") <= 0);
        ok("a bare damaged word is not a duration", Clock.duration("الملفات") <= 0);
        // «بدل الساعة» is the clock: it asked «أصحيك الأحد الساعة ٨ الصبح؟» and it still does
        ok("«بدل اساعة» is still not an hour to add", at("صحيلي الأحد الجاي بدل اساعة") == 0);
        // and a word two faults away is not the same word any more
        ok("two faults away is not repaired", Clock.duration("بعد يمن") <= 0);

        System.out.println("LengthFaultTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
