import ai.ingobia.voice.Loop;
import ai.ingobia.voice.Pages;
import ai.ingobia.voice.PhoneReport;

/**
 * The words on the phone's screen after a browse run.
 *
 * <p>This is what he photographs, so it is held to three things: it says how far it got, it never calls a one-page
 * run a success, and when it falls over it names the error instead of going quiet.
 */
public class PhoneReportTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static Loop.Result result(int pages, String answer) {
        try {
            java.lang.reflect.Constructor<Loop.Result> c = Loop.Result.class
                    .getDeclaredConstructor(String.class, int.class, int.class, String.class);
            c.setAccessible(true);
            return c.newInstance(answer, pages, 0, "عميق");
        } catch (Throwable e) {
            throw new RuntimeException(e);
        }
    }

    public static void main(String[] a) {
        String five = PhoneReport.walk(result(5, "قريت " + Pages.count(5) + ": أ ← ب ← ج ← د ← ه"));
        t(five.contains("فتحت " + Pages.count(5)), "it says how many pages, in his words: " + five.split("\n")[0]);
        t(five.contains("قريت " + Pages.count(5)), "and carries the path it walked");
        t(!five.contains("مش نجاح"), "a five-page run is not called a failure");

        t(Pages.count(1).equals("صفحة واحدة") && Pages.count(2).equals("صفحتين")
                && Pages.count(5).endsWith("صفحات") && Pages.count(12).endsWith("صفحة"),
                "one page, two, five and twelve are each said right: " + Pages.count(12));

        String one = PhoneReport.walk(result(1, "قريت " + Pages.count(1) + ": أ"));
        t(one.contains("مش نجاح"), "a one-page walk says plainly that it is not a success: " + one);
        String answered = PhoneReport.of(result(1, "الذكاء الاصطناعي فرع من علوم الحاسب."));
        t(!answered.contains("مش نجاح"), "but an answer from one page is not called a failure: " + answered);
        t(answered.contains("الوضع"), "and the report says which mode ran: " + answered.split("\n")[0]);

        String fell = PhoneReport.failed(new IllegalStateException("مفيش متصفح"));
        t(fell.contains("وقعت") && fell.contains("مفيش متصفح"), "a crash is named, not hidden: " + fell);

        // what it did is on the screen, not only what it found: the report is the evidence
        Loop.Result withSteps = result(3, "قريت 3 صفحة: أ ← ب ← ج");
        java.util.List<String> steps = new java.util.ArrayList<String>();
        steps.add("فتحت: أ");
        steps.add("دوست على «ب» — والصفحة بقت: ب");
        steps.add("دوست على «ج» — والصفحة ماجاتش، فوقفت");
        try {
            java.lang.reflect.Field f = Loop.Result.class.getDeclaredField("steps");
            f.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.List<String> target = (java.util.List<String>) f.get(withSteps);
            target.addAll(steps);
        } catch (Throwable e) {
            throw new RuntimeException(e);
        }
        String withActions = PhoneReport.of(withSteps);
        t(withActions.contains("اللي عملته"), "the report says what it did: " + withActions.contains("اللي عملته"));
        t(withActions.contains("دوست على «ب»"), "and names what it pressed");
        t(withActions.contains("الصفحة ماجاتش"), "and says when a press changed nothing");

        t(PhoneReport.noPermission().contains("قراية الشاشة"), "a missing permission is said in his words");
        t(PhoneReport.of(null).length() > 0, "no result at all still answers with a sentence");

        System.out.println(bad == 0 ? "PASS PhoneReportTest" : "FAIL PhoneReportTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
