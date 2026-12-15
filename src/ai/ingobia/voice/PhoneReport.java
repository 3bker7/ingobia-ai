package ai.ingobia.voice;

/**
 * What the phone screen says after a browse run.
 *
 * <p>The report is the whole point of the button: it is what he photographs, so it has to be true, plain, and in his
 * words. Three cases and no fourth: a run that went somewhere (how many pages, and the path), a run that never got
 * past one page (which is not a success, and must say so), and a run that fell over (the error, named).
 *
 * <p>Pure, so the words on his screen are tested without a phone.
 */
public final class PhoneReport {

    private PhoneReport() { }

    /** The report for a finished run. */
    public static String of(Loop.Result r) {
        if (r == null) return "اللفة مارجعتش بأي نتيجة";
        StringBuilder sb = new StringBuilder();
        if (r.mode != null && r.mode.length() > 0) sb.append("الوضع: ").append(r.mode).append('\n');
        sb.append("فتحت ").append(r.pages).append(" صفحة");
        if (r.answer != null && r.answer.length() > 0) {
            sb.append('\n').append(r.answer);
        }
        // what it did, not only what it found: the photograph is evidence only if it shows the actions and what
        // came back after each one
        if (r.steps != null && !r.steps.isEmpty()) {
            sb.append('\n').append("اللي عملته:");
            int from = Math.max(0, r.steps.size() - 8);
            for (int i = from; i < r.steps.size(); i++) {
                sb.append('\n').append("• ").append(r.steps.get(i));
            }
        }
        return sb.toString();
    }

    /**
     * The report for the walk, where one page is a failure.
     *
     * <p>The difference matters: the answer mode can honestly answer from one page - it read it and said what was on
     * it - while the walk exists to keep moving, so stopping at one page is the thing it was meant not to do. Saying
     * «مش نجاح» about a good answer would be as wrong as calling a one-page walk a success.
     */
    public static String walk(Loop.Result r) {
        String base = of(r);
        if (r == null || r.pages <= 1) return base + "\n(اللفة ماقدرتش تكمل — ده مش نجاح)";
        return base;
    }

    /** The report for a run that threw: the error named, never hidden. */
    public static String failed(Throwable t) {
        String kind = t == null ? "خطأ" : t.getClass().getSimpleName();
        String said = t == null || t.getMessage() == null ? "" : " — " + t.getMessage();
        return "اللفة وقعت: " + kind + said;
    }

    /** The report when the screen reader is not switched on, which is the first thing that can be wrong. */
    public static String noPermission() {
        return "محتاج تشغّل «قراية الشاشة» الأول، من إعدادات الأندرويد";
    }
}
