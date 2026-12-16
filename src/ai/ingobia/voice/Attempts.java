package ai.ingobia.voice;

/**
 * كم مرة قال الطلب لحد ما اتنفذ، وهل ساب.
 *
 * <p>كل الأرقام في المشروع بتعدّ الجملة. الجملة مش طلب: لما التطبيق يسأل، اللي بيتكلم لازم يقول حاجة كمان، ولو ماقالش
 * الطلب ماحصلش. الصنف ده بيعرف الفرق: بيبدأ محاولة أول ما يجيله طلب، وبيزوّدها كل مرة التطبيق يسأل فيها، وبيسجل
 * «اتنفذ» لما الطلب يتم، و«ساب» لما يعدّي وقت من غير رد أو لما يبدأ طلب تاني وهو لسه بيسأل.
 *
 * <p>مفيش هنا وقت حقيقي: الوقت بيتقرا من بره (now)، عشان يتقاس في الفحص بدل ما يتخمّن.
 */
public final class Attempts {

    /** المدة اللي بعدها السؤال يبقى تخلي: لو ماردش عليها في الوقت ده، الطلب خلص بالسكوت. */
    public static final long TTL_MS = 90000L;

    /** أكتر من كده محاولات = الطلب ده كان تعب، وبيتسجل كده حتى لو اتنفذ. */
    public static final int TIRING = 3;

    static final class Open {
        final String key;
        final long startedAt;
        int turns;
        long lastAt;
        Open(String k, long now) { key = k; startedAt = now; lastAt = now; turns = 1; }
    }

    private static Open open = null;

    // العدادات: كلها تبدأ من صفر مع كل تشغيل، ومفيش أرقام بتتخزن على التليفون
    private static int firstTime, secondTime, later, gaveUp, tiring;

    private Attempts() { }

    /**
     * طلب جديد. لو كان فيه طلب مفتوح لسه بيسأل، ده تخلي: اللي بيتكلم ماردش على السؤال وبدأ من الأول.
     */
    public static synchronized void start(String said, long now) {
        if (open != null) {
            if (now - open.lastAt >= TTL_MS) gaveUp++;
            else if (open.turns >= 1) gaveUp++;      // ساب السؤال وبدأ طلب تاني
        }
        open = new Open(said == null ? "" : said.trim(), now);
    }

    /** التطبيق سأل عن حاجة ناقصة: المحاولة زادت، والساعة بقت من دلوقتي. */
    public static synchronized void asked(long now) {
        if (open == null) return;
        open.turns++;
        open.lastAt = now;
    }

    /** الطلب اتنفذ. */
    public static synchronized void acted(long now) {
        if (open == null) return;
        if (open.turns <= 1) firstTime++;
        else if (open.turns == 2) secondTime++;
        else later++;
        if (open.turns >= TIRING) tiring++;
        open = null;
    }

    /** عدّى وقت من غير رد على السؤال: الطلب خلص بالسكوت. */
    public static synchronized void check(long now) {
        if (open != null && now - open.lastAt >= TTL_MS) {
            gaveUp++;
            open = null;
        }
    }

    public static synchronized boolean waiting() { return open != null; }

    public static synchronized int turns() { return open == null ? 0 : open.turns; }

    /** الأرقام بكلامه، وكل رقم معاه مقامه. */
    public static synchronized String report() {
        int done = firstTime + secondTime + later;
        int all = done + gaveUp;
        if (all == 0) return "لسه مفيش طلبات";
        return "من أول مرة " + pct(firstTime, all) + "، ومن تاني مرة " + pct(secondTime, all)
                + "، وبعد كده " + pct(later, all) + "، وساب " + pct(gaveUp, all)
                + " (من " + arabic(all) + " طلب)";
    }

    static String pct(int part, int whole) {
        if (whole == 0) return "٠٪";
        return arabic((int) Math.round(100.0 * part / whole)) + "٪";
    }

    /** A number in his digits: what he reads, not what the machine prints. */
    static String arabic(int v) {
        String d = String.valueOf(v);
        StringBuilder b = new StringBuilder(d.length());
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('٠' + (c - '0')) : c);
        }
        return b.toString();
    }

    public static synchronized void reset() {
        open = null;
        firstTime = 0; secondTime = 0; later = 0; gaveUp = 0; tiring = 0;
    }

    public static synchronized int gaveUpCount() { return gaveUp; }
    public static synchronized int tiringCount() { return tiring; }
}
