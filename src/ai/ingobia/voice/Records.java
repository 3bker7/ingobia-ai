package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Expenses, bills and installments as records, taken from one sentence he said.
 *
 * «انا دفعت 20 مواصلات 26 أكل 40 شحن» is three records, not one, and «ضيفها فاتورة كهربا دي» is a bill
 * whose amount he has not said yet. The two rules that matter more than any parsing trick:
 *
 *  - an amount is never invented. A record without an amount is a record that is not sure, and the screen
 *    asks for the number instead of saving a guess. Money is the one thing in this app that cannot be
 *    quietly wrong.
 *  - nothing is saved from here. This class produces the lines the confirmation screen shows and the
 *    single plan he approves; each line can be edited before he presses, and one press saves all of them.
 *    A plan with any line that is not sure is not savable at all, so the press can never save a half
 *    sentence.
 *
 * Plain data and text, so it can travel through an Intent to the screen and back without a serialisable
 * graph: encode() and decode() are the same shape as Plan's.
 */
public final class Records {

    public static final String EXPENSE = "expense";
    public static final String BILL = "bill";
    public static final String INSTALLMENT = "installment";

    /** One record, as the screen shows it and as it is saved. */
    public static final class Line {
        public final String kind;      // EXPENSE, BILL or INSTALLMENT
        public final long piastres;    // 0 means he did not say an amount, which is not the same as zero
        public final String category;  // his own word: «مواصلات», «أكل», «كهربا»
        public final String when;      // «الشهر ده», «بكرة», or ""
        /**
         * Whether he changed this line on the confirmation screen before saving it.
         *
         * It is part of the record, not a detail of the screen: three weeks later the question is «what did
         * he actually say, and what did we change», and a record that cannot answer it is a record nobody
         * can correct. An edit is what he chose, so it is kept as his, and marked.
         */
        public final boolean edited;

        /** When it was saved, in millis, or 0 when that is not known (a row written before this column). */
        public final long at;

        /**
         * The stored line this record came from, exactly as the store holds it.
         *
         * The list shows records and the store holds lines, and a line the reader could not parse is not shown - so
         * a position in the list is not a position in the file. The line travels with the record, and the row he
         * presses is the row that changes.
         */
        public final String raw;

        public Line(String kind, long piastres, String category, String when) {
            this(kind, piastres, category, when, false, 0);
        }

        public Line(String kind, long piastres, String category, String when, boolean edited, long at, String raw) {
            this.kind = kind;
            this.piastres = piastres;
            this.category = category == null ? "" : category;
            this.when = when == null ? "" : when;
            this.edited = edited;
            this.at = at;
            this.raw = raw == null ? "" : raw;
        }

        public Line(String kind, long piastres, String category, String when, boolean edited) {
            this(kind, piastres, category, when, edited, 0);
        }

        public Line(String kind, long piastres, String category, String when, boolean edited, long at) {
            this(kind, piastres, category, when, edited, at, "");
        }

        /** A line is sure when it has both things a record needs: an amount and a word for what it was. */
        public boolean sure() { return piastres > 0 && category.length() > 0; }

        public Line withAmount(long newPiastres) {
            return new Line(kind, newPiastres, category, when, true, at);
        }

        /** «مصروف: ٢٠ جنيه — مواصلات»، and «فاتورة: كهربا — المبلغ لسه» when the amount is missing. */
        public String text() {
            StringBuilder sb = new StringBuilder();
            sb.append(word(kind)).append(": ");
            if (piastres > 0) sb.append(money(piastres)).append(" جنيه");
            else sb.append("المبلغ لسه");
            if (category.length() > 0) sb.append(" — ").append(category);
            if (when.length() > 0) sb.append(" (").append(when).append(")");
            return sb.toString();
        }
    }

    /** What he will look at, and the one thing he presses. */
    public static final class Plan {
        public final List<Line> lines = new ArrayList<Line>();
        /**
         * The sentence he actually said, kept with the plan and saved with every record it produces.
         * When a record looks wrong later, this is the only evidence of what the phone heard, and it is
         * the difference between correcting a record and guessing at it.
         */
        public final String source;

        /**
         * Which reading produced the amount on this plan: "both" when the Arabic engine and the digit reader
         * agreed on the same number, "engine" when only the engine's text produced it, "" when no reader was
         * involved (he typed it, or said it out loud).
         *
         * Row 89 asks for this to travel with the number, because a wrong amount that cannot say which reading
         * made it is a wrong amount nobody can chase. It lives on the plan and not on the line for now: the
         * stored row is a settled format and a new column there is its own change, with its own migration test.
         */
        public final String read;

        public Plan() { this("", ""); }

