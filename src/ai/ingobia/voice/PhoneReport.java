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
        sb.append("فتحت ").append(r.pages).append(r.pages == 1 ? " صفحة" : " صفحة");
        if (r.answer != null && r.answer.length() > 0) {
            sb.append('\n').append(r.answer);
        }
        if (r.pages <= 1) {
            sb.append("\n(اللفة ماقدرتش تكمل — ده مش نجاح)");
        }
        return sb.toString();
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
