import ai.ingobia.voice.DisplaySay;

/** «زود الإضاءة مش بشوف» is answered honestly, and «شغل الفلاش» is not a display question. */
public class DisplaySayTest {

    static int passed = 0, failed = 0;

    static void check(String what, boolean ok) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) {
        check("«زود الاضاءة مش بشوف» is brightness", DisplaySay.BRIGHT.equals(DisplaySay.kind("زود الاضاءة مش بشوف")));
        check("«خفت الاضاءة بتؤذيني» is brightness", DisplaySay.BRIGHT.equals(DisplaySay.kind("خفت الاضاءة بتؤذيني")));
        check("«اطفي الوضع الليلي» is the night mode", DisplaySay.NIGHT.equals(DisplaySay.kind("اطفي الوضع الليلي")));
        check("«زود حجم الخط مش بقرا كويس» is the font size",
                DisplaySay.FONT.equals(DisplaySay.kind("زود حجم الخط مش بقرا كويس")));
        check("«خفت حجم الخط» is the font size", DisplaySay.FONT.equals(DisplaySay.kind("خفت حجم الخط")));
        check("the line says what it cannot do", DisplaySay.line(DisplaySay.BRIGHT).contains("مش بعرف"));
        check("the line offers the display settings", DisplaySay.line(DisplaySay.BRIGHT).contains("إعدادات الشاشة"));
        check("the night line names the night mode", DisplaySay.line(DisplaySay.NIGHT).contains("الوضع الليلي"));
        check("the font line names the font", DisplaySay.line(DisplaySay.FONT).contains("الخط"));
        check("the torch is not a display question", DisplaySay.kind("شغل الفلاش").length() == 0);
        check("the volume is not a display question", DisplaySay.kind("الصوت واطي").length() == 0);
        check("a call is not a display question", DisplaySay.kind("كلم العيادة").length() == 0);
        check("a reminder is not a display question", DisplaySay.kind("نبهني بكرة الصبح").length() == 0);
        check("brightness with no request is not acted on", DisplaySay.kind("الاضاءة عالية").length() == 0);
        String armed = DisplaySay.arm(DisplaySay.FONT, 1000L);
        check("arming says the line", armed.contains("الخط"));
        check("the offer waits for the answer", DisplaySay.FONT.equals(DisplaySay.pending(2000L)));
        check("taking it spends it", DisplaySay.FONT.equals(DisplaySay.take()) && DisplaySay.pending(2000L) == null);
        DisplaySay.arm(DisplaySay.BRIGHT, 1000L);
        check("after the window it is gone", DisplaySay.pending(1000L + DisplaySay.LIFE_MS + 1) == null);
        check("the waiting line says it is waiting", DisplaySay.waitingLine().contains("مستني"));
        System.out.println("DisplaySayTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
