package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * «دفعتها» after a bill (main, 23 December): a bill is money he OWES, an expense is money that LEFT, and paying a
 * bill moves the same row from one to the other. It is never a second row - two rows would count three hundred
 * pounds twice, and a money app that counts twice is worse than one that records nothing.
 *
 * <p>Measured on the simulator before this existed: «فاتورة الكهربا ٣٠٠» was stored as a bill and counted in what he
 * owes, and «دفعتها» answered «مفهمتش إن ده مصروف» - so a bill could be recorded and never paid.
 *
 * <p>Nothing here writes. It returns the row it found, the row as it becomes, and the line he hears.
 */
public final class BillPay {

    /** The words that mean "I paid it", without an amount: the amount is the bill's own. */
    private static final String[] PAID = {"دفعتها", "دفعته", "دفعتها", "سددتها", "سددته", "خلصتها", "خلصته",
            "دفعت", "سددت"};

    /** What can be paid: the two kinds that are owed. */
    private static boolean owed(RecordRow r) {
        return r != null && !Records.EXPENSE.equals(r.kind);
    }

    public static final class Out {
        public final boolean ok;       // the row really changes
        public final boolean asking;   // nothing changes because the app asked which one
        public final String oldLine;   // the stored row
        public final String newLine;   // the same row as an expense, or null when nothing changes
        public final String reply;     // what he hears
        Out(boolean ok, boolean asking, String oldLine, String newLine, String reply) {
            this.ok = ok; this.asking = asking;
            this.oldLine = oldLine == null ? "" : oldLine;
            this.newLine = newLine;
            this.reply = reply == null ? "" : reply;
        }
    }

    private BillPay() { }

    /**
     * True when the sentence says a bill was paid. It needs a pay word and either nothing else («دفعتها») or the
     * name of the thing («دفعت الكهربا») - never an amount, because an amount with «دفعت» is a new expense and the
     * record parser owns it.
     */
    public static boolean isPay(String said) {
        String n = Normalize.of(said == null ? "" : said);
        if (n.length() == 0) return false;
        String[] tok = n.split("\\s+");
        boolean pay = false;
        for (int i = 0; i < tok.length; i++) {
            if ("دفعتها".equals(tok[i]) || "دفعته".equals(tok[i]) || "سددتها".equals(tok[i])
                    || "سددته".equals(tok[i]) || "خلصتها".equals(tok[i]) || "خلصته".equals(tok[i])) return true;
            if ("دفعت".equals(tok[i]) || "سددت".equals(tok[i])) pay = true;
            if (Records.amountOfWord(tok[i]) > 0) return false;   // an amount makes it an expense, not a payment
        }
        if (!pay) return false;
        // «دفعت» alone is not a payment of anything, and «دفعت الفاتورة» / «دفعت الكهربا» are
        for (int i = 0; i < tok.length; i++) {
            if (Records.isBillWord(bare(tok[i])) || Records.isInstallmentWord(bare(tok[i]))) return true;
        }
        return named(tok).length() > 0;
    }

    /** The words left after the pay words: what he says he paid, if he said it. */
    static String named(String[] tok) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < tok.length; i++) {
            String w = tok[i];
            if ("دفعت".equals(w) || "سددت".equals(w) || "دفعتها".equals(w) || "دفعته".equals(w)
                    || "سددتها".equals(w) || "سددته".equals(w) || "خلصتها".equals(w) || "خلصته".equals(w)) continue;
            if (Records.isBillWord(bare(w)) || Records.isInstallmentWord(bare(w)) || Records.isGlue(w)) continue;
            if (b.length() > 0) b.append(' ');
            b.append(bare(w));
        }
        return b.toString().trim();
    }

    static String bare(String w) {
        return w != null && w.startsWith("ال") && w.length() > 2 ? w.substring(2) : w;
    }

    /** Find the bill he paid among the stored rows (oldest first), and say what it becomes. */
    public static Out read(String said, List<String> rows) {
        if (!isPay(said)) return new Out(false, false, "", null, "");
        String[] words = Normalize.of(said).split("\\s+");
        // «دفعت القسط» is the installment and «دفعت الفاتورة» is a bill: the kind word he said narrows it first,
        // so the app does not ask which one when he already told it
        String want = "";
        for (int i = 0; i < words.length; i++) {
            if (Records.isInstallmentWord(bare(words[i]))) { want = Records.INSTALLMENT; break; }
            if (Records.isBillWord(bare(words[i]))) { want = Records.BILL; break; }
        }
        List<RecordRow> owed = new ArrayList<RecordRow>();
        if (rows != null) {
            for (int i = 0; i < rows.size(); i++) {
                RecordRow r = RecordRow.parse(rows.get(i));
                if (owed(r) && (want.length() == 0 || want.equals(r.kind))) owed.add(r);
            }
        }
        if (owed.isEmpty()) return new Out(false, false, "", null, "مفيش فاتورة مستنية. مفيش حاجة اتغيرت");

        String name = named(words);
        List<RecordRow> pick = new ArrayList<RecordRow>();
        for (int i = 0; i < owed.size(); i++) {
            if (name.length() == 0 || bare(owed.get(i).category).contains(name)
                    || owed.get(i).category.contains(name)) pick.add(owed.get(i));
        }
        if (pick.isEmpty()) {
            return new Out(false, false, "", null,
                    "مفيش فاتورة اسمها «" + name + "» مستنية. مفيش حاجة اتغيرت");
        }
        if (pick.size() > 1) {
            // more than one could be it: one question, naming the last two, never a guess
            StringBuilder b = new StringBuilder();
            for (int i = pick.size() - 1; i >= 0 && b.length() < 90; i--) {
                if (b.length() > 0) b.append(" و");
                b.append("«").append(pick.get(i).text()).append("»");
            }
            return new Out(false, true, "", null, "دفعت أنهي واحدة؟ " + b + ".");
        }
        RecordRow row = pick.get(0);
        RecordRow paid = row.withKind(Records.EXPENSE);
        return new Out(true, false, row.raw, paid.line(),
                "دفعتها: " + row.category + " " + Records.money(row.piastres) + " جنيه. مابقيتش عليك.");
    }
}
