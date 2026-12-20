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
        boolean started;
        long lastAt;
        Open(String k, long now) { key = k; startedAt = now; lastAt = now; turns = 1; }
    }

    private static Open open = null;

    // whether a request turn is running right now: a question asked inside it is about that request. A question
    // the app says at any other time (a notice, another screen talking) is not his attempt at anything.
    private static int turnsRunning = 0;

    // العدادات: كلها تبدأ من صفر مع كل تشغيل، ومفيش أرقام بتتخزن على التليفون.
    // «بدأ» مش «نجح»: الأمر اللي بدأ وفشل أو اتلغى أو التطبيق مافتحش بيتسجل «بدأ ومكملش»، مش نجاح
    private static int firstTime, secondTime, later, gaveUp, tiring;
    private static int startedCount, successCount, startedNotFinished, unproven;
    // requests the app itself ended before doing anything: it asked, it refused, or it found nothing. Counting
    // them as «ساب» blamed him for the app's own decision (16 December).
    private static int turnedDown;

    /** Where the counters live between runs: the phone's own file, or nothing in a test. */
    public interface Saver {
        void save(String line);
        String load();
    }

    private static Saver saver;

    /**
     * The counters are kept on the phone, not only in memory: a counter that starts from zero on every run cannot
     * tell him whether the app is getting better (16 December).
     */
    public static synchronized void attach(Saver s) {
        saver = s;
        if (s == null) return;
        try { load(s.load()); } catch (Throwable ignored) { }
    }

    /** One line, numbers only, so a broken file can never be read as something else. */
    public static synchronized String dump() {
        return "attempts2|" + firstTime + "|" + secondTime + "|" + later + "|" + gaveUp + "|" + tiring
                + "|" + startedCount + "|" + successCount + "|" + startedNotFinished + "|" + unproven
                + "|" + turnedDown;
    }

    /** Reads a line written by {@link #dump()}; anything else is ignored and changes nothing. */
    public static synchronized void load(String line) {
        if (line == null) return;
        String[] p = line.trim().split("\\|");
        if (p.length != 11 || !"attempts2".equals(p[0])) return;
        int[] v = new int[10];
        for (int i = 0; i < 10; i++) {
            try { v[i] = Integer.parseInt(p[i + 1]); } catch (Exception e) { return; }
            if (v[i] < 0) return;
        }
        firstTime = v[0]; secondTime = v[1]; later = v[2]; gaveUp = v[3]; tiring = v[4];
        startedCount = v[5]; successCount = v[6]; startedNotFinished = v[7]; unproven = v[8]; turnedDown = v[9];
    }

    private static void persist() {
        if (saver == null) return;
        try { saver.save(dump()); } catch (Throwable ignored) { }
    }

    private Attempts() { }

    /**
     * طلب جديد. لو كان فيه طلب مفتوح لسه بيسأل، ده تخلي: اللي بيتكلم ماردش على السؤال وبدأ من الأول.
     */
    public static synchronized void start(String said, long now) {
        // the same request said again after a question is the SAME request, not a new one: counting it as new
        // closed the first as «ساب» and counted one request twice (measured 17 December: 1 of 1 abandoned in the
        // simulation, when nothing had been abandoned). Only inside the wait, and only before anything started.
        String key = said == null ? "" : said.trim();
        if (open != null && !open.started && key.equals(open.key) && now - open.lastAt <= TTL_MS) {
            open.turns++;
            open.lastAt = now;
            persist();
            return;
        }
        if (open != null) {
            // تلات حالات مختلفة، وكل واحدة ليها رقمها: اللي بدأ ومحدش أكد نتيجته (مفيش دليل متوصل)، واللي سأل
            // وماردش (ساب)، واللي فشل بعد ما بدأ (اتأكد إنه ماحصلش) — دول مش حاجة واحدة
            if (open.started) unproven++;
            else gaveUp++;
        }
        open = new Open(said == null ? "" : said.trim(), now);
        persist();
    }

    /** A request turn starts: from here until {@link #turnEnded} the app's questions are about this request. */
    public static synchronized void turnStarted() {
        turnsRunning++;
    }

    public static synchronized void turnEnded() {
        if (turnsRunning > 0) turnsRunning--;
    }

    /** True only inside a request turn. */
    public static synchronized boolean inTurn() {
        return turnsRunning > 0;
    }

    /** التطبيق سأل عن حاجة ناقصة: المحاولة زادت، والساعة بقت من دلوقتي. */
    public static synchronized void asked(long now) {
        if (open == null) return;
        // a question outside the request turn is not part of this attempt: it is the app talking about something
        // else, and counting it would say he needed a second try for something he never asked twice
        if (turnsRunning == 0) return;
        open.turns++;
        open.lastAt = now;
        persist();
    }

    /** التنفيذ بدأ. ده مش نجاح: النجاح بيتسجل لما النتيجة تتحقق. */
    public static synchronized void started(long now) {
        if (open == null) return;
        open.started = true;
        open.lastAt = now;
        startedCount++;
        persist();
    }

    /**
     * النتيجة اتأكدت. ok = الحاجة اتعملت فعلًا؛ وغير كده «بدأ ومكملش»: التأكيد اتلغى، أو الصلاحية فشلت، أو التطبيق
     * مافتحش. الرقم اللي بيهم اللي بيتكلم هو ده، مش إن الكود اشتغل.
     */
    public static synchronized void finished(long now, boolean ok) {
        if (open == null) return;
        if (ok) {
            if (open.turns <= 1) firstTime++;
            else if (open.turns == 2) secondTime++;
            else later++;
            if (open.turns >= TIRING) tiring++;
            successCount++;
        } else {
            startedNotFinished++;
        }
        open = null;
        persist();
    }

    /** أمر بدأ وخلص من غير دليل إنه نجح: بيتسجل «بدأ ومكملش». */
    public static synchronized void notFinished(long now) { finished(now, false); }

    /**
     * نهاية الدور من ناحية التطبيق: يا إما سأله سؤال ولسه مستني (يفضل مفتوح، والمؤقت بيقفله «ساب» لو ماردش)،
     * يا إما خلّص الدور من غير ما يبدأ حاجة — وده بيتحسب «وقف عند التطبيق» مش «ساب».
     */
    public static synchronized void ended(long now, boolean asked) {
        if (open == null) return;
        if (asked) {
            open.lastAt = now;
            persist();
            return;
        }
        if (open.started) startedNotFinished++;
        else turnedDown++;
        open = null;
        persist();
    }

    /** A question expired, or execution started but no result was confirmed. These are different outcomes. */
    public static synchronized void check(long now) {
        if (open != null && now - open.lastAt >= TTL_MS) {
            if (open.started) unproven++;
            else gaveUp++;
            open = null;
            persist();
        }
    }

    public static synchronized boolean waiting() { return open != null; }

    public static synchronized int turns() { return open == null ? 0 : open.turns; }

    /**
     * الأرقام بكلامه، وكل رقم معاه مقامه، و**مفيش جمع بين رقمين مختلفين**: «اتعملت» مش «بدأت»، و«ساب» هنا معناه
     * عدّى ٩٠ ثانية على سؤال من غير رد (قاعدتنا إحنا)، ومش بتتجمع مع رقم التخلي بتاع البوت (١٠ دقايق).
     */
    public static synchronized String report() {
        int all = successCount + startedNotFinished + unproven + gaveUp + turnedDown;
        if (all == 0 && startedCount == 0) return "لسه مفيش طلبات";
        // commands that started and never closed: the counter says what it knows and not more
        if (all == 0) return "بدأت " + arabic(startedCount) + " طلب ولسه مفيش نتيجة متأكدة "
                + "(النجاح لسه مش متوصل بدليل)";
        // owner review, 17 December: the numbers first, in the first line of the report, with the raw count beside
        // every percentage - so the first thing read on the report screen is how many requests there were
        StringBuilder b = new StringBuilder();
        b.append("الطلبات: ").append(arabic(all)).append(" · من أول مرة ").append(arabic(firstTime))
                .append(" · بعد سؤال ").append(arabic(secondTime + later))
                .append(" · ساب ").append(arabic(gaveUp)).append("\n");
        b.append("اتعملت من أول مرة ").append(pct(firstTime, all)).append(" (").append(arabic(firstTime)).append(")")
                .append("، ومن تاني مرة ").append(pct(secondTime, all)).append(" (").append(arabic(secondTime)).append(")")
                .append("، وبعد كده ").append(pct(later, all)).append(" (").append(arabic(later)).append(")");
        b.append(" · فشلت بعد ما بدأت ").append(pct(startedNotFinished, all)).append(" (").append(arabic(startedNotFinished)).append(")");
        b.append(" · بدأت من غير دليل ").append(pct(unproven, all)).append(" (").append(arabic(unproven)).append(")");
        b.append(" · ساب السؤال (٩٠ ثانية من غير رد) ").append(pct(gaveUp, all)).append(" (").append(arabic(gaveUp)).append(")");
        b.append(" · وقف عند التطبيق قبل ما يبدأ ").append(pct(turnedDown, all));
        b.append(" (من ").append(arabic(all)).append(" طلب)");
        // وأمانة: لو مفيش ولا نجاح متأكد، الرقم بيقول كده بدل ما يقول صفر نجاح كأنه حكم على التطبيق
        if (successCount == 0 && startedCount > 0) b.append(" — لسه مفيش دليل نجاح متوصل، فالأرقام دي بدايات مش نتايج");
        return b.toString();
    }

    public static synchronized int successCount() { return successCount; }
    public static synchronized int startedNotFinishedCount() { return startedNotFinished; }
    public static synchronized int unprovenCount() { return unproven; }
    public static synchronized int startedCount() { return startedCount; }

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
        turnsRunning = 0;
        firstTime = 0; secondTime = 0; later = 0; gaveUp = 0; tiring = 0;
        startedCount = 0; successCount = 0; startedNotFinished = 0; unproven = 0; turnedDown = 0;
        persist();
    }

    public static synchronized int gaveUpCount() { return gaveUp; }
    public static synchronized int turnedDownCount() { return turnedDown; }
    public static synchronized int tiringCount() { return tiring; }
}
