import ai.ingobia.voice.Dial;

/** Two failures that look the same to him and are not: no number, and a refused dial. */
public class DialTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    public static void main(String[] a) {
        ok("a callable contact has no reason to refuse", Dial.whyNot("محمود", "01012345678").length() == 0);
        ok("a name with no number says the name is there but the number is not",
                has(Dial.whyNot("محمود", ""), "مفيش عليه رقم"));
        ok("and it names the person", has(Dial.whyNot("محمود", null), "محمود"));
        ok("a missing contact is a different sentence", Dial.whyNot("", "01012345678").equals(Dial.NO_CONTACT));
        ok("a refused dial is not a missing number", Dial.failure(new RuntimeException("x")).equals(Dial.REFUSED));
        ok("a security refusal points at the permission", Dial.failure(new SecurityException()).equals(Dial.NO_PERMISSION));
        ok("no dialer at all is said plainly",
                Dial.failure("ActivityNotFoundException").equals(Dial.NO_DIALER));
        ok("a success names the person, never the number", Dial.done("محمود").equals("بتتكلم مع محمود"));
        ok("and a success with no name is still a sentence", Dial.done("").equals(Dial.CALLED));
        ok("the number never appears in what he hears", !has(Dial.done("محمود"), "0101"));

        System.out.println("DialTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
