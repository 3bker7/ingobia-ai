import ai.ingobia.voice.Dict;

/** The dictionary rules on the real table format: a model row never opens, a capture outranks any row. */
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
            "kind\tapp\tkey\tvalue_ar\tvalue_en\tnode_hint\tsource\tconfidence\tnote\n" +
            "deeplink\tTelegram\ttg://resolve\tفتح قناة\topen channel\t-\thttps://core.telegram.org\tdocumented\t-\n" +
            "deeplink\tFacebook\tfb://profile\tالملف الشخصي\tprofile\t-\thttps://catalogue.example\tcommunity\t-\n" +
            "deeplink\tYouTube\tvnd.youtube://\tفتح يوتيوب\topen youtube\t-\tmodel\tmodel\t-\n" +
            "label\tFacebook\tprofile\tالإعدادات\tSettings\ttab\tmodel\tmodel\tshould be profile\n" +
            "label\tTikTok\tcompose\tالرسائل\tInbox\ttab\tmodel\tmodel\tinbox is not compose\n" +
            "label\tWhatsApp\tsearch\tبحث\tSearch\t-\tmodel\tmodel\t-\n";

    public static void main(String[] a) {
        Dict d = Dict.parse(TSV);
        eq("the header is skipped", "" + d.rows.size(), "6");
        eq("nothing rejected", "" + d.rejected, "0");

        // ---- documented opens, community opens, model never ----
        ok("a documented deep link opens", Dict.mayDriveAction(d.rows.get(0)));
        ok("a community deep link opens", Dict.mayDriveAction(d.rows.get(1)));
        ok("a model deep link never opens, whatever it claims", !Dict.mayDriveAction(d.rows.get(2)));
        ok("a model label never opens", !Dict.mayDriveAction(d.rows.get(3)));
        ok("a model label may still hint", Dict.mayHint(d.rows.get(3)));
        ok("a row with a dash hint carries no hint", !d.rows.get(0).hasHint());
        ok("a row with a real hint says so", d.rows.get(3).hasHint());

        // ---- a capture is the authority ----
        Dict.Row community = d.rows.get(1);
        Dict.observe(community, "الملف الشخصي", "CLICK");
        eq("a matching capture confirms", "" + community.confirms, "1");
        ok("and it keeps opening", Dict.mayDriveAction(community));
        Dict.observe(community, "الرئيسية", "CLICK");
        eq("one contradiction", "" + community.contradictions, "1");
        ok("a community row stops opening after one contradiction", !Dict.mayDriveAction(community));
        ok("but it is not dropped yet", !community.dropped());
        Dict.observe(community, "الأصدقاء", "CLICK");
        ok("two contradictions drop it", community.dropped());
        eq("the live list excludes it", "" + d.live().size(), "5");

        // a documented row still opens after a contradiction, and is only dropped on the second
        Dict.Row doc = d.rows.get(0);
        Dict.observe(doc, "حاجة تانية", "CLICK");
        ok("documented keeps opening after one contradiction", Dict.mayDriveAction(doc));

        // ---- the exact bad rows the table carries ----
        Dict.Row wrong = d.rows.get(3);              // model said profile -> «الإعدادات»
        Dict.observe(wrong, "الملف الشخصي", "CLICK");
        eq("the wrong recalled row is contradicted by a capture", "" + wrong.contradictions, "1");
        ok("and it still cannot open anything", !Dict.mayDriveAction(wrong));

        // ---- the log line keeps the source ----
        ok("the opened line names the source", Dict.openedLine(d.rows.get(0)).contains("core.telegram.org"));
        ok("and the confidence", Dict.openedLine(d.rows.get(0)).contains("documented"));

        // ---- counts and rejects ----
        eq("counts by confidence", "" + d.countConfidence(Dict.MODEL), "4");
        ok("the description reports rows, rejects and what can open", d.describe().contains("مرفوض"));
        eq("a short row is rejected", "" + Dict.parse("label\tapp\tkey\n").rejected, "1");
        eq("an unknown kind is rejected", "" + Dict.parse(
                "kind\tapp\tkey\ta\tb\t-\ts\tmodel\tn\nnonsense\tx\tk\ta\tb\t-\ts\tmodel\tn\n").rejected, "1");
        eq("nothing parses from nothing", "" + Dict.parse(null).rows.size(), "0");
        ok("nothing in an empty table opens", !Dict.mayDriveAction(null));

        System.out.println("DictTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
