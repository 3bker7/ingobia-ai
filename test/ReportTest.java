import ai.ingobia.voice.Report;
import ai.ingobia.voice.TreeGate;

/**
 * The diagnostics report: what it says, and the one thing it must never say — a person.
 */
public class ReportTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, Object got, Object want) {
        ok(what + " (got " + got + ", want " + want + ")", got == null ? want == null : got.equals(want));
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    static Report.Facts sample() {
        Report.Facts f = new Report.Facts();
        f.version = "5.23";
        f.versionCode = 55;
        f.skin = "ColorOS";
        f.android = "9";
        f.serviceOn = true;
        f.frontPkg = "com.whatsapp";
        f.frontState = TreeGate.WORTH_TRYING_DOUBT;
        f.frontSeen = true;
        f.namesKnown = 3;
        f.screensMapped = 12;
        f.logLines = 7;
        f.dictionary = "القاموس: 272 صف (0 مرفوض) — 6 موثّق، 24 مجتمع، 242 من ذاكرة موديل — بيفتح 0، بيساعد بس 205";
        f.attempts = "من أول مرة ٧٦٪، ومن تاني مرة ١٢٪، وبعد كده ٢٪، وساب ١٠٪ (من ٢٤١ طلب)";
        java.util.List<String> events = new java.util.ArrayList<String>();
        for (int i = 1; i <= 25; i++) events.add("CODE_" + i + " · STEP_" + i);
        // the two shapes that used to carry a person, now impossible by construction: an Arabic token is
        // refused by the record itself, and a long number is masked on the way out
        events.add("CALL · OK · 1200MS");
        events.add("RUN · WA_MESSAGE · FAIL · 01012345678");
        f.events = events;
        java.util.List<String> names = new java.util.ArrayList<String>();
        names.add("محمود");
        names.add("سارة");
        f.knownNames = names;
        return f;
    }

    public static void main(String[] a) throws Exception {
        Report.Facts f = sample();
        String r = Report.build(f);

        // ---- what it says ----
        ok("it names itself", has(r, "تقرير إنجوبيا AI"));
        ok("it carries the version and the code", has(r, "5.23") && has(r, "(55)"));
        ok("it carries the phone's skin and Android version", has(r, "ColorOS") && has(r, "أندرويد 9"));
        ok("it says whether the accessibility service is alive", has(r, "خدمة الوصول: شغالة"));
        ok("it says how readable the last screen was", has(r, "مقروءة جزئيًا"));
        ok("it does not name the app he was using", !has(r, "com.whatsapp"));
        ok("it carries the counters", has(r, "أسامي استخدمها التطبيق: ٣") && has(r, "الشاشات المتعلمة: ١٢"));
        ok("it carries the dictionary line", has(r, "القاموس: 272 صف"));
        ok("it carries the closing line about what it read", has(r, Report.CLOSING));
        // the one fact only his phone can answer: can this app's engine even load there
        ok("the report does not claim an ABI it was not given", !has(r, "الجهاز:"));
        Report.Facts withAbi = sample();
        withAbi.abi = ai.ingobia.voice.Abi.code(new String[]{"x86_64"});
        String ra = Report.build(withAbi);
        ok("and it carries the ABI when it is known", has(ra, "المحرك: x86_64"));
        Report.Facts withPhone = sample();
        withPhone.device = ai.ingobia.voice.Device.of("CPH1923", "OPPO", "OPPO", 28, "9").line();
        String rp = Report.build(withPhone);
        ok("the report names the phone", has(rp, "الجهاز: CPH1923"));
        ok("and its Android version", has(rp, "أندرويد ٩"));
        ok("the closing line is the last line", r.trim().endsWith(Report.CLOSING));

        // ---- and the one thing it must never say ----
        ok("no contact name survives", !has(r, "محمود"));
        ok("no other contact name survives", !has(r, "سارة"));
        ok("no phone number survives", !has(r, "01012345678"));
        ok("a masked number becomes a word", has(r, "رقم"));
        ok("the report has no Arabic sentence from a log line", !has(r, "الصوت سمع: اتصل"));

        // ---- exactly the last twenty lines, oldest first ----
        int numbered = 0;
        String[] rl = r.split("\n");
        boolean inLog = false;
        for (int i = 0; i < rl.length; i++) {
            if (rl[i].startsWith("آخر ") && rl[i].indexOf("سطر") > 0) { inLog = true; continue; }
            if (inLog && rl[i].startsWith(Report.CLOSING)) break;
            if (inLog && rl[i].indexOf(") ") > 0) numbered++;
        }
        eq("exactly twenty lines are numbered", numbered, 20);
        ok("the oldest line of the window is not the first line of the log", !has(r, "CODE_1 · STEP_1"));
        ok("the newest line is there", has(r, "CODE_25"));

        // ---- a quiet app reports honestly rather than looking broken ----
        Report.Facts empty = new Report.Facts();
        empty.version = "5.23";
        String r2 = Report.build(empty);
        ok("with nothing seen it says so", has(r2, "مش شفت برنامج قدامي لسه"));
        ok("with the service off it says so", has(r2, "خدمة الوصول: مقفولة"));
        ok("with no events it says so", has(r2, "مفيش سطور"));
        ok("and it still closes with the same line", r2.trim().endsWith(Report.CLOSING));

        // ---- the masker, on the shapes that carry a person ----
        eq("a name after «مع» is a count", Report.noNames("بتتكلم مع محمود — المفتاح مرفوض"),
                "بتتكلم مع اسم واحد — المفتاح مرفوض");
        java.util.List<String> two = new java.util.ArrayList<String>();
        two.add("سارة");
        two.add("محمود");
        eq("two known names are two", Report.noNames("ابعت لـ سارة و قول لمحمود", two),
                "ابعت لـ اسمين و قول");
        eq("a number is a word", Report.noNames("اتصلت بـ 01012345678 — تم"), "اتصلت بـ رقم — تم");
        eq("a line with nobody in it is untouched", Report.noNames("المسار: HOME — تم"), "المسار: HOME — تم");

        System.out.println("---- sample report: TEST DATA, NOT A RESULT. The failing line inside is a fixture. ----");
        System.out.println(r);
        System.out.println("---- end ----");
                // the report carries what a request cost him, with its denominator (Muse, 16 December)
        ok("the report says what a request cost him", has(Report.build(sample()), "من أول مرة"));
        ok("and it carries the denominator", has(Report.build(sample()), "من ٢٤١ طلب"));
System.out.println("ReportTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
