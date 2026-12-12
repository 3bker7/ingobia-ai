import ai.ingobia.voice.Hybrid;

/**
 * The last-request-verb rule, held to the cases it exists for: an old man's sentence is long, he corrects
 * himself halfway, and the request is at the end. It must never shorten a sentence it was not asked to.
 */
public class HybridTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void same(String said) {
        ok("left alone: " + said, said.equals(Hybrid.of(said)));
        ok("not reported as changed: " + said, !Hybrid.fired(said));
    }

    static void becomes(String said, String want) {
        String got = Hybrid.of(said);
        ok("«" + said + "» -> «" + want + "» (got «" + got + "»)", want.equals(got));
    }

    public static void main(String[] a) {
        // short and plain: untouched, so nothing changes for the commands that already work
        same("افتح واتساب");
        same("اتصل على محمود");
        same("انشر حالة صلي على النبي");
        same("احسب ٢٥ في ٤");

        // a correction marker: everything before the last one is not what he wants
        becomes("لا لا افتح الكشاف", "افتح الكشاف");
        becomes("قصدي كلم سمر", "كلم سمر");
        becomes("استنى ابعت لمحمود اني جاي", "ابعت لمحمود اني جاي");
        becomes("مش كده نبهني الساعة سبعة", "نبهني الساعة سبعة");
        ok("a correction marker alone is a change", Hybrid.fired("قصدي كلم سمر"));

        // nine words or more, with a request verb: the tail from the last verb
        String longSay = "يا ابني انا قاعد في البيت من الصبح ومحتاج اروح عند بنتي دلوقتي افتح الواتساب";
        ok("a long sentence is read from the last verb", Hybrid.fired(longSay));
        ok("the tail starts at the verb", Hybrid.of(longSay).startsWith("افتح الواتساب"));
        // eight words is not long enough, and must not be shortened
        same("انا قاعد في البيت دلوقتي وعايز اروح افتح");

        // a long sentence with no request verb in it is talk, not a request
        same("يا ابني انا قاعد في البيت من الصبح ومحتاج اروح عند بنتي النهاردة بدري");

        // a one-word tail is too little to classify, so the clause is kept
        becomes("قصدي افتح", "افتح");

        // nothing said, nothing to do
        ok("null is safe", "".equals(Hybrid.of(null)));
        ok("empty is safe", "".equals(Hybrid.of("")));
        ok("null did not fire", !Hybrid.fired(null));

        System.out.println("HybridTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
