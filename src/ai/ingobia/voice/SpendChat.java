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

        private Turn(String reply, Records.Plan plan, boolean asking, boolean reading) {
            this.reply = reply; this.plan = plan; this.asking = asking; this.reading = reading;
        }

        public boolean saves() { return plan != null && plan.savable(); }
    }

    private SpendChat() {
    }

    /**
     * One turn: what he said, and what is already recorded (for «مصاريفي كام»).
     */
    public static Turn turn(String said, String ledger) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return new Turn(HEARD_NOTHING, null, true, false);
        if (Records.reads(s)) {
            String l = ledger == null ? "" : ledger.trim();
            return new Turn(l.length() == 0 ? NOTHING_SAVED : l, null, false, true);
        }
        Records.Plan p = Records.parse(s);
        if (p == null || p.empty()) return new Turn(NOT_MONEY, null, true, false);
        if (!p.savable()) return new Turn(missing(p), p, true, false);
        return new Turn(p.headline(), p, false, false);
    }

    /**
     * The question for the part that is missing: the amount when he named the thing, or the thing when he gave
     * the amount. It never asks both, and it never asks about a line that is already complete.
     */
    public static String missing(Records.Plan plan) {
        if (plan == null || plan.empty()) return NOT_MONEY;
        for (int i = 0; i < plan.lines.size(); i++) {
            Records.Line l = plan.lines.get(i);
            if (l.piastres <= 0 && l.category.length() > 0) return l.category + " بكام؟";
            if (l.piastres > 0 && l.category.length() == 0) return money(l.piastres) + " على إيه؟";
        }
        return "في سطر ناقص — كمّله وأنا أسجله";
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
