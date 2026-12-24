package ai.ingobia.voice;

/**
 * The chat inside «عالم إنجوبيا»: he says what he spent, and the app writes it into the same records the sections
 * read from.
 *
 * <p>His words, 12 December: «انا دفعت ٢٠ مواصلات ٢٦ أكل ٤٠ شحن» becomes three expenses, and «ضيفها فاتورة كهربا»
 * becomes a bill. Three rules decide what the chat says back: it asks when something is missing instead of
 * guessing, it never says «سجلت» before the row is really written, and a question names the missing part in his
 * own words.
 */
public final class SpendChat {

    public static final String HEARD_NOTHING = "ماسمعتش حاجة — قول «دفعت ٢٠ مواصلات»";
    public static final String NOT_MONEY = "مفهمتش إن ده مصروف — قول «دفعت ٢٠ مواصلات» أو «فاتورة الكهربا ٣٠٠»";
    public static final String NOTHING_SAVED = "لسه مفيش حاجة مسجلة";

    /** What one turn of the chat produced. */
    public static final class Turn {
        /** What the chat says back, in his words. */
        public final String reply;
        /** The records to write, or null when there is nothing to write yet. */
        public final Records.Plan plan;
        /** True when the app is waiting for him: nothing is written until he answers. */
        public final boolean asking;
        /** True when he asked to see what is recorded instead of saying something new. */
        public final boolean reading;
        /** True when this is the same movement he saved a moment ago: the app asks before writing it twice. */
        public final boolean repeat;

        private Turn(String reply, Records.Plan plan, boolean asking, boolean reading) {
            this(reply, plan, asking, reading, false);
        }

        private Turn(String reply, Records.Plan plan, boolean asking, boolean reading, boolean repeat) {
            this.reply = reply; this.plan = plan; this.asking = asking; this.reading = reading; this.repeat = repeat;
        }

        public boolean saves() { return plan != null && plan.savable(); }
    }

    /** How long a movement counts as "the same one again": long enough for a double press, short enough for a second
     *  coffee an hour later. */
    // main, 24 December: the window is a minute or two, not ten - the same sentence inside it is the second press of
    // one movement, and the same sentence after it is a new expense
    public static final long REPEAT_MS = 120L * 1000L;

    public static final String REPEAT_ASK = "دي زي اللي فاتت — أسجلها تاني؟";

    /** Said instead of asking: the same sentence in the same window is one movement, and nothing is written. */
    public static final String REPEAT_SAID = "قبل كده — ماسجلتهاش تاني";

    private static String lastSaid = "";
    private static String lastKey;
    private static long lastAt;
    private static Records.Plan lastPlan;

    private SpendChat() {
    }

