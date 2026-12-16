import ai.ingobia.voice.PersonAsk;

/** «افتح شات محمود جوه واتساب» is a person inside an app; «المحادثات جوه واتساب» is a place. */
public final class PersonAskTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        String[] one = PersonAsk.of("شات محمود جوه واتساب");
        ok("the person and the app are read apart: " + (one == null ? "null" : one[0] + " / " + one[1]),
                one != null && one[0].equals("واتساب") && one[1].equals("محمود"));
        String[] two = PersonAsk.of("شات محمود سيد في فيسبوك لايت");
        ok("a two-word name and a two-word app", two != null && two[0].equals("فيسبوك لايت") && two[1].equals("محمود سيد"));
        String[] eng = PersonAsk.of("chat Ahmed في Instagram");
        ok("an English chat word works too", eng != null && eng[1].equals("Ahmed"));

        ok("a place is not a person", PersonAsk.of("المحادثات جوه واتساب") == null);
        ok("an app alone is not a person", PersonAsk.of("واتساب") == null);
        ok("a chat word with no app is not this shape", PersonAsk.of("شات محمود") == null);
        ok("a chat word with no name is not this shape", PersonAsk.of("شات جوه واتساب") == null);

        ok("the line names both: " + PersonAsk.line("محمود", "واتساب"),
                PersonAsk.line("محمود", "واتساب").contains("محمود") && PersonAsk.line("محمود", "واتساب").contains("واتساب"));
        ok("reaching it says so", PersonAsk.reached("محمود", "واتساب").contains("فتحت شات محمود"));
        ok("stopping says where and why: " + PersonAsk.stopped("محمود", "واتساب", "مالقيتوش"),
                PersonAsk.stopped("محمود", "واتساب", "مالقيتوش").contains("وقفت عند شات محمود")
                        && PersonAsk.stopped("محمود", "واتساب", "مالقيتوش").contains("مالقيتوش"));
        ok("a name that is not there is said with the name: " + PersonAsk.notFound("محمود", "واتساب"),
                PersonAsk.notFound("محمود", "واتساب").contains("مش لاقي") && PersonAsk.notFound("محمود", "واتساب").contains("محمود"));

        System.out.println("PersonAskTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
