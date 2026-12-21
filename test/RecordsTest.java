import ai.ingobia.voice.Records;

/**
 * Expenses, bills and installments from his own sentences, and the one screen he presses.
 *
 * The cases below are his words, not invented ones: the three-record sentence from his list, the bill he
 * points at before saying how much, and the installment he says with a month. What is asserted is what
 * money needs: an amount is never invented, nothing is savable while a line is missing something, and a
 * sentence that is not about money produces nothing at all rather than a record with a guess in it.
 */
public class RecordsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String show(Records.Plan p) {
        return p == null ? "(null)" : p.describe().replace("\n", " | ");
    }

    public static void main(String[] a) {
        // ---- the sentence he gave: three records, one screen, one press
        Records.Plan three = Records.parse("انا دفعت 20 مواصلات 26 أكل 40 شحن");
        ok("three records from one sentence: " + (three == null ? 0 : three.lines.size()),
                three != null && three.lines.size() == 3);
        if (three != null && three.lines.size() == 3) {
            ok("the first is 20 pounds of transport: " + three.lines.get(0).piastres,
                    three.lines.get(0).piastres == 2000 && "مواصلات".equals(three.lines.get(0).category));
            ok("the second is 26 pounds of food: " + three.lines.get(1).piastres,
                    three.lines.get(1).piastres == 2600 && "اكل".equals(three.lines.get(1).category));
            ok("the third is 40 pounds of credit: " + three.lines.get(2).piastres,
                    three.lines.get(2).piastres == 4000 && "شحن".equals(three.lines.get(2).category));
            ok("every line is a plain expense", Records.EXPENSE.equals(three.lines.get(0).kind)
                    && Records.EXPENSE.equals(three.lines.get(1).kind)
                    && Records.EXPENSE.equals(three.lines.get(2).kind));
            ok("the plan is savable only because every line is sure", three.savable());
            ok("the headline counts them in his numerals: " + three.headline(),
                    three.headline().contains("٣"));
            ok("each line reads in his language: " + show(three),
                    three.describe().contains("٢٠") && three.describe().contains("مواصلات"));
        }

        // ---- the bill he points at before saying how much: never an invented amount
        Records.Plan bill = Records.parse("ضيفها فاتورة كهربا دي");
        ok("a bill with no amount is still a record: " + show(bill), bill != null && bill.lines.size() == 1);
        if (bill != null && bill.lines.size() == 1) {
            ok("it is a bill", Records.BILL.equals(bill.lines.get(0).kind));
            ok("its category is the word he used: " + bill.lines.get(0).category,
                    bill.lines.get(0).category.contains("كهربا"));
            ok("its amount is zero, meaning not said, not free", bill.lines.get(0).piastres == 0);
            ok("and it is not sure", !bill.lines.get(0).sure());
            ok("so the plan is not savable: " + bill.headline(), !bill.savable());
            ok("the screen says the amount is missing: " + bill.describe(),
                    bill.describe().contains("المبلغ لسه"));
            // he fills the amount in, then it is savable
            Records.Plan filled = bill.edit(0, bill.lines.get(0).withAmount(35000));
            ok("after he says the amount it can be saved", filled.savable());
        }

        // ---- an installment, with the month he said
        Records.Plan inst = Records.parse("قسط ٥٠٠ الشهر ده");
        ok("an installment: " + show(inst), inst != null && inst.lines.size() == 1
                && Records.INSTALLMENT.equals(inst.lines.get(0).kind));
        if (inst != null && inst.lines.size() == 1) {
            ok("its amount is 500 pounds", inst.lines.get(0).piastres == 50000);
            ok("the month is kept: " + inst.lines.get(0).when, inst.lines.get(0).when.contains("الشهر"));
        }

        // ---- a sentence that is not about money produces nothing, not a guess
        ok("a call is not an expense", Records.parse("اتصل على محمود") == null);
        ok("a search is not an expense", Records.parse("دور على صيدلية") == null);
        ok("an empty sentence is not an expense", Records.parse("") == null);
        ok("one amount and no money word is not an expense", Records.parse("٢٠ مواصلات") == null);
        ok("two amounts and no verb is a list, because that is how he says a list",
                Records.parse("20 مواصلات 26 أكل") != null);

        // ---- the amount is read as money, not as text
        ok("Arabic-Indic digits read the same", Records.amount("٢٥") == 2500);
        ok("a fraction is money too", Records.amount("٢٠.٥٠") == 2050);
        ok("a word is not an amount", Records.amount("مواصلات") == -1);
        ok("zero is not an amount", Records.amount("0") == -1);

        // ---- the plan travels through an Intent and comes back the same
        Records.Plan p = Records.parse("دفعت 15 مواصلات");
        String back = Records.Plan.decode(p.encode()).describe();
        ok("the plan survives encode and decode: " + back, back.equals(p.describe()));

        // ---- one press saves all of them, and an edited line is what gets saved
        if (three != null) {
            Records.Plan edited = Records.parse("انا دفعت 20 مواصلات 26 أكل 40 شحن");
            edited.edit(1, edited.lines.get(1).withAmount(3000));
            ok("the edit is what the plan now carries: " + edited.describe(),
                    edited.lines.get(1).piastres == 3000);
            ok("editing one line does not touch the others",
                    edited.lines.get(0).piastres == 2000 && edited.lines.get(2).piastres == 4000);
            ok("an index that is not there changes nothing",
                    edited.edit(9, edited.lines.get(0)) == edited && edited.lines.size() == 3);
        }

        // ---- where a record came from, because money that is wrong later has to be traceable
        Records.Plan said = Records.parse("انا دفعت 20 مواصلات 26 أكل");
        ok("the plan keeps the sentence he said: " + (said == null ? "" : said.source),
                said != null && "انا دفعت 20 مواصلات 26 أكل".equals(said.source));
        if (said != null) {
            ok("a line he did not touch is not marked as edited", !said.lines.get(0).edited);
            said.edit(0, said.lines.get(0).withAmount(2500));
            ok("a line he changed is marked as edited", said.lines.get(0).edited);
            ok("the other line is still his, untouched", !said.lines.get(1).edited);
            String row = said.row(0);
            ok("the stored row carries the sentence and the edit: " + row,
                    row.contains("2500") && row.contains("\t1\t") && row.contains("انا دفعت"));
            String row1 = said.row(1);
            ok("and the untouched row says so: " + row1, row1.contains("\t0\t") && row1.contains("اكل"));
            Records.Plan back2 = Records.Plan.decode(said.encode());
            ok("both survive the trip: " + back2.source, back2.source.equals(said.source)
                    && back2.lines.get(0).edited && !back2.lines.get(1).edited
                    && back2.lines.get(0).piastres == 2500);
            ok("an index that is not there produces no row", said.row(7).length() == 0);
        }

        // ---- one press: every line once, nothing twice, nothing at all while a line is missing
        final java.util.List<String> written = new java.util.ArrayList<String>();
        Records.Store store = new Records.Store() {
            public boolean write(String row) { written.add(row); return true; }
        };
        Records.Plan p3 = Records.parse("انا دفعت 20 مواصلات 26 أكل 40 شحن");
        Records.Press press = new Records.Press();
        String first = press.run(p3, "screen-1", store);
        ok("one press writes all three rows: " + first + " / " + written.size(),
                written.size() == 3 && first.contains("٣"));
        String second = press.run(p3, "screen-1", store);
        ok("a second press on the same screen writes nothing: " + second,
                written.size() == 3 && second.contains("قبل كده"));
        // the guard is the movement, not the screen: a second confirm screen with the same three rows wrote them
        // again, and the gate found it on 21 December (three rows became six). Another screen is not a new movement.
        press.run(p3, "screen-2", store);
        ok("another screen with the same rows writes nothing: " + written.size(), written.size() == 3);

        final java.util.List<String> none = new java.util.ArrayList<String>();
        Records.Store other = new Records.Store() {
            public boolean write(String row) { none.add(row); return true; }
        };
        Records.Plan waiting = Records.parse("ضيفها فاتورة كهربا دي");
        String blocked = new Records.Press().run(waiting, "screen-3", other);
        ok("a line with no amount is never written: " + blocked,
                none.isEmpty() && blocked.contains("سطر ناقص"));

        Records.Plan broken = Records.parse("دفعت 15 مواصلات");
        Records.Store fails = new Records.Store() {
            public boolean write(String row) { return false; }
        };
        String bad = new Records.Press().run(broken, "screen-4", fails);
        ok("a store that cannot write says so and claims nothing: " + bad,
                bad.contains("مفيش حاجة اتسجلت"));

        // what lands in the store is the row he approved, with his edit marked
        final java.util.List<String> landed = new java.util.ArrayList<String>();
        Records.Store keep = new Records.Store() {
            public boolean write(String row) { landed.add(row); return true; }
        };
        Records.Plan edited2 = Records.parse("انا دفعت 20 مواصلات");
        edited2.edit(0, edited2.lines.get(0).withAmount(2500));
        new Records.Press().run(edited2, "screen-5", keep);
        ok("the stored row carries the edited amount, the flag and the sentence: "
                + (landed.isEmpty() ? "" : landed.get(0)),
                landed.size() == 1 && landed.get(0).contains("2500") && landed.get(0).contains("\t1\t")
                        && landed.get(0).contains("انا دفعت"));

        // ---- the screen as text, so the lines and the edit flag can be read here and not only on a phone
        // (the activity itself is compiled by ./build.sh; this is what it puts on the screen)
        Records.Plan screen = Records.parse("انا دفعت 20 مواصلات 26 أكل");
        screen.edit(1, screen.lines.get(1).withAmount(3000));
        System.out.println("     the screen, as he will read it:");
        System.out.println("       " + screen.headline());
        String[] shown = screen.describe().split("\n");
        for (int i = 0; i < shown.length; i++) {
            System.out.println("       " + shown[i] + (screen.lines.get(i).edited ? "  (اتعدّل)" : ""));
        }
        System.out.println("       [" + (screen.savable() ? "احفظ" : "كمّل السطور الأول") + "]");
        ok("the screen marks the line he edited and not the one he did not",
                screen.describe().contains("٣٠") && screen.lines.get(1).edited && !screen.lines.get(0).edited);

        // ---- the gate sits in front of every intent, so it must not swallow the other commands
        ok("a calculation is not a record", Records.parse("احسب ٢٠ في ٤") == null);
        ok("an alarm is not a record", Records.parse("نبهني ٧ الصبح") == null);
        ok("a timer is not a record", Records.parse("مؤقت ١٠ دقايق") == null);
        ok("a message is not a record", Records.parse("ابعت رسالة لمحمود") == null);
        ok("a reminder is not a record", Records.parse("فكرني بكرة بـ«اشتري فاكهة»") == null);
        ok("an app is not a record", Records.parse("افتح واتساب") == null);

        // ---- reading back what was saved: a record nobody can read is not a record
        java.util.List<String> stored = new java.util.ArrayList<String>();
        Records.Plan day = Records.parse("انا دفعت 20 مواصلات 26 أكل 40 شحن");
        new Records.Press().run(day, "screen-9", new Records.Store() {
            public boolean write(String row) { stored.add(row); return true; }
        });
        Records.Ledger ledger = Records.Ledger.of(stored);
        ok("the ledger reads back every saved row: " + ledger.lines.size(), ledger.lines.size() == 3);
        ok("the total is added in piastres, not floats: " + ledger.total(), ledger.total() == 8600);
        ok("the totals are per category in his words: " + ledger.byCategory(),
                ledger.byCategory().get("مواصلات").longValue() == 2000
                        && ledger.byCategory().get("اكل").longValue() == 2600
                        && ledger.byCategory().get("شحن").longValue() == 4000);
        ok("and he hears one sentence: " + ledger.say(),
                ledger.say().contains("٨٦") && ledger.say().contains("مواصلات") && ledger.say().contains("٣"));
        ok("an empty ledger says so instead of zero", Records.Ledger.of(new java.util.ArrayList<String>())
                .say().contains("مفيش"));
        java.util.List<String> junk = new java.util.ArrayList<String>();
        junk.add("not a row");
        junk.add("expense\tابو\tاكل\t\t0\tsaid");
        ok("a row that does not parse is skipped, not guessed at", Records.Ledger.of(junk).lines.isEmpty());

        // ---- asking to hear it, which must not be read as a new record
        ok("«اقرا مصاريفي» is a question, not a record",
                Records.reads("اقرا مصاريفي") && Records.parse("اقرا مصاريفي") == null);
        ok("«مصاريفي كام» is a question", Records.reads("مصاريفي كام"));
        ok("«كشف حسابي» is a question", Records.reads("كشف حسابي"));
        ok("«انا صرفت كام» is a question", Records.reads("انا صرفت كام"));
        ok("«دفعت ٢٠ مواصلات» is a record, not a question", !Records.reads("دفعت ٢٠ مواصلات"));

        // ---- every saved row carries the moment it was saved, so the list can show a day
        final java.util.List<String> dated = new java.util.ArrayList<String>();
        Records.Plan one2 = Records.parse("دفعت 20 مواصلات");
        new Records.Press().run(one2, "screen-10", new Records.Store() {
            public boolean write(String row) { dated.add(row); return true; }
        }, 1765570000000L);
        ok("the stored row carries the time: " + (dated.isEmpty() ? "" : dated.get(0)),
                dated.size() == 1 && dated.get(0).endsWith("\t1765570000000"));
        Records.Ledger withDay = Records.Ledger.of(dated);
        ok("the ledger reads the time back: " + withDay.lines.get(0).at,
                withDay.lines.get(0).at == 1765570000000L);
        ok("the newest is first in the list", withDay.recent(1).get(0).piastres == 2000);

        System.out.println("RecordsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