        public Plan(String source) { this(source, ""); }

        public Plan(String source, String read) {
            this.source = source == null ? "" : source;
            this.read = read == null ? "" : read;
        }

        /** The same plan, stamped with the reading that produced its amount. */
        public Plan withRead(String which) {
            Plan p = new Plan(source, which);
            for (int i = 0; i < lines.size(); i++) p.lines.add(lines.get(i));
            return p;
        }

        public Plan add(Line l) { if (l != null) lines.add(l); return this; }

        public boolean empty() { return lines.isEmpty(); }

        /** Every line has an amount and a word: only then is there something to save. */
        public boolean savable() {
            if (lines.isEmpty()) return false;
            for (int i = 0; i < lines.size(); i++) if (!lines.get(i).sure()) return false;
            return true;
        }

        /** The sentence above the lines: what will be saved, in his words, before he presses. */
        /**
         * THE ONE QUESTION THIS PLAN NEEDS (main, 23 December): the chat asks for exactly what is missing, by name.
         * «في سطر ناقص — كمّل المبلغ أو اكتب المصروف إيه» is a sentence that tells him something is wrong without
         * telling him what to say; these ask for the amount or the thing, whichever is absent, in his own words.
         */
        public String question() {
            if (lines.isEmpty()) return "";
            if (savable()) return "";
            Line l = null;
            for (int i = 0; i < lines.size(); i++) if (!lines.get(i).sure()) { l = lines.get(i); break; }
            if (l == null) return "";
            boolean hasAmount = l.piastres > 0;
            boolean hasWhat = l.category.length() > 0;
            String what = l.category;
            if (what.startsWith("ال") && what.length() > 2) what = what.substring(2);
            if (hasWhat && !hasAmount) return what + " بكام؟";
            String amt = Calc.toArabicDigits(String.valueOf(l.piastres / 100)) + " جنيه";
            if (hasAmount && !hasWhat) {
                // the question carries the kind: «قسط ٥٠٠ جنيه» is not an expense, and asking «صرفت» would tell him
                // the app filed it wrong before he answered
                if (BILL.equals(l.kind)) return "فاتورة إيه بـ" + amt + "؟";
                if (INSTALLMENT.equals(l.kind)) return "قسط إيه بـ" + amt + "؟";
                return "صرفت " + amt + " في إيه؟";
            }
            return "صرفت كام، وفي إيه؟";
        }

        public String headline() {
            if (lines.isEmpty()) return "مفيش حاجة تتسجل";
            if (!savable()) return "في سطر ناقص — كمّل المبلغ أو اكتب المصروف إيه";
            if (lines.size() == 1) return "هتتسجل حركة واحدة";
            return "هيتسجلوا " + arabic(lines.size()) + " حركات";
        }

