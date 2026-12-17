import ai.ingobia.voice.Section;

/** «الستوري بتاعت التليجرام» is a part of an app, and «انشر ستوري» is not that shape. */
public final class SectionTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("a story of an app", Section.app("الستوري بتاعت التليجرام").equals("التليجرام"));
        ok("with «بتاع»", Section.app("الستوري بتاع الانستجرام").equals("الانستجرام"));
        ok("two words for the app", Section.app("المحادثات بتاعت واتساب بزنس").equals("واتساب بزنس"));
        ok("another part", Section.app("البروفايل بتاعت الجيميل").equals("الجيميل"));
        ok("a post is not this shape", Section.app("انشر ستوري").equals(""));
        ok("a person is not an app part", Section.app("الشات بتاع محمود").equals("محمود"));
        ok("a plain app name is not a part", Section.app("افتح التليجرام").equals(""));
        ok("nothing at all", Section.app("").equals("") && Section.app(null).equals(""));

        System.out.println("SectionTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
