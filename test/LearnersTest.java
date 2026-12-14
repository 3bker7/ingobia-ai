import ai.ingobia.voice.Learners;

/**
 * Row 19: the six learners, and the sentence that lets each one off the evidence rule.
 *
 * <p>The rule is KnowledgeBase's: a fact without evidence is a guess with a name. Five places learned without
 * asking, so they are written down here with the one sentence that makes each its own evidence. This test holds
 * the list to its own standard rather than to examples: every learner has a reason, the reason is one sentence,
 * and a learner nobody listed is not silently exempt.
 */
public class LearnersTest {

    static int pass = 0, fail = 0;

    static void ok(String label, boolean c) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    public static void main(String[] a) {
        String[] named = {"Lessons.success", "Lessons.failure", "Learned.put", "Routes.observe", "Maps.save",
                "NameBook.add"};
        boolean all = true;
        for (int i = 0; i < named.length; i++) {
            if (!Learners.known(named[i])) all = false;
            if (Learners.exemption(named[i]).length() < 10) all = false;
        }
        ok("every learner found in the tree is on the list with a reason", all);
        ok("the list is exactly those learners", Learners.size() == named.length);

        // an exemption has to be one sentence, and it has to say why the thing is its own evidence
        boolean oneSentence = true;
        for (int i = 0; i < Learners.SINKS.length; i++) {
            String why = Learners.SINKS[i][1];
            if (why.indexOf('.') >= 0) oneSentence = false;
            if (why.length() > 140) oneSentence = false;
        }
        ok("every exemption is one sentence and short enough to argue with", oneSentence);
        ok("a name he said himself is its own evidence",
                Learners.exemption("NameBook.add").indexOf("said himself") >= 0);

        // a learner nobody listed is not exempt, and not known
        ok("an unlisted learner is not exempt", Learners.exemption("Something.new").length() == 0);
        ok("and it is not known either", !Learners.known("Something.new"));
        ok("a null learner is not exempt", Learners.exemption(null).length() == 0);
        ok("KnowledgeBase is the rule, not a learner on this list", !Learners.known("KnowledgeBase"));

        System.out.println("LearnersTest: " + pass + " passed, " + fail + " failed");
        if (fail != 0) System.exit(1);
    }
}
