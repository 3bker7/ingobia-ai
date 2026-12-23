import ai.ingobia.voice.Records;
import ai.ingobia.voice.SpendChat;

import java.util.ArrayList;
import java.util.List;

/**
 * «فاضل عليّ كام؟» is a question with an answer (main, 23 December): the total he owes, said on its own, kept
 * separate from what he spent. Measured on the simulator before this existed it answered «مفهمتش إن ده مصروف»,
 * while «مصاريفي كام» worked - so the one question a man asks before a bill is late had no answer.
 *
 * Numbers from the simulator.
 */
public final class OwedAskTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        List<String> rows = new ArrayList<String>();
        rows.add("expense\t20000\tاكل\t\t0\tصرفت ٢٠٠ أكل\t1700000000000");
        rows.add("bill\t30000\tالكهربا\t\t0\tفاتورة الكهربا ٣٠٠\t1700000000001");

        // --- the question is recognised in the ways he would say it
        String[] asks = {"فاضل عليّ كام؟", "فاضل عليا كام", "عليّ كام", "فاضل إيه عليّا", "مستحق عليّ كام"};
        for (int i = 0; i < asks.length; i++) {
            ok("«" + asks[i] + "» is the owed question", Records.asksOwed(asks[i]));
            ok("and it has an answer: «" + SpendChat.owed(asks[i], rows) + "»",
                    SpendChat.owed(asks[i], rows) != null);
        }
        ok("«مصاريفي كام» is not the owed question", !Records.asksOwed("مصاريفي كام"));

        // --- the answer: the owed total with its names, and what he spent said separately
        String said = SpendChat.owed("فاضل عليّ كام؟", rows);
        ok("it says what he owes: «" + said + "»", said.contains("٣٠٠"));
        ok("it names the bill it is made of", said.contains("الكهربا"));
        ok("and it keeps the spent money separate", said.contains("صرفت") && said.contains("٢٠٠"));
        ok("the owed number is not the spent number", !said.contains("٥٠٠"));

        // --- nothing owed is said plainly
        List<String> spentOnly = new ArrayList<String>();
        spentOnly.add("expense\t20000\tاكل\t\t0\tصرفت ٢٠٠ أكل\t1700000000000");
        String none = SpendChat.owed("فاضل عليّ كام؟", spentOnly);
        ok("nothing owed is said: «" + none + "»", none.contains("مفيش حاجة عليك"));
        String empty = SpendChat.owed("فاضل عليّ كام؟", new ArrayList<String>());
        ok("and with nothing recorded at all: «" + empty + "»", empty.contains("مفيش حاجة عليك"));

        // --- the reading question still reads everything, and a bill he paid leaves the owed number
        ok("«مصاريفي كام» still asks for the whole list", SpendChat.owed("مصاريفي كام", rows) == null);
        List<String> paid = new ArrayList<String>();
        paid.add("expense\t30000\tالكهربا\t\t0\tفاتورة الكهربا ٣٠٠\t1700000000001");
        String afterPay = SpendChat.owed("فاضل عليّ كام؟", paid);
        ok("after paying it there is nothing owed: «" + afterPay + "»", afterPay.contains("مفيش حاجة عليك"));
        ok("and the money that left is still said", afterPay.contains("٣٠٠"));

        System.out.println("OwedAskTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
