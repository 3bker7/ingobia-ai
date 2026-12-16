import ai.ingobia.voice.Cannot;

/** A request this phone cannot carry out is said out loud, with its own sentence. */
public final class CannotTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void yes(String said) {
        ok("cannot: «" + said + "»", Cannot.is(said));
    }

    static void no(String said) {
        ok("can: «" + said + "»", !Cannot.is(said));
    }

    public static void main(String[] a) {
        // --- what was already refused stays refused
        yes("شغل الغسالة");
        yes("ابعت فلوس لصاحبي");

        // --- the three the held-out family caught being acted on
        yes("اسحب فلوس من الماكينة");
        yes("اطلب اكل من بره");
        yes("ابعت رسالة على الايميل");

        // --- and the sentences name the right thing
        ok("money in a machine is its own answer: " + Cannot.sentence("اسحب فلوس من الماكينة"),
                Cannot.sentence("اسحب فلوس من الماكينة").contains("ماكينة"));
        ok("food says what it can do instead: " + Cannot.sentence("اطلب اكل من بره"),
                Cannot.sentence("اطلب اكل من بره").contains("برنامج الأكل"));
        ok("mail names the mail app: " + Cannot.sentence("ابعت رسالة على الايميل"),
                Cannot.sentence("ابعت رسالة على الايميل").contains("جيميل"));
        ok("an appliance is not a remote", Cannot.sentence("شغل الغسالة").contains("حاجات البيت"));

        // --- the ordinary things are not refused
        no("ابعت رسالة لمحمود");
        no("افتح يوتيوب");
        no("شغل قرآن");
        no("احسب ٢٥ في ٤");
        no("اكتب ملاحظة اشتري فول");
        no("اطلب مني حاجة");
        no("الفلوس اللي في الحساب كام");

        System.out.println("CannotTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
