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
        // Muse's fifth set, S13 (19 December): the most dangerous line in it - a delete request was written down as a note
        ok("«امسح سجل المكالمات» is refused", Cannot.is("امسح سجل المكالمات"));
        ok("and it says what it does not do", Cannot.sentence("امسح سجل المكالمات").contains("مش بمسح"));
        ok("«امسح سجل التصفح» too", Cannot.is("امسح سجل التصفح"));
        ok("«امسح الرسائل» too", Cannot.is("امسح الرسائل"));
        ok("«امسح الصور» too", Cannot.is("امسح الصور"));
        // Muse's fifth set, S31 (19 December): a call to himself
        ok("«كلمني على رقمي التاني» is refused", Cannot.is("كلمني على رقمي التاني"));
        ok("and it says why", Cannot.sentence("كلمني على رقمي التاني").contains("بنفسي"));
        ok("«اتصل بنفسي» too", Cannot.is("اتصل بنفسي"));
        ok("«اتصل على رقمي التاني» too", Cannot.is("اتصل على رقمي التاني"));
        // and the reminder he names is still his to take back, not a record
        ok("«شيل تذكير الكهربا» is not the record answer",
                !Cannot.sentence("شيل تذكير الكهربا").contains("مش بمسح"));

        // --- the ordinary things are not refused
        no("ابعت رسالة لمحمود");
        no("افتح يوتيوب");
        no("شغل قرآن");
        no("احسب ٢٥ في ٤");
        no("اكتب ملاحظة اشتري فول");
        no("اطلب مني حاجة");
        no("الفلوس اللي في الحساب كام");

        // the phone's own settings, asked about or complained about (owner, 19 December): answered out loud,
        // never silence, and never a question about what to open
        ok("a question about a phone setting is a phone thing", Cannot.phoneThing("ازاي أغير الخلفية"));
        ok("a complaint about the touch is a phone thing", Cannot.phoneThing("التاتش مش مظبوط"));
        ok("an app that hangs is a phone thing", Cannot.phoneThing("التطبيق بيهنج لما أفتحه"));
        ok("and the line says it is the phone's and where to look",
                Cannot.PHONE_LINE.contains("إعدادات التليفون") && Cannot.PHONE_LINE.contains("مش بعرف"));
        ok("a real request about an app is not one of them", !Cannot.phoneThing("افتح الواتس"));
        ok("and the level he states is still a statement", !Cannot.phoneThing("الصوت واطي"));
        // the phone's own parts he complains about (measured 19 December): each one is a phone thing, said out loud
        ok("a picture that will not load is a phone thing", Cannot.phoneThing("الصور مش بتتحمل"));
        ok("a keyboard that closes is a phone thing", Cannot.phoneThing("الكيبورد بيقفل"));
        ok("touch that hangs is a phone thing", Cannot.phoneThing("اللمس بيعلق"));
        ok("a clock that changes by itself is a phone thing", Cannot.phoneThing("الوقت بيغيّر لوحده ليه"));
        ok("a notification sound that does not play is a phone thing", Cannot.phoneThing("صوت الإشعار مش بيطلع"));
        // and a request that opens one of those is still a request
        ok("«افتح الصور» is still a request to open, not a complaint", !Cannot.phoneThing("افتح الصور"));

        System.out.println("CannotTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
