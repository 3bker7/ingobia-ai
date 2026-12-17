import ai.ingobia.voice.LeadVerb;

/** The verb a sentence leads with decides what it is, and a sentence with no verb at all decides nothing. */
public final class LeadVerbTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("a note verb leads a note", "NOTE".equals(LeadVerb.of("اكتب في الملاحظات أكلم صاحب الشغل")));
        ok("«سجل» too", "NOTE".equals(LeadVerb.of("سجل عندك أكلم صاحب الشغل")));
        ok("«خلي بالك» too", "NOTE".equals(LeadVerb.of("خلي بالك من أكلم صاحب الشغل")));
        ok("a reminder verb leads a reminder", "REMIND".equals(LeadVerb.of("ذكرني اني أروح البنك")));
        ok("and «فكرني»", "REMIND".equals(LeadVerb.of("فكرني بعدين بأكلم صاحب الشغل")));
        ok("a call verb leads a call", "CALL".equals(LeadVerb.of("كلم ماما")));
        ok("an open verb leads an open", "OPEN".equals(LeadVerb.of("افتح يوتيوب")));
        ok("a sentence that leads with no verb decides nothing", LeadVerb.of("ايه أحسن موبايل في السعر ده").equals(""));
        ok("and nothing at all decides nothing", LeadVerb.of("").equals("") && LeadVerb.of(null).equals(""));

        System.out.println("LeadVerbTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
