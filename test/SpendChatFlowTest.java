import ai.ingobia.voice.Records;
import ai.ingobia.voice.SpendChat;

import java.util.ArrayList;
import java.util.List;

/**
 * The chat on a full sentence of his: «دفعت ٢٠ مواصلات ٢٦ أكل ٤٠ شحن».
 *
 * <p>Main's condition for saying the chat works, 21 December: three records in the store, and the answer is his own
 * sentence with what was written - not a phrase of ours. The store here is the same interface the screen writes
 * through, so a row that would not reach the ledger fails here first.
 */
public class SpendChatFlowTest {

    static int pass = 0, fail = 0;

    static void t(String what, boolean ok) {
        if (ok) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static final class Fake implements Records.Store {
        final List<String> rows = new ArrayList<String>();
        public boolean write(String row) { rows.add(row); return true; }
    }

    public static void main(String[] a) {
        String said = "دفعت ٢٠ مواصلات ٢٦ أكل ٤٠ شحن";
        SpendChat.Turn turn = SpendChat.turn(said, "");
        t("the chat reads the sentence", turn.plan != null && turn.plan.lines.size() == 3);
        t("and it is savable, not a question", turn.saves());
        Fake store = new Fake();
        Records.Press press = new Records.Press();
        press.run(turn.plan, "spend-chat", store, 1765584000000L);
        t("three rows reach the store", store.rows.size() == 3);
        t("20 / 26 / 40", store.rows.size() == 3 && store.rows.get(0).contains("2000")
                && store.rows.get(1).contains("2600") && store.rows.get(2).contains("4000"));
        t("and the sentence travels with every row", store.rows.size() == 3
                && store.rows.get(0).contains(said) && store.rows.get(2).contains(said));
        // the press is one press: pressing again writes nothing
        press.run(turn.plan, "spend-chat", store, 1765584000000L);
        t("a second press writes nothing", store.rows.size() == 3);
        // his sentence comes back, with the items, on one line
        String reply = SpendChat.savedLine(said, turn.plan);
        t("the reply is his sentence", reply.contains(said));
        t("with the three items", reply.contains("مواصلات") && reply.contains("أكل") && reply.contains("شحن"));
        t("on one line", reply.indexOf('\n') < 0);
        // a sentence with a part missing asks once and writes nothing
        SpendChat.Turn ask = SpendChat.turn("دفعت ٤٠ أكل و مواصلات", "");
        t("an incomplete line is a question", ask.asking || ask.saves());
        // a bill with no number is a question, not a record of nothing
        SpendChat.Turn bill = SpendChat.turn("ضيفها فاتورة كهربا", "");
        t("a bill with no number asks for the number", bill.asking && bill.reply.contains("بكام"));
        // the same sentence twice in a row: the second is a question, not a second row (the release gate found the
        // guard keyed on the screen id, so a new confirm screen with the same id wrote the three rows twice)
        ai.ingobia.voice.SpendChat.forget();
        long t0 = 1765584000000L;
        SpendChat.Turn first = SpendChat.turn(said, "", t0);
        Fake store2 = new Fake();
        new Records.Press().run(first.plan, "spend-chat", store2, t0);
        ai.ingobia.voice.SpendChat.saved(said, first.plan, t0);
        t("one sentence writes three rows", store2.rows.size() == 3);
        // main, 24 December: the same sentence inside a short window is one movement, not a second row, and it is not
        // a question either - a question is still one «أيوه» away from a row he did not ask for. The old rows here
        // pinned the old decision (RULES 28: a test pins a decision, and the decision changed).
        SpendChat.Turn again = SpendChat.turn(said, "", t0 + 1000L);
        t("the same sentence again writes nothing and asks nothing", !again.asking && !again.saves());
        t("and it says so", again.reply.contains("قبل كده"));
        t("with no plan to run", again.plan == null);
        // the same sentence after the window is a new expense
        SpendChat.Turn muchLater = SpendChat.turn(said, "", t0 + 3L * 60L * 60L * 1000L);
        t("the same sentence three hours later is a new expense", muchLater.saves());
        // a different movement is not a repeat
        ai.ingobia.voice.SpendChat.forget();
        SpendChat.Turn a1 = SpendChat.turn("دفعت ٣٠ جنيه اكل", "", t0);
        ai.ingobia.voice.SpendChat.saved("دفعت ٣٠ جنيه اكل", a1.plan, t0);
        SpendChat.Turn a2 = SpendChat.turn("دفعت ٤٠ جنيه اكل", "", t0 + 1000L);
        t("a different amount is a new movement", !a2.repeat && a2.saves());
        ai.ingobia.voice.SpendChat.forget();

        // the same movement twice inside one sentence: two coffees are two rows, and the guard on the row text wrote
        // one of them and lost ten pounds (the release gate, 21 December)
        ai.ingobia.voice.SpendChat.forget();
        SpendChat.Turn twice = SpendChat.turn("دفعت ١٠ قهوة ١٠ قهوة", "", t0);
        t("two identical items in one sentence are two lines", twice.plan != null && twice.plan.lines.size() == 2);
        Fake store4 = new Fake();
        Records.Press one = new Records.Press();
        one.run(twice.plan, "spend-chat", store4, t0);
        t("and both rows are written", store4.rows.size() == 2);
        t("ten pounds twice", store4.rows.size() == 2 && store4.rows.get(0).contains("1000")
                && store4.rows.get(1).contains("1000"));
        // the same plan pressed twice on the same press is still one write per line
        one.run(twice.plan, "spend-chat", store4, t0);
        t("the same plan does not write again", store4.rows.size() == 2);
        ai.ingobia.voice.SpendChat.forget();

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
