import ai.ingobia.voice.Heard;

/**
 * The page that shows him what was heard: what it says, what it must never say, and that it survives a
 * restart without becoming a document.
 */
public class HeardTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, Object got, Object want) {
        ok(what + " (got " + got + ", want " + want + ")", got == null ? want == null : got.equals(want));
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    public static void main(String[] a) {
        Heard.clear();

        Heard.add("اتصل على محمود", "CALL");
        Heard.add("كلام ملوش معنى", "");
        Heard.add("افتح الواتساب", "OPEN");
        Heard.wrong();                       // he corrected the last one

        eq("three requests were kept", Heard.count(), 3);
        String page = Heard.page();
        ok("the page says where it lives", has(page, "على تليفونك بس"));
        ok("and that it is not sent anywhere", has(page, "مش بيتبعت لحد"));
        ok("what was heard is shown as it was heard", has(page, "«اتصل على محمود»"));
        ok("what was understood is in his words, not a code", has(page, "فهمت: اتصال"));
        ok("a code never appears on the page", !has(page, "CALL"));
        ok("a refusal says so plainly", has(page, "مفهمتش حاجة"));
        ok("a correction is marked as heard wrong", has(page, "سمع غلط"));
        ok("the understood one is not marked wrong", !Heard.line(Heard.all().get(0)).contains("سمع غلط"));

        // ---- the newest request is the one a correction refers to ----
        Heard.clear();
        Heard.add("قول لمحمود اني جاي", "SEND");
        Heard.wrong();
        eq("the newest entry takes the correction", Heard.all().get(0).verdict, Heard.WRONG);

        // ---- it survives a restart, and stays short ----
        String saved = Heard.encode();
        Heard.clear();
        eq("cleared", Heard.count(), 0);
        Heard.load(saved);
        eq("loaded back", Heard.count(), 1);
        eq("with the same verdict", Heard.all().get(0).verdict, Heard.WRONG);
        eq("and the same words", Heard.all().get(0).said, "قول لمحمود اني جاي");

        Heard.clear();
        for (int i = 0; i < Heard.MAX + 5; i++) Heard.add("جملة " + i, "CALL");
        eq("the page is capped", Heard.count(), Heard.MAX);
        ok("the oldest went first", Heard.all().get(0).said.equals("جملة 5"));

        // ---- a broken saved line is skipped, the rest survives ----
        Heard.clear();
        Heard.load("0\tاتصل على محمود\tCALL\nbroken line\n2\tقول لمحمود\tSEND");
        eq("the good lines survive a broken one", Heard.count(), 2);
        eq("and keep their verdicts", Heard.all().get(1).verdict, Heard.WRONG);

        // ---- nothing heard, nothing claimed ----
        Heard.clear();
        ok("an empty page says so", has(Heard.page(), "لسه مسمعتش"));
        Heard.add("   ", "CALL");
        eq("a blank request is not recorded", Heard.count(), 0);

        System.out.println("HeardTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
