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
        // THE LINE NAMES THE SIDE HE ASKED FOR (main, 26 December): «اطفي الوضع الليلي» was answered «مش بعرف أشغل
        // الوضع الليلي» - the app read the sentence and answered a different one. The guard runs over the app's own
        // verb lists, so a verb added later is covered.
        check("the night line he asked to switch off says off",
                DisplaySay.line(DisplaySay.NIGHT, "اطفي الوضع الليلي").contains("أقفل"));
        check("and switching it on says on",
                DisplaySay.line(DisplaySay.NIGHT, "شغل الوضع الليلي").contains("أشغل"));
        check("the font line he asked to shrink says shrink",
                DisplaySay.line(DisplaySay.FONT, "صغر الخط").contains("أصغّر"));
        check("and growing it says grow", DisplaySay.line(DisplaySay.FONT, "كبر الخط").contains("أكبّر"));
        check("the brightness line he asked to lower says lower",
                DisplaySay.line(DisplaySay.BRIGHT, "خفت الاضاءة").contains("أوطّي"));
        check("and raising it says raise", DisplaySay.line(DisplaySay.BRIGHT, "زود الاضاءة").contains("أزوّد"));
        check("«الوضع الداكن» is the same thing as the night mode",
                DisplaySay.NIGHT.equals(DisplaySay.kind("شغل الوضع الداكن")));
        int sides = 0;
        for (int i = 0; i < DisplaySay.OFF.length; i++) {
            sides++;
            if (!"OFF".equals(DisplaySay.side(DisplaySay.OFF[i] + " الوضع الليلي"))) {
                failed++; System.out.println("FAIL «" + DisplaySay.OFF[i] + "» is the off side");
            }
        }
        for (int i = 0; i < DisplaySay.DOWN.length; i++) {
            sides++;
            if (!"DOWN".equals(DisplaySay.side(DisplaySay.DOWN[i] + " الخط"))) {
                failed++; System.out.println("FAIL «" + DisplaySay.DOWN[i] + "» is the down side");
            }
        }
        if (sides > 10) passed++; else { failed++; System.out.println("FAIL the side rule ran over the verb lists"); }

        System.out.println("DisplaySayTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