        /** Every line numbered, in order, exactly as the screen shows them. */
        public String describe() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) sb.append('\n');
                if (lines.size() > 1) sb.append(i + 1).append(") ");
                sb.append(lines.get(i).text());
            }
            return sb.toString();
        }

        /** Replace one line after he edited it. Out of range changes nothing. */
        public Plan edit(int index, Line replacement) {
            if (index < 0 || index >= lines.size() || replacement == null) return this;
            lines.set(index, replacement);
            return this;
        }

        /**
         * The row the store writes for one record: what it is, how much, what he called it, when, whether he
         * edited it, and the sentence it came from. One record, one row, written once.
         */
        public String row(int index) {
            if (index < 0 || index >= lines.size()) return "";
            Line l = lines.get(index);
            return l.kind + "\t" + l.piastres + "\t" + fix(l.category) + "\t" + fix(l.when) + "\t"
                    + (l.edited ? "1" : "0") + "\t" + fix(source);
        }

        /**
         * The line the store keeps: the row, then the moment it was written, then - for an installment he gave a
         * due day for - the section and the monthly marker (main, 23 December). The marker sits after the moment
         * because that is where the stored format keeps the two optional columns, and an installment with a day is
         * a SCHEDULE: a description of a plan, not a debt of its own.
         */
        public String storedRow(int index, long now) {
            String base = row(index) + "\t" + now;
            if (index < 0 || index >= lines.size()) return base;
            Line l = lines.get(index);
            if (!INSTALLMENT.equals(l.kind)) return base;
            int day = Dues.dayIn(l.when);
            if (day <= 0) return base;
            String section = RecordRow.of(l.kind, l.piastres, l.category, l.when, source, "").section;
            return base + "\t" + section + "\tmonthly:" + day;
        }

        /** S \t the sentence, then kind \t piastres \t category \t when \t edited, one line per record. */
        public String encode() {
            StringBuilder sb = new StringBuilder("S\t").append(fix(source));
            for (int i = 0; i < lines.size(); i++) {
                Line l = lines.get(i);
                sb.append('\n').append(l.kind).append('\t').append(l.piastres).append('\t')
                  .append(fix(l.category)).append('\t').append(fix(l.when)).append('\t')
                  .append(l.edited ? "1" : "0");
            }
            return sb.toString();
        }

        public static Plan decode(String text) {
            if (text == null) return new Plan();
            String[] rows = text.split("\n");
            String source = "";
            if (rows.length > 0 && rows[0].startsWith("S\t")) source = rows[0].substring(2);
            Plan p = new Plan(source);
            for (int i = 1; i < rows.length; i++) {
                if (rows[i].length() == 0) continue;
                String[] f = rows[i].split("\t", -1);
                if (f.length < 4) continue;
                long amount;
                try { amount = Long.parseLong(f[1]); } catch (Throwable t) { continue; }
                p.add(new Line(f[0], amount, f[2], f[3], f.length > 4 && "1".equals(f[4])));
            }
            return p;
        }
    }

    /**
     * What was already saved, read back: the rows the store holds, added up by his own words.
     *
     * He asked to record; a record nobody can read is not a record. This is the other half: the rows come
     * back as lines, the totals are per category in his words, and the sentence is what he hears when he
     * asks «اقرا مصاريفي». Money is added as whole piastres, never as a float.
     */
    public static final class Ledger {
        public final List<Line> lines = new ArrayList<Line>();

        /** Every row the store wrote, one line each. A row that does not parse is skipped, not guessed at. */
        public static Ledger of(List<String> rows) {
            Ledger l = new Ledger();
            if (rows == null) return l;
            for (int i = 0; i < rows.size(); i++) {
                String[] f = rows.get(i).split("\t", -1);
                if (f.length < 5) continue;
                long amount;
                try { amount = Long.parseLong(f[1]); } catch (Throwable t) { continue; }
                long at = 0;
                if (f.length > 6) {
                    try { at = Long.parseLong(f[6]); } catch (Throwable ignored) { }
                }
                // a monthly schedule is a description of a debt, not the debt: counting it would add a bill he
                // does not owe yet (main, 23 December)
                if (f.length > 8 && f[8].startsWith("monthly:")) continue;
                l.lines.add(new Line(f[0], amount, f[2], f[3], "1".equals(f[4]), at, rows.get(i)));
            }
            return l;
        }

        /**
         * Every piastre in the store, of every kind.
         *
         * Not what he spent. A bill he has not paid and an installment that is not due yet are money that has
         * not left his pocket, and this number adds them to the money that has. Anything that speaks this to
         * him is telling him he spent money he still owes, so the sentence uses {@link #spent()} and
         * {@link #owed()} apart and keeps this for a sum that is asked for as a sum.
         */
        public long total() {
            long sum = 0;
            for (int i = 0; i < lines.size(); i++) sum += lines.get(i).piastres;
            return sum;
        }

        /** What actually left his pocket: the expenses, without the bills and the installments. */
        public long spent() {
            long sum = 0;
            for (int i = 0; i < lines.size(); i++) {
                if (EXPENSE.equals(lines.get(i).kind)) sum += lines.get(i).piastres;
            }
            return sum;
        }

        /** What is recorded as owed: bills and installments, whether or not they are due. */
        public long owed() {
            long sum = 0;
            for (int i = 0; i < lines.size(); i++) {
                if (!EXPENSE.equals(lines.get(i).kind)) sum += lines.get(i).piastres;
            }
            return sum;
        }

        /**
         * The days the records cover: «آخر ٤ يوم», or «النهارده», or empty when none of them carries a date.
         *
         * A total with no period is a number he cannot check: ٣٠٠ جنيه since when? A row written before the
         * date column existed has no date, so the period is only claimed over the rows that have one.
         */
        public String period() {
            long first = 0, last = 0;
            for (int i = 0; i < lines.size(); i++) {
                long at = lines.get(i).at;
                if (at <= 0) continue;
                if (first == 0 || at < first) first = at;
                if (at > last) last = at;
            }
            if (first == 0) return "";
            long days = (last - first) / 86400000L + 1;
            return days <= 1 ? "النهارده" : "آخر " + arabic(days) + " يوم";
        }

        /** The categories in the order they first appear, each with its own total. His words, not ours. */
        public Map<String, Long> byCategory() {
            Map<String, Long> out = new LinkedHashMap<String, Long>();
            for (int i = 0; i < lines.size(); i++) {
                Line l = lines.get(i);
                String key = l.category.length() == 0 ? "من غير اسم" : l.category;
                Long was = out.get(key);
                out.put(key, Long.valueOf((was == null ? 0 : was.longValue()) + l.piastres));
            }
            return out;
        }

        /** The last n records, newest first, each with its day: what the list screen shows. */
        public List<Line> recent(int n) {
            List<Line> out = new ArrayList<Line>();
            for (int i = lines.size() - 1; i >= 0 && out.size() < n; i--) out.add(lines.get(i));
            return out;
        }

        /**
         * «٣ حركات، صرفت ٢٠ جنيه، وعليك ٨٠٠ جنيه فواتير وأقساط — آخر ٤ يوم», or «مفيش حاجة متسجلة».
         *
         * The sum of everything used to be spoken as one number, so a bill he had not paid was said as money
         * he had spent. What he spent and what he owes are two sentences now, and the days are said with them.
         */
        /**
         * What he still owes, on its own (main, 23 December): the total, the names of the bills it is made of, and
         * what he spent said separately so the two numbers never mix. «عليك ٣٠٠ جنيه: الكهربا ٣٠٠. صرفت ٢٠٠ جنيه.»
         */
        public String owedSay() {
            long owed = owed(), spent = spent();
            if (owed == 0) {
                if (spent == 0) return "مفيش حاجة عليك، ومفيش حاجة متسجلة.";
                return "مفيش حاجة عليك. صرفت " + money(spent) + " جنيه.";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("عليك ").append(money(owed)).append(" جنيه");
            StringBuilder names = new StringBuilder();
            for (int i = lines.size() - 1; i >= 0; i--) {
                Line l = lines.get(i);
                if (EXPENSE.equals(l.kind) || l.piastres <= 0) continue;
                if (names.length() > 0) names.append("، ");
                names.append(l.category).append(' ').append(money(l.piastres));
                if (names.length() > 80) break;
            }
            if (names.length() > 0) sb.append(": ").append(names);
            sb.append('.');
            if (spent > 0) sb.append(" صرفت ").append(money(spent)).append(" جنيه.");
            return sb.toString();
        }

        public String say() {
            if (lines.isEmpty()) return "مفيش حاجة متسجلة";
            long spent = spent(), owed = owed();
            StringBuilder sb = new StringBuilder();
            sb.append(lines.size() == 1 ? "حركة واحدة" : arabic(lines.size()) + " حركات");
            if (spent > 0) sb.append("، صرفت ").append(money(spent)).append(" جنيه");
            if (owed > 0) sb.append(spent > 0 ? "، وعليك " : "، عليك ").append(money(owed)).append(" جنيه فواتير وأقساط");
            if (spent == 0 && owed == 0) sb.append("، ").append(money(total())).append(" جنيه");
            String period = period();
            if (period.length() > 0) sb.append(" — ").append(period);
            Map<String, Long> cats = byCategory();
            if (cats.size() > 0) {
                sb.append(": ");
                int i = 0;
                for (Map.Entry<String, Long> e : cats.entrySet()) {
                    if (i++ > 0) sb.append("، ");
                    sb.append(e.getKey()).append(' ').append(money(e.getValue().longValue()));
                }
            }
            return sb.toString();
        }
    }

    /** Where a saved plan goes. The screen does not know where the rows land; the store does. */
    public interface Store {
        /** Write one row. False when it could not be written. */
        boolean write(String row);
    }

    /**
     * One press, and what it did.
     *
     * The same discipline as SendOnce, for the same reason: money written twice is worse than money not
     * written, because a doubled record looks like a real second expense. Every row carries the screen's id
     * and its own number, a row that was already written is not written again, and a plan with a line that
     * is not sure is not written at all.
     */
    public static final class Press {
        private final java.util.Set<String> written = new java.util.HashSet<String>();

        /** What the press did, in his words, for the notice on the screen. */
        public String run(Plan plan, String screenId, Store store) {
            return run(plan, screenId, store, System.currentTimeMillis());
        }

        /** The same, with the moment of the save written into the row: a record with no date is not a ledger. */
        public String run(Plan plan, String screenId, Store store, long now) {
            if (plan == null || plan.empty()) return "مفيش حاجة تتسجل";
            if (!plan.savable()) return "في سطر ناقص — كمّل المبلغ أو اكتب المصروف إيه";
            // the guard is the position inside this plan, not the text of the row: «دفعت ١٠ قهوة ١٠ قهوة» is two coffees
            // and two identical rows, and a guard on the row text wrote one of them and dropped ten pounds in silence
            // (the release gate, 21 December). A second screen with the same sentence is caught where the sentence is
            // read (SpendChat.repeats), not here.
            int saved = 0;
            String planId = String.valueOf(System.identityHashCode(plan));
            for (int i = 0; i < plan.lines.size(); i++) {
                String key = planId + "#" + i;
                if (written.contains(key)) continue;
                if (store == null || !store.write(plan.storedRow(i, now))) return failed(saved);
                written.add(key);
                saved++;
            }
            if (saved == 0) return "مفيش حاجة اتسجلت — الضغطة دي اتاخدت قبل كده";
            return saved == 1 ? "اتسجلت حركة واحدة" : "اتسجلت " + arabic(saved) + " حركات";
        }

        private String failed(int saved) {
            return saved == 0 ? "مفيش حاجة اتسجلت — جرّب تاني"
                    : "اتسجل " + arabic(saved) + " وواحد فشل — راجعه قبل ما تكمّل";
        }

        /** How many rows this press has written, for the log line and for the test. */
        public int count() { return written.size(); }
    }

    private Records() { }

    /** The money verbs and nouns that make a sentence about money at all. */
    private static final String[] MONEY = {"دفعت", "صرفت", "اشتريت", "دفعنا", "صرفنا", "حاسب",
            "مصاريف", "مصروف", "فاتورة", "فواتير", "قسط", "اقساط", "حساب",
            // a note verb with an amount in the sentence is a record (main's rule, 21 December). With no amount the
            // plan comes back null and the sentence stays the note it was.
            "سجل", "سجلها", "سجله", "سجللي", "سجّلها", "ضيف", "ضيفها", "ضيفه"};
    private static final String[] BILL_WORDS = {"فاتورة", "فواتير"};
    private static final String[] INSTALLMENT_WORDS = {"قسط", "اقساط"};
    private static final String[] WHEN_WORDS = {"النهارده", "بكره", "الشهر", "ده", "الجاي", "الاسبوع",
            // «دفعت امبارح ٤٠ أكل» is a record of yesterday, and the day he said travels with the row (main, 21 December)
            "امبارح", "امبارحه"};
    /** The verbs that start a new record. A noun like «فاتورة» names the record it follows; a verb begins one. */
    /**
     * The note verbs. With no amount in the sentence they leave it the note it was (main's rule, 21 December), so a
     * note never becomes an expense waiting for its price: «سجل عندي تذكير النهاردة» and «سجلها عندك اشتري لبس».
     */
    private static final String[] NOTE_WORDS = {"سجل", "سجلها", "سجله", "سجللي", "سجّلها", "ضيف", "ضيفها", "ضيفه"};

    private static final String[] VERBS = {"دفعت", "صرفت", "اشتريت", "دفعنا", "صرفنا", "حاسب",
            // the note verbs, when an amount follows them: «سجل ٤٥ مواصلات» is an expense and not a note (main's rule,
            // 21 December - the app was saving it as a note, which is a wrong record written in silence). With no
            // amount in the sentence these verbs change nothing, and the sentence stays a note.
            "سجل", "سجلها", "سجله", "سجللي", "سجّلها", "ضيف", "ضيفها", "ضيفه"};

    /** Words that join a category to the amount and are not part of the category itself. */
    private static final String[] GLUE = {"و", "علي", "على", "في", "من", "بـ", "ب", "لـ", "ل", "عشان", "ال"};

    /**
     * The currency is not the name of the bill. «ضيفها فاتورة كهربا ٢٠٠ جنيه» named the bill «جنيه» and lost «كهربا»,
     * so the row he saw later said nothing about what it was for (emulator run 50904064565, 21 December: the row in
     * the store was `bill 20000 جنيه`).
     */
    private static final String[] CURRENCY = {"جنيه", "جنية", "جنيهات", "ريال", "دولار", "قرش", "قرشين",
            "الف", "ألف", "يورو", "درهم"};

    /**
     * The records in what he said, or null when the sentence is not about money at all.
     *
     * A sentence with two or more amount-and-word pairs is a list of records even without a verb, because
     * that is how he says a list. A sentence with one amount needs a money word, or «اتصل على ٢٠» would
     * become an expense.
     */
    /** The amount in one word, for a correction that has to read a number the same way a record does. */
    static long amountOfWord(String w) {
        long a = amountOf(w);
        if (a < 0 && w != null && w.length() > 1 && w.charAt(0) == '\u0628') a = amountOf(w.substring(1));
        return a;
    }

    /** A day word, for «امبارح مش النهاردة». */
    static boolean isWhenWord(String w) { return in(WHEN_WORDS, w); }

    /** A bill word, for «دفعت الفاتورة». */
    static boolean isBillWord(String w) { return in(BILL_WORDS, w); }

    /** An installment word, for «دفعت القسط». */
    static boolean isInstallmentWord(String w) { return in(INSTALLMENT_WORDS, w); }

    /** A word with no meaning of its own, for «مش» corrections. */
    static boolean isGlue(String w) { return in(GLUE, w); }

    public static Plan parse(String said) {
        String n = Normalize.of(said);
        if (n.length() == 0) return null;
        // a correction is never a record (main, 23 December): «لأ، ١٥ مش ٥٠» was two new rows, and the ledger
        // ended up wrong without him knowing. The correction is read by RecordFix, not parsed as spending.
        if (RecordFix.isFix(said)) return null;
        String[] tok = n.split("\\s+");
        String kind = EXPENSE;
        boolean money = false;
        for (int i = 0; i < tok.length; i++) {
            if (in(BILL_WORDS, tok[i])) kind = BILL;
            else if (in(INSTALLMENT_WORDS, tok[i])) kind = INSTALLMENT;
            if (in(MONEY, tok[i])) money = true;
        }
        // «يوم ٥» is the day the installment comes down, not an amount: read as an amount it made
        // «عليا قسط ٥٠٠ يوم ٥» two records - the installment named «يوم» and a five-pound expense he never spent
        int dueDay = 0;
        int dayAt = -1;
        for (int i = 0; i + 1 < tok.length; i++) {
            if (!"يوم".equals(tok[i])) continue;
            long d = amountOf(tok[i + 1]);
            if (d > 0 && d % 100 == 0) { dueDay = (int) (d / 100); dayAt = i + 1; }
        }
        // the amounts, each followed by the words that name what it was
        List<Line> out = new ArrayList<Line>();
        int pairs = 0;
        for (int i = 0; i < tok.length; i++) {
            if (i == dayAt) continue;
            long amount = amountOf(tok[i]);
            // «اشتريت عيش بـ٥ جنيه»: the «بـ» that means "for" sits on the number, and the amount was invisible
            if (amount < 0 && tok[i].length() > 1 && tok[i].charAt(0) == '\u0628') amount = amountOf(tok[i].substring(1));
            if (amount < 0) continue;
            StringBuilder cat = new StringBuilder();
            String when = "";
            int j = i + 1;
            for (; j < tok.length; j++) {
                if (amountOf(tok[j]) >= 0) break;
                // a money verb after an amount starts the next record, so it is not part of this one's name:
                // «فاتورة الكهربا ٣٠٠ ودفعت ٢٠» named the bill «ودفعت»
                if (in(VERBS, bare(tok[j]))) break;
                if (in(GLUE, tok[j])) continue;
                // «يوم» and the day after it are when it comes down, not what it was
                if ("يوم".equals(tok[j]) || j == dayAt) continue;
                if (in(CURRENCY, bare(tok[j]))) continue;
                if (in(WHEN_WORDS, tok[j])) { when = when.length() == 0 ? tok[j] : when + " " + tok[j]; continue; }
                if (cat.length() > 0) cat.append(' ');
                cat.append(tok[j]);
                if (cat.length() > 40) break;
            }
            // the name can come BEFORE the amount: «ضيف فاتورة الكهربا ٣٠٠» names the bill before its number,
            // and a bill with no name is a row he cannot recognise later (16 December)
            if (cat.length() == 0) cat.append(nameBefore(tok, i));
            // the day can come before the amount: «دفعت امبارح ٤٠ أكل» is yesterday's record, and dropping the day put
            // it under today
            if (when.length() == 0) when = whenBefore(tok, i);
            if (cat.length() > 0) pairs++;
            // the day the installment comes down travels with the row, in his own words
            if (when.length() == 0 && dueDay > 0) when = "يوم " + Calc.toArabicDigits(String.valueOf(dueDay));
            // the kind comes from the words nearest this amount, never from the sentence: «فاتورة الكهربا ٣٠٠
            // ودفعت ٢٠ مواصلات» is a bill of 300 and a ride of 20, and one kind for the sentence made the ride
            // a bill, which is the app telling him he owes money he has already spent
            String lineKind = kindNear(tok, i);
            if (EXPENSE.equals(lineKind)) lineKind = kindIn(cat.toString());
            out.add(new Line(lineKind, amount, cat.toString(), when));
            i = j - 1;
        }
        if (out.isEmpty()) {
            // no amount at all: «ضيفها فاتورة كهربا دي» is a bill waiting for its number, and «صرفت مواصلات» or
            // «دفعت الكهربا» is an expense waiting for one (main, 23 December: the chat asks for exactly what is
            // missing instead of answering nothing at all)
            // a note is a note: «سجل عندي تذكير النهاردة» and «سجلها عندك اشتري لبس» carry a money verb and no
            // amount, and turning them into an expense waiting for its price would file a note as a purchase
            // (found by ScheduleTest and DetailTest, 23 December)
            boolean note = false;
            for (int i = 0; i < tok.length; i++) if (in(NOTE_WORDS, tok[i])) { note = true; break; }
            if (money && !(note && EXPENSE.equals(kind))) {
                StringBuilder cat = new StringBuilder();
                for (int i = 0; i < tok.length; i++) {
                    if (in(MONEY, tok[i]) || in(BILL_WORDS, tok[i]) || in(INSTALLMENT_WORDS, tok[i])
                            || in(GLUE, tok[i]) || in(WHEN_WORDS, tok[i])) continue;
                    if (cat.length() > 0) cat.append(' ');
                    cat.append(tok[i]);
                }
                Plan p = new Plan(said);
                p.add(new Line(kind, 0, cat.toString(), ""));
                return p;
            }
            return null;
        }
        // two amounts with no verb are a list - that is how he says a list - but two amounts with an operation in the
        // sentence are arithmetic: «52 زايد 38» and «احسب 15 في المية من 400» were filed as expenses the moment the note
        // verbs made them a plan (found 21 December). A money word still makes them records: «دفعت ٢٠ و٣٠».
        if (!money && Calc.isSum(said)) return null;
        if (!money && pairs < 2) return null;
        Plan p = new Plan(said);
        for (int i = 0; i < out.size(); i++) p.add(out.get(i));
        return p;
    }

    /**
     * The words that name this record when they sit in front of the amount: «فاتورة الكهربا ٣٠٠» and
     * «قسط التلاجة ٥٠٠». It stops at a verb, another amount, or the kind word itself.
     */
    /** The day word just before the amount: «دفعت امبارح ٤٠ أكل». */
    static String whenBefore(String[] tok, int i) {
        for (int k = i - 1; k >= 0 && k >= i - 3; k--) {
            if (in(WHEN_WORDS, bare(tok[k]))) return tok[k];
            if (amountOf(tok[k]) >= 0) break;
        }
        return "";
    }

    static String nameBefore(String[] tok, int at) {
        StringBuilder b = new StringBuilder();
        for (int i = at - 1; i >= 0; i--) {
            String t = tok[i];
            if (amountOf(t) >= 0) break;
            if (in(VERBS, bare(t))) break;
            if (in(BILL_WORDS, t) || in(INSTALLMENT_WORDS, t) || in(MONEY, t)) break;
            if (in(GLUE, t) || in(WHEN_WORDS, t)) continue;
            b.insert(0, b.length() == 0 ? t : t + " ");
            if (b.length() > 40) break;
        }
        return b.toString().trim();
    }

    /**
     * Whether he is asking to hear what is already recorded rather than saying something new:
     * «اقرا مصاريفي», «مصاريفي كام», «كشف حسابي», «انا صرفت كام».
     *
     * Asked before parse(), because «مصاريفي كام» has no amount and would otherwise be nothing at all.
     */
    /**
     * True when he is asking what he still OWES (main, 23 December): «فاضل عليّ كام؟» is a different number from
     * what he spent, and it used to answer «مفهمتش إن ده مصروف» because no money word was in it.
     */
    public static boolean asksOwed(String said) {
        String n = Normalize.of(said);
        if (n.length() == 0) return false;
        boolean ask = n.contains("كام") || n.contains("قد ايه") || n.contains("اد ايه");
        boolean owed = n.contains("علي") || n.contains("فاضل") || n.contains("مستحق") || n.contains("لسه");
        if (ask && owed) return true;
        // «فاضل إيه عليّا؟» asks the same thing without the word «كام»
        return owed && n.contains("ايه");
    }

    public static boolean reads(String said) {
        String n = Normalize.of(said);
        if (n.length() == 0) return false;
        if (asksOwed(said)) return true;
        boolean ask = n.contains("اقرا") || n.contains("اعرض") || n.contains("قوللي")
                || n.contains("كام") || n.contains("مجموع") || n.contains("كشف");
        boolean money = n.contains("مصاريف") || n.contains("مصروف") || n.contains("حساب")
                || n.contains("صرفت") || n.contains("دفعت") || n.contains("فواتير");
        return ask && money;
    }

    /**
     * The kind of the record whose amount sits at {@code i}, from the words just before it.
     *
     * The scan stops at the previous amount or at a money verb, so a «فاتورة» at the front of the sentence
     * cannot make a later «دفعت ٢٠» a bill. «ودفعت» is «دفعت»: Arabic glues the «و» onto the front.
     */
    static String kindNear(String[] tok, int i) {
        for (int k = i - 1; k >= 0 && k >= i - 4; k--) {
            if (amountOf(tok[k]) >= 0) break;
            String w = bare(tok[k]);
            // the nouns first: «فاتورة» and «قسط» are money words too, so a money-word break above them would
            // stop the scan on the very word that names the record's kind
            if (in(BILL_WORDS, w)) return BILL;
            if (in(INSTALLMENT_WORDS, w)) return INSTALLMENT;
            if (in(VERBS, w)) break;
        }
        return EXPENSE;
    }

    /** The kind named by the words that describe the amount: «٣٠٠ فاتورة كهربا» is a bill, not a spend. */
    static String kindIn(String words) {
        if (words == null || words.length() == 0) return EXPENSE;
        String[] w = words.split("\\s+");
        for (int i = 0; i < w.length; i++) {
            String b = bare(w[i]);
            if (in(BILL_WORDS, b)) return BILL;
            if (in(INSTALLMENT_WORDS, b)) return INSTALLMENT;
        }
        return EXPENSE;
    }

    /**
     * The word without the «و» Arabic glues onto the front of it: «ودفعت» is «دفعت» and «و٣٠٠» is 300.
     *
     * Only when what is left is a number or a word this class already knows, so «واحد» stays «واحد».
     */
    static String bare(String w) {
        if (w == null || w.length() < 2 || w.charAt(0) != '\u0648') return w;
        String rest = w.substring(1);
        if (Normalize.digit(rest.charAt(0))) return rest;
        if (in(MONEY, rest) || in(BILL_WORDS, rest) || in(INSTALLMENT_WORDS, rest)) return rest;
        return w;
    }

    /**
     * The amount in a token, with the «و» Arabic glues onto the front of it.
     *
     * Without this the «و» made «و٣٠٠» a word instead of a number, so it went into the previous record's
     * name and the record it belonged to was never written at all.
     */
    public static long amountOf(String token) {
        long a = amount(token);
        if (a >= 0) return a;
        String b = bare(token);
        if (b == token) return -1;
        return amount(b);
    }

    /** Pounds from what he said, as piastres. -1 when the token is not an amount. */
    public static long amount(String token) {
        if (token == null || token.length() == 0) return -1;
        /* كل الأرقام بتتحول في مكان واحد (Digits)، فالقراءة هنا مابتشوفش غير الأرقام اللاتينية */
        if (Digits.ambiguous(token)) return -1;
        token = Digits.toWestern(token);
        long whole = 0;
        long frac = 0, scale = 1;
        boolean dot = false, digit = false;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') c = (char) ('0' + (c - '\u0660'));
            else if (c >= '\u06F0' && c <= '\u06F9') c = (char) ('0' + (c - '\u06F0'));
            if (c >= '0' && c <= '9') {
                digit = true;
                if (dot) { scale *= 10; frac = frac * 10 + (c - '0'); }
                else whole = whole * 10 + (c - '0');
            } else if (c == '.' || c == 0x066B) {
                if (dot) return -1;
                dot = true;
            } else {
                return -1;
            }
        }
        if (!digit) return -1;
        long piastres = whole * 100 + (frac * 100) / scale;
        return piastres > 0 ? piastres : -1;
    }

    static boolean in(String[] list, String w) {
        for (int i = 0; i < list.length; i++) if (list[i].equals(w)) return true;
        return false;
    }

    static String word(String kind) {
        if (BILL.equals(kind)) return "فاتورة";
        if (INSTALLMENT.equals(kind)) return "قسط";
        return "مصروف";
    }

    /** «٢٠»، «٢٠٫٥٠»: his numerals, and a fraction only when there is one. */
    static String money(long piastres) {
        long pounds = piastres / 100;
        long rest = piastres % 100;
        if (rest == 0) return arabic(pounds);
        StringBuilder sb = new StringBuilder(arabic(pounds)).append('\u066B');
        if (rest < 10) sb.append('\u0660');
        return sb.append(arabic(rest)).toString();
    }

    /**
     * The day a record was saved, short, in his numerals: «١٤/١٢».
     *
     * It lives here rather than on a screen because a sentence he confirms has to be buildable without a screen
     * around it - the confirmation for deleting a row names the day, and that sentence is tested on its own.
     */
    public static String day(long at) {
        if (at <= 0) return "—";
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(at);
        return arabic(c.get(java.util.Calendar.DAY_OF_MONTH)) + "/" + arabic(c.get(java.util.Calendar.MONTH) + 1);
    }

    static String arabic(long n) {
        String s = String.valueOf(n);
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(c >= '0' && c <= '9' ? (char) ('\u0660' + (c - '0')) : c);
        }
        return sb.toString();
    }

    static String fix(String s) { return s == null ? "" : s.replace('\t', ' ').replace('\n', ' '); }
}
