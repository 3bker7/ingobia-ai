import ai.ingobia.voice.RecordSay;

/**
 * The words the app says while he records a route with his own hand (main, 23 December).
 *
 * <p>A man who cannot see the screen needs a companion: every line says what just happened and what to do next, in one
 * breath, and never claims more than was recorded.
 */
public final class RecordSayTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        ok(RecordSay.oneBreath(RecordSay.START), "the start is one breath: «" + RecordSay.START + "»");
        ok(RecordSay.START.indexOf("هنسجل") >= 0 && RecordSay.START.indexOf("بإيدك") >= 0,
                "it says who moves: his hand, and the app follows");

        String s1 = RecordSay.step(1, "القصص");
        ok(s1.equals("سجلت 1: «القصص». كمّل."), "a recorded step says what was taken: «" + s1 + "»");
        ok(RecordSay.oneBreath(s1), "in one breath");
        ok(RecordSay.oneBreath(RecordSay.step(12, "الملف الشخصي")), "and so is the twelfth");

        ok(RecordSay.oneBreath(RecordSay.UNREADABLE), "an unreadable press is one breath too");
        ok(RecordSay.UNREADABLE.indexOf("كمّل") >= 0, "and it lets him carry on rather than stopping him");

        ok(RecordSay.oneBreath(RecordSay.EMPTY), "nothing pressed yet says so plainly");

        String done = RecordSay.doneAsk(4, "ستوري");
        ok(done.equals("سجلت 4 خطوات. أحفظهم باسم «ستوري»؟"), "the end asks one question: «" + done + "»");
        ok(RecordSay.oneBreath(done), "and it is one breath");
        ok(done.endsWith("؟"), "answerable with one word");

        String saved = RecordSay.saved("ستوري");
        ok(saved.indexOf("حفظت") >= 0 && saved.indexOf("هستخدم المسار ده") >= 0,
                "saved says what will happen next, and no more: «" + saved + "»");
        ok(RecordSay.oneBreath(saved), "one breath");
        // nothing claims more than was recorded: no line says the app did the movement
        ok(saved.indexOf("عملت") < 0 && RecordSay.START.indexOf("أنا هعمل") < 0,
                "no line claims the app did the movement itself");
        ok(RecordSay.oneBreath(RecordSay.NOT_SAVED), "and a refusal says what still stands");

        System.out.println("RecordSayTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
