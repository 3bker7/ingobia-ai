import ai.ingobia.voice.UxLog;

/**
 * The exported line: the approved consent and field list verbatim, a header that explains the file, masking
 * before writing, and a field dropped rather than exported when it cannot be masked with confidence.
 */
public class UxLogTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // the approved wording, verbatim
        ok("the consent says the file stays on the phone",
                UxLog.CONSENT.indexOf("الملف بيفضل على تليفونك ومايتبعتش لحد لوحده") >= 0);
        ok("the consent says he can stop it at any moment",
                UxLog.CONSENT.indexOf("تقدر تقفل التسجيل من هنا في أي لحظة") >= 0);
        ok("the field list is ten fields", UxLog.FIELDS.length == 10);
        ok("the field list names the repeat signal", UxLog.FIELDS[9].indexOf("عشر ثواني") >= 0);

        // the header explains the file to whoever finds it
        String h = UxLog.header("5.40", "model_reg", "lex-12");
        ok("the header says what it is", h.indexOf("user-experience log") >= 0);
        ok("the header says what is not in it", h.indexOf("not in it") >= 0 && h.indexOf("names") >= 0);
        ok("the header carries the versions", h.indexOf("5.40") >= 0 && h.indexOf("model_reg") >= 0
                && h.indexOf("lex-12") >= 0);

        // a line with a name in it is masked, and the name does not survive
        String l = UxLog.line("vosk", "model", "CALL", null, "CALL", 0.92, "OTHER", 0.02,
                false, "", "SENT", 340, "cool", "5.40/model_reg", true);
        ok("the line is one JSON object", l.startsWith("{") && l.endsWith("}"));
        ok("the label is there", l.indexOf("CALL") >= 0);
        ok("the outcome is there", l.indexOf("SENT") >= 0);
        ok("said_again is there", l.indexOf("\"said_again\":true") >= 0);

        // a value that cannot be masked with confidence is dropped and named
        String bad = UxLog.line("vosk", "model", "اتصل على 01012345678", new String[]{"محمود"}, "CALL", 0.9, "", 0.0,
                true, "", "مفيش مكالمة", 10, "cool", "v", false);
        ok("the number is replaced", bad.indexOf("01012345678") < 0 && bad.indexOf("[رقم]") >= 0);
        ok("the sentence itself is kept", bad.indexOf("اتصل على") >= 0);
        ok("the utterance is not dropped", bad.indexOf("\"dropped\":[\"intent\"]") < 0);

        String u = UxLog.maskUtterance("ابعت رسالة لمحمود بكرة الساعة 730", new String[]{"محمود"});
        ok("a name becomes a placeholder and the shape stays", u.indexOf("[اسم]") >= 0 && u.indexOf("ابعت رسالة") >= 0 && u.indexOf("بكرة") >= 0);
        ok("the name itself is gone", u.indexOf("محمود") < 0);
        ok("a digit run becomes a placeholder", u.indexOf("[رقم]") >= 0);

        String dev = UxLog.deviceFacts("9", 28, "OPPO", "A1k", false);
        ok("the device line names the Android version and API level", dev.indexOf("Android 9") >= 0
                && dev.indexOf("API 28") >= 0);
        ok("the device line names the maker and the model", dev.indexOf("OPPO") >= 0 && dev.indexOf("A1k") >= 0);
        ok("the device line says whether takeScreenshot exists", dev.indexOf("takeScreenshot: no") >= 0);
        String hd = UxLog.header("5.40", "model_reg", "lex-12", dev);
        ok("the header carries the device line", hd.indexOf("OPPO A1k") >= 0);

        System.out.println("UxLogTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
