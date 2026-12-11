import ai.ingobia.voice.Dict;

/** The dictionary rules: a recalled row never drives an action, and a capture outranks any row. */
public class DictTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    static final String TSV =
            "kind\tapp\tlabel_ar\tlabel_en\thint\tsource\tconfidence\n" +
            "deeplink\tcom.whatsapp\t\twa.me\t\thttps://faq.whatsapp.com\tdocumented\n" +
            "deeplink\tcom.facebook.katana\t\tfb://profile\t\tcatalogue:deeplinkx\tcatalogue\n" +
            "deeplink\tcom.google.android.youtube\t\tyoutube\t\tmodel\tmodel\n" +
            "label\tcom.facebook.katana\tالإعدادات\tSettings\ttab\tmodel\tmodel\n" +
            "label\tcom.tiktok\tالرسائل\tInbox\ttab\tmodel\tmodel\n";

    public static void main(String[] a) {
        Dict d = Dict.parse(TSV);
        eq("the header is skipped", "" + d.rows.size(), "5");

        // ---- a documented deep link may open something ----
        ok("a documented deep link may drive an action", Dict.mayDriveAction(d.rows.get(0)));
        ok("a catalogued deep link may too", Dict.mayDriveAction(d.rows.get(1)));
        // ---- a model's recall never may, whatever kind it is ----
        ok("a recalled deep link may not", !Dict.mayDriveAction(d.rows.get(2)));
        ok("a recalled label may not", !Dict.mayDriveAction(d.rows.get(3)));
        ok("a recalled label may still hint", Dict.mayHint(d.rows.get(3)));

        // ---- a capture is the authority ----
        Dict.Row fb = d.rows.get(3);           // model said: profile -> «الإعدادات»
        Dict.observe(fb, "الملف الشخصي", "CLICK");
        eq("one contradiction does not drop it", "" + fb.contradictions, "1");
        ok("it is still live after one", !fb.dropped());
        Dict.observe(fb, "الرئيسية", "CLICK");
        eq("two contradictions", "" + fb.contradictions, "2");
        ok("and now it is dropped", fb.dropped());
        ok("a dropped row may not hint", !Dict.mayHint(fb));
        eq("the live list excludes it", "" + d.live().size(), "4");

        // a capture that agrees confirms instead of contradicting
        Dict.Row good = d.rows.get(4);
        Dict.observe(good, "الرسائل", "CLICK");
        eq("a matching capture confirms", "" + good.confirms, "1");
        eq("and does not contradict", "" + good.contradictions, "0");

        // ---- the sentence in the log ----
        ok("the description counts what is documented and what is recalled", d.describe().contains("موثّق"));
        ok("and what was refused", d.describe().contains("اترفض"));

        // ---- an empty or broken table is empty, not a crash ----
        eq("nothing parses from nothing", "" + Dict.parse(null).rows.size(), "0");
        eq("a short line is ignored", "" + Dict.parse("a\tb\n").rows.size(), "0");
        ok("nothing in an empty table drives an action", !Dict.mayDriveAction(null));

        System.out.println("DictTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