    /** The fingerprint of a plan: what it would write, not the screen it was typed on. */
    static String key(Records.Plan plan) {
        if (plan == null || plan.empty()) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < plan.lines.size(); i++) {
            Records.Line l = plan.lines.get(i);
            if (i > 0) b.append('|');
            b.append(l.kind).append(':').append(l.piastres).append(':').append(l.category).append(':').append(l.when);
        }
        return b.toString();
    }

    /** A movement has been written: the next identical one within the window is a question, not a second row. */
    public static synchronized void saved(Records.Plan plan, long now) { saved("", plan, now); }

    /** The same, with the sentence that wrote it: the sentence and the moment are what decide a repeat, not the sum. */
    public static synchronized void saved(String said, Records.Plan plan, long now) {
        lastSaid = norm(said);
        lastKey = key(plan);
        lastAt = now;
        lastPlan = plan;
        repeatWaiting = false;
    }

    /** True when this plan is the same movement he saved a moment ago. */
    public static synchronized boolean repeats(Records.Plan plan, long now) {
        String k = key(plan);
        return k.length() > 0 && k.equals(lastKey) && now - lastAt <= REPEAT_MS;
    }

    /**
     * True when he said the same sentence again inside the window (main, 24 December: «الحركة مش المحتوى»). The
     * sentence decides, not the sum: «٢٠ مواصلات» in different words is a second ride and is written, and the same
     * words after the window are a new expense too.
     */
    public static synchronized boolean sameSentence(String said, long now) {
        String k = norm(said);
        return k.length() > 0 && k.equals(lastSaid) && now - lastAt <= REPEAT_MS;
    }

    private static String norm(String said) {
        return said == null ? "" : NameSlot.norm(Normalize.of(said)).replaceAll("\\s+", " ").trim();
    }

    private static boolean repeatWaiting;

    /** True while the app is waiting for a yes or no on a repeated movement. */
    public static synchronized boolean repeatWaiting() { return repeatWaiting; }

    public static synchronized void clearRepeat() { repeatWaiting = false; }

    /** The plan waiting for his yes on a repeat. */
    public static synchronized Records.Plan waiting() { return lastPlan == null ? null : lastPlan; }

    /** He said yes: the same movement is written again, and the window starts over. */
    public static synchronized Records.Plan again(long now) {
        Records.Plan p = lastPlan;
        lastAt = now;
        repeatWaiting = false;
        return p;
    }

    public static synchronized void forget() { lastKey = ""; lastSaid = ""; lastAt = 0; lastPlan = null; }

    /**
     * A correction applied to the newest row in the ledger (main, 23 December): «لأ، ١٥ مش ٥٠» is one row changed,
     * not two rows added, and the row it changes is the newest one - the record he just made and can still see in
     * his head. Nothing is written here; the caller writes {@code newLine} over {@code oldLine} (or drops it), so
     * the store keeps the one place that decides what is saved.
     */
    public static final class Fix {
        public final String reply;    // what he hears
        public final String oldLine;  // the stored row the change lands on
        public final String newLine;  // its corrected form, or null when the row goes
        public final boolean ok;      // true when the row really changes
        public final boolean asking;  // true when nothing changes because the app asked instead
        Fix(String reply, String oldLine, String newLine, boolean ok, boolean asking) {
            this.reply = reply; this.oldLine = oldLine == null ? "" : oldLine;
            this.newLine = newLine; this.ok = ok; this.asking = asking;
        }
    }

    /**
     * The correction in {@code said}, aimed at the newest row of {@code rows} (the store's own lines, oldest first),
     * or null when the sentence is not a correction at all.
     */
    public static Fix fix(String said, java.util.List<String> rows) {
        if (!RecordFix.isFix(said)) return null;
        RecordRow newest = null;
        String lastTwo = "";
        if (rows != null) {
            for (int i = rows.size() - 1; i >= 0 && newest == null; i--) {
                RecordRow r = RecordRow.parse(rows.get(i));
                if (r != null) newest = r;
            }
            lastTwo = lastTwo(rows);
        }
        RecordFix.Landed landed = RecordFix.land(newest, RecordFix.read(said, lastTwo));
        if (newest == null || !landed.ok) {
            return new Fix(landed.said.length() == 0 ? "مفيش حركة تصححها. قول المصروف الأول." : landed.said,
                    "", null, false, RecordFix.UNSURE.equals(RecordFix.read(said, lastTwo).kind));
        }
        return new Fix(landed.said, newest.raw,
                landed.row == null ? null : landed.row.line(), true, false);
    }

    /**
     * «فاضل عليّ كام؟» — the total he owes, said on its own, or null when the sentence is not that question.
     */
    public static String owed(String said, java.util.List<String> rows) {
        if (!Records.asksOwed(said)) return null;
        return Records.Ledger.of(rows).owedSay();
    }

    /**
     * A bill he says he paid: the same row becomes the expense that left (main, 23 December), or null when the
     * sentence is not about paying a bill at all. Nothing is written here either.
     */
    public static BillPay.Out paid(String said, java.util.List<String> rows) {
        return BillPay.isPay(said) ? BillPay.read(said, rows) : null;
    }

    /** The newest two rows as he would name them, for the one question when the correction does not say which. */
    static String lastTwo(java.util.List<String> rows) {
        StringBuilder b = new StringBuilder();
        int taken = 0;
        if (rows != null) {
            for (int i = rows.size() - 1; i >= 0 && taken < 2; i--) {
                RecordRow r = RecordRow.parse(rows.get(i));
                if (r == null) continue;
                if (b.length() > 0) b.append(" و");
                b.append("«").append(r.text()).append("»");
                taken++;
            }
        }
        return b.toString();
    }

    /**
     * One turn: what he said, and what is already recorded (for «مصاريفي كام»).
     */
    public static Turn turn(String said, String ledger) {
        return turn(said, ledger, System.currentTimeMillis());
    }

    /** The same turn at a fixed moment, so a test can say when it happened. */
    public static Turn turn(String said, String ledger, long now) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return new Turn(HEARD_NOTHING, null, true, false);
        if (Records.reads(s)) {
            String l = ledger == null ? "" : ledger.trim();
            return new Turn(l.length() == 0 ? NOTHING_SAVED : l, null, false, true);
        }
        Records.Plan p = Records.parse(s);
        if (p == null || p.empty()) return new Turn(NOT_MONEY, null, true, false);
        if (!p.savable()) return new Turn(missing(p), p, true, false);
        // the same movement twice in a row is a question, not a second row: a confirm screen that opens twice with the
        // same sentence wrote the three rows twice (found by the release gate, 21 December). He can say yes - two
        // coffees an hour apart are two coffees - but the app asks.
        // the same sentence in the same window is one movement: it writes nothing and says so, with no question to
        // answer (main, 24 December). A question here was still one «أيوه» away from a second row he did not ask for.
        if (sameSentence(s, now)) {
            repeatWaiting = false;
            return new Turn(REPEAT_SAID, null, false, false, true);
        }
        return new Turn(p.headline(), p, false, false);
    }

    /** The items in his words, on one line, for the repeat question. */
    static String describe(Records.Plan plan) {
        if (plan == null || plan.empty()) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < plan.lines.size(); i++) {
            if (i > 0) b.append("، ");
            Records.Line l = plan.lines.get(i);
            if (l.piastres > 0) b.append(money(l.piastres)).append(' ');
            b.append(l.category);
        }
        return b.toString().trim();
    }

    /**
     * The question for the part that is missing: the amount when he named the thing, or the thing when he gave
     * the amount. It never asks both, and it never asks about a line that is already complete.
     */
    public static String missing(Records.Plan plan) {
        if (plan == null || plan.empty()) return NOT_MONEY;
        // one question, asked once, from the plan itself: the chat and the voice turn must not invent two different
        // questions for the same missing piece (main, 23 December)
        String q = plan.question();
        return q.length() == 0 ? "في سطر ناقص — كمّله وأنا أسجله" : q;
    }

    /**
     * More than one record needs a look before it is written (Ahmed, 16 December): a sentence with three expenses
     * is three rows, and he sees them and presses «سجلهم» rather than finding them in the ledger later.
     */
    public static boolean needsPreview(Records.Plan plan) {
        return plan != null && plan.lines.size() > 1;
    }

    /**
     * What he hears after the rows are written: his own sentence, and what came out of it.
     *
     * <p>Main's rule, 21 December: the reply repeats his sentence with what was recorded, not a phrase of ours. A list
     * of three expenses is one line with three items, so the chat answers once for a sentence he said once.
     */
    public static String savedLine(String said, Records.Plan plan) {
        String his = said == null ? "" : said.trim();
        if (plan == null || plan.empty()) return his.length() == 0 ? NOTHING_SAVED : "سجلت «" + his + "»";
        StringBuilder items = new StringBuilder();
        for (int i = 0; i < plan.lines.size(); i++) {
            if (i > 0) items.append("، ");
            Records.Line l = plan.lines.get(i);
            if (l.piastres > 0) items.append(money(l.piastres));
            if (l.category != null && l.category.trim().length() > 0) {
                if (l.piastres > 0) items.append(' ');
                items.append(l.category.trim());
            }
        }
        String line = his.length() == 0 ? items.toString() : "سجلت «" + his + "» — " + items;
        if (plan.lines.size() > 1) line = line + " (" + Records.arabic(plan.lines.size()) + " حركات)";
        return line;
    }

    /** «سجلت» - and only after the rows are really written. */
    public static String saved(int count) {
        if (count <= 0) return "مفيش حاجة اتسجلت — جرّب تاني";
        if (count == 1) return "سجلت حركة واحدة";
        return "سجلت " + Records.arabic(count) + " حركات";
    }

    /** The amount in his words: 30000 piastres is «٣٠٠ جنيه». */
    static String money(long piastres) {
        long pounds = piastres / 100;
        long rest = piastres % 100;
        if (rest == 0) return Records.arabic((int) pounds) + " جنيه";
        return Records.arabic((int) pounds) + " جنيه و" + Records.arabic((int) rest) + " قرش";
    }
}
