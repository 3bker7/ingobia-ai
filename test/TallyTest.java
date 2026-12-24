import ai.ingobia.voice.Tally;

import java.lang.reflect.Method;

/**
 * The count of what the app understood of his own speech, taken on the phone.
 *
 * <p>Main, 24 December: the app uploads nothing, so the ratio cannot be measured from outside. It has to be counted
 * where the sentences are. Four kinds, and the two that ask are not the same as the one that did not understand - a
 * question asked before a message goes out is the app having read the sentence, and counting it as a miss would make
 * the number lie downwards.
 *
 * <p>The last check is the one that keeps the promise: no method here takes a sentence, so there is nothing in the
 * class that could hold a word he said.
 */
public class TallyTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        Tally.clearForTest();

        // ---- the four kinds, one by one
        ok("no question, nothing missing: understood and done", Tally.kind(false, false, false) == Tally.DONE);
        ok("asked before running it: understood, and asked first", Tally.kind(true, true, false) == Tally.ASKED_BEFORE);
        ok("asked for the hour: understood, one thing missing", Tally.kind(true, false, false) == Tally.ASKED_DETAIL);
        ok("could not read the sentence at all", Tally.kind(true, false, true) == Tally.NOT_UNDERSTOOD);
        ok("a sentence it could not read is not counted as a confirmation",
                Tally.kind(true, true, true) == Tally.NOT_UNDERSTOOD);

        // ---- the counts only ever go up, and the four are kept apart
        Tally.add(Tally.DONE);
        Tally.add(Tally.DONE);
        Tally.add(Tally.ASKED_BEFORE);
        Tally.add(Tally.ASKED_DETAIL);
        Tally.add(Tally.NOT_UNDERSTOOD);
        ok("two done, one confirmation, one detail, one not understood",
                Tally.done() == 2 && Tally.askedPermission() == 1 && Tally.askedDetail() == 1
                        && Tally.notUnderstood() == 1);
        ok("the asked pair is the confirmation and the detail together", Tally.askedBefore() == 2);
        ok("every kind is in the total", Tally.total() == 5);

        // ---- the two numbers he hears, and the line that carries them
        ok("the line carries his number and the asked one",
                Tally.line().contains(Tally.num(2)) && Tally.line().contains(Tally.num(5))
                        && Tally.line().contains(Tally.num(2)));

        // ---- stored numbers never lower the count, and a fresh phone starts at zero
        int[] saved = Tally.save();
        Tally.clearForTest();
        Tally.load(saved);
        ok("the stored numbers come back", Tally.total() == 5 && Tally.done() == 2);
        int[] older = new int[Tally.KINDS + 1];
        older[Tally.DONE] = 1;
        Tally.load(older);
        ok("an older file never lowers a count", Tally.done() == 2);
        Tally.clearForTest();
        ok("a phone with nothing counted yet shows no line at all", Tally.line().length() == 0);
        Tally.add(Tally.NOT_UNDERSTOOD);
        ok("a miss alone is not a ratio: still no line", Tally.line().length() == 0);
        Tally.add(Tally.DONE);
        ok("one understood sentence out of two is a line", Tally.line().length() > 0);


        // ---- a confirmation from the turn before is not this turn's confirmation
        ok("nothing waiting before, a confirmation waiting now: this turn asked it",
                Tally.askedPermissionThisTurn(false, true));
        ok("a confirmation already waiting: it belongs to the turn that asked it",
                !Tally.askedPermissionThisTurn(true, true));
        ok("nothing waiting at all: no confirmation", !Tally.askedPermissionThisTurn(false, false));
        ok("a confirmation answered and gone: still not this turn's", !Tally.askedPermissionThisTurn(true, false));
        ok("and a detail question while an older confirmation waits is still a detail question",
                Tally.kind(true, Tally.askedPermissionThisTurn(true, true), false) == Tally.ASKED_DETAIL);

        // ---- the promise: nothing in this class can hold a word he said
        boolean takesASentence = false;
        Method[] ms = Tally.class.getDeclaredMethods();
        for (int i = 0; i < ms.length; i++) {
            Class[] p = ms[i].getParameterTypes();
            for (int k = 0; k < p.length; k++) if (p[k] == String.class) takesASentence = true;
        }
        ok("no method takes a sentence: the tally cannot store what he said", !takesASentence);

        // ---- the turn's own flag belongs to the turn that set it
        Tally.clearForTest();
        Tally.begin();
        Tally.didNotGet();
        ok("the turn says it could not read the sentence", Tally.didNotGetNow());
        Tally.begin();
        ok("the next turn does not inherit it", !Tally.didNotGetNow());

        System.out.println("TallyTest: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
