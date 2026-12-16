import ai.ingobia.voice.Coverage;

/**
 * The numbers of a reading walk, counted while it walks: how many screens it read, pressed, stopped at, and got wrong.
 *
 * <p>Ahmed, 16 December: measure it - an app of ten screens, how many did it know, how many times did it stop, how
 * many times was it wrong. A stop is not a failure, and a wrong press must never be able to hide.
 */
public class CoverageTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static void eq(String want, String got, String label) {
        t(want.equals(got), label + (want.equals(got) ? "" : " — want «" + want + "» got «" + got + "»"));
    }

    public static void main(String[] a) {
        // the four forms of a count, and the numbers as he reads them
        eq("شفت شاشة واحدة، ودوست زرار واحد، ووقفت مرة، وما غلطتش ولا مرة",
                Coverage.line(1, 1, 1, 0), "one of each is said in the singular");
        eq("شفت شاشتين، ودوست زرارين، ووقفت مرتين، وغلطت مرة",
                Coverage.line(2, 2, 2, 1), "two of each is said in the dual");
        eq("شفت ١٠ شاشات، ودوست ١٥ زرار، ووقفت ٥ مرات، وما غلطتش ولا مرة",
                Coverage.line(10, 15, 5, 0), "ten screens and fifteen presses");
        eq("شفت ١١ شاشة، ودوست ٢٠ زرار، ووقفت ١٢ مرة، وغلطت ٣ مرات",
                Coverage.line(11, 20, 12, 3), "past ten the count goes back to the singular form");

        // a walk over ten screens, counted as it goes
        String[][] app = {
                {"الرئيسية", "الحالة", "الرسائل", "الإعدادات"},
                {"الحالة", "نشر حالة", "عرض الحالة", "رجوع"},
                {"الرسائل", "بحث", "محادثة", "رجوع"},
                {"الإعدادات", "الملف الشخصي", "الإشعارات", "رجوع"},
                {"الملف الشخصي", "تعديل", "رجوع"},
                {"الإشعارات", "رجوع"},
                {"عرض الحالة", "رجوع"},
                {"محادثة", "اكتب رسالة", "رجوع"},
                {"تعديل", "رجوع"},
                {"بحث", "رجوع"},
        };
        Coverage c = new Coverage();
        for (int s = 0; s < app.length; s++) {
            c.saw("sig-" + s);
            for (int n = 1; n < app[s].length; n++) {
                if ("OPEN".equals(ai.ingobia.voice.Cover.verdict(app[s][n], "CLICK"))) c.pressed(app[s][n], "CLICK");
                else c.stopped(app[s][n], "CLICK");
            }
        }
        System.out.println("coverage walk: " + c.line());
        t(c.screens() == 10, "ten screens counted: " + c.screens());
        t(c.wrong() == 0, "nothing with an effect was pressed: " + c.wrong());
        t(c.stops() > 0, "it stopped where it must: " + c.stops());
        t(c.presses() > 0, "and it got through the buttons that only open: " + c.presses());
        eq("شفت ١٠ شاشات، ودوست ١٥ زرار، ووقفت ٥ مرات، وما غلطتش ولا مرة", c.line(), "the walk says its numbers");

        // the same screen twice is one screen
        Coverage twice = new Coverage();
        twice.saw("sig-1");
        twice.saw("sig-1");
        t(twice.screens() == 1, "a screen seen twice is still one screen: " + twice.screens());

        // a press that the rule should have refused is counted as wrong, never as a press
        Coverage bad1 = new Coverage();
        bad1.pressed("ابعت", "CLICK");
        t(bad1.wrong() == 1 && bad1.presses() == 0, "pressing something with an effect is wrong, not a press");
        System.out.println(bad == 0 ? "COVERAGE: PASS" : "COVERAGE: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
