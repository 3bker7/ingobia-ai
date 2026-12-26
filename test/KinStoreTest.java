import ai.ingobia.voice.KinStore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * «خالتي = هدى»: the answer he gave once is kept, and the contact going away is the only thing that ends it
 * (main, 26 December).
 *
 * <p>The store is a map here, exactly as it is a file on the phone: the rules are the same, and nothing in this
 * test touches Android or a real contact book.
 */
public final class KinStoreTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static final class Mem implements KinStore.Store {
        final Map<String, String> m = new HashMap<String, String>();
        public String get(String name) { return m.get(name); }
        public void put(String name, String value) { m.put(name, value); }
    }

    public static void main(String[] a) {
        Mem s = new Mem();

        // nothing taught yet: no answer, and nothing invented
        ok("a word he never taught answers nothing", KinStore.numberFor(s, "كلم خالتي").length() == 0);
        ok("a sentence with no kinship word answers nothing", KinStore.numberFor(s, "كلم طارق").length() == 0);

        // he taught it once
        ok("the answer is remembered", KinStore.remember(s, "كلم خالتي", "هدى", "01001234567"));
        ok("and it comes back for the same word", "01001234567".equals(KinStore.numberFor(s, "كلم خالتي")));
        ok("and for another form of the same word", "01001234567".equals(KinStore.numberFor(s, "ابعت لخالة رسالة")));
        ok("and the name he taught comes back too", "هدى".equals(KinStore.nameFor(s, "كلم خالتي")));
        ok("a different person is not the same word", KinStore.numberFor(s, "كلم عمي").length() == 0);

        // the number written another way is the same line
        ok("a number with a country code is the same contact", KinStore.sameNumber("+201001234567", "01001234567"));
        ok("two different numbers are two people", !KinStore.sameNumber("01001234567", "01009999999"));

        // the contact goes: the answer goes with it, and the app asks once and learns again
        List<String> phone = new ArrayList<String>(Arrays.asList("01009999999"));
        ok("the answer goes when the contact goes", KinStore.dropGone(s, phone) == 1);
        ok("and it asks again", KinStore.numberFor(s, "كلم خالتي").length() == 0);
        ok("teaching it again works", KinStore.remember(s, "كلم خالتي", "منى", "01009999999")
                && "منى".equals(KinStore.nameFor(s, "كلم خالتي")));

        // a contact still on the phone keeps its answer
        ok("a contact still there keeps its answer", KinStore.dropGone(s, phone) == 0
                && "01009999999".equals(KinStore.numberFor(s, "كلم خالتي")));

        // he changes his mind
        ok("he can take it back", KinStore.forget(s, "كلم خالتي") && KinStore.numberFor(s, "كلم خالتي").length() == 0);
        ok("taking back what was never there is not a change", !KinStore.forget(s, "كلم عمي"));

        // nothing half-written
        ok("an answer with no number is not remembered", !KinStore.remember(s, "كلم خالتي", "هدى", ""));
        ok("an answer with no name is not remembered", !KinStore.remember(s, "كلم خالتي", "", "01001234567"));
        ok("a sentence with no kinship word teaches nothing", !KinStore.remember(s, "كلم طارق", "طارق", "01001234567"));

        System.out.println("KinStoreTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
