import ai.ingobia.voice.Tour;

/**
 * A tour that cannot be faked.
 *
 * <p>Two things this has to catch, and both are the failure mode of a browsing agent. A page that redrew while
 * staying the same page is not a page visited. And a claim with no source in the page's own text is not
 * understanding, it is a sentence that happens to sound right.
 */
public class TourTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        Tour tour = new Tour();
        t(tour.count() == 0 && tour.said().contains("لسه"), "an empty tour says it has been nowhere");

        t(tour.arrived("الذكاء الاصطناعي - ويكيبيديا", "chrome:1:40"), "the first page is counted");
        t(tour.count() == 1, "one page");

        // the same page again: a banner loaded, the screen redrew, the title did not change
        t(!tour.arrived("الذكاء الاصطناعي - ويكيبيديا", "chrome:1:52"), "the same title is not a new page");
        t(tour.count() == 1, "still one page");
        t(tour.lastWhy().contains("نفس الصفحة"), "and it says why: " + tour.lastWhy());

        // the title changed but the screen did not: not believable either
        t(!tour.arrived("تعلم الآلة - ويكيبيديا", "chrome:1:52"), "a new title on an unmoved screen is not a new page");
        t(tour.count() == 1, "still one page");

        t(tour.arrived("تعلم الآلة - ويكيبيديا", "chrome:1:61"), "a different title and a moved screen is a page");
        t(tour.count() == 2, "two pages");

        // a claim needs a source that is actually in the page
        String pageText = "تعلم الآلة هو فرع من فروع الذكاء الاصطناعي يهتم ببناء أنظمة تتعلم من البيانات";
        t(!tour.claim("الذكاء الاصطناعي بيستخدم بيانات", "", pageText), "a claim with no source is refused");
        t(!tour.claim("الذكاء الاصطناعي بيستخدم بيانات", "مش موجود في الصفحة", pageText),
                "a source that is not in the page is refused");
        t(tour.claim("تعلم الآلة بيتبني على البيانات", "تتعلم من البيانات", pageText), "a claim with its source is accepted");
        t(tour.understood() == 1, "one page understood, and the other one not");

        t(tour.said().contains("تعلم الآلة") && tour.said().contains("الذكاء الاصطناعي"), "the tour lists both pages");
        t(tour.said().contains("صفحتين") || tour.said().contains("٢ صفحات"), "and says how many it can prove: " + tour.said().replace('\n', ' '));

        System.out.println(bad == 0 ? "PASS TourTest" : "FAIL TourTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
