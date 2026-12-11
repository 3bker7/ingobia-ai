import ai.ingobia.voice.Command;
import ai.ingobia.voice.Notice;

/** The centre notice: the three states, their wording, and how long a finished line stays. */
public class NoticeTest {

    static int pass = 0, fail = 0;

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Command cmd(int type, String target) {
        Command c = new Command();
        c.type = type;
        c.target = target;
        return c;
    }

    public static void main(String[] a) {
        // ---- the wording of «جاري تنفيذ» ----
        eq("call", Notice.runningLine(cmd(Command.CALL, "محمود")), "جاري تنفيذ: اتصال بـمحمود");
        eq("dial", Notice.runningLine(cmd(Command.DIAL, "01012345678")), "جاري تنفيذ: اتصال بـ01012345678");
        eq("open", Notice.runningLine(cmd(Command.OPEN_APP, "الواتساب")), "جاري تنفيذ: فتح الواتساب");
        eq("status", Notice.runningLine(cmd(Command.WA_STATUS, "")), "جاري تنفيذ: نشر حالة واتساب");
        eq("message", Notice.runningLine(cmd(Command.WA_MESSAGE, "سارة")), "جاري تنفيذ: رسالة واتساب لـسارة");
        eq("lastcall", Notice.runningLine(cmd(Command.LAST_CALL, "")), "جاري تنفيذ: آخر مكالمة");
        eq("search", Notice.runningLine(cmd(Command.SEARCH_IN, "جوجل")), "جاري تنفيذ: بحث في جوجل");
        eq("unknown", Notice.runningLine(cmd(Command.UNKNOWN, "")), "جاري تنفيذ");
        eq("null command", Notice.runningLine(null), "جاري تنفيذ");
        eq("call with no name", Notice.runningLine(cmd(Command.CALL, "  ")), "جاري تنفيذ: اتصال");
        eq("plan line", Notice.oneLine("فتح الواتساب"), "فتح الواتساب");

        // ---- waiting and the two endings ----
        eq("waiting", Notice.WAITING, "مستني تأكيدك");
        eq("empty result", Notice.resultLine(""), "تم");
        eq("empty failure", Notice.failLine(null), "مقدرتش أكمّل");
        eq("named failure kept", Notice.failLine("مقدرتش أظبط المنبه — SocketTimeoutException"),
                "مقدرتش أظبط المنبه — SocketTimeoutException");

        // ---- one line, short enough to read ----
        eq("newlines", Notice.oneLine("سطر\nتاني\r\nتالت"), "سطر تاني تالت");
        eq("double spaces", Notice.oneLine("كلمتان    ورا بعض"), "كلمتان ورا بعض");
        String longText = new String(new char[200]).replace('\0', 'ط');
        ok("long text capped", Notice.oneLine(longText).length() <= Notice.MAX);
        ok("long text says it was cut", Notice.oneLine(longText).endsWith("…"));

        // ---- the screen hook: one line replaced in place, finished lines clear themselves ----
        final String[] got = new String[1];
        final long[] hide = new long[1];
        final int[] calls = new int[1];
        Notice.Screen screen = new Notice.Screen() {
            public void notice(String text, long hideAfterMs) {
                calls[0]++;
                got[0] = text;
                hide[0] = hideAfterMs;
            }
        };
        Notice.attach(screen);
        ok("attached", Notice.attached());
        Notice.running(cmd(Command.OPEN_APP, "الواتساب"));
        eq("screen got the running line", got[0], "جاري تنفيذ: فتح الواتساب");
        ok("a running line does not clear itself", hide[0] == 0L);
        Notice.waiting();
        eq("screen got waiting", got[0], "مستني تأكيدك");
        Notice.result("المنبه اتظبط على ١٢/١٢ الساعة ٧:٠٠ ص");
        eq("screen got the result in the same place", got[0], "المنبه اتظبط على ١٢/١٢ الساعة ٧:٠٠ ص");
        ok("a result clears itself", hide[0] == Notice.RESULT_MS);
        Notice.failed("مقدرتش أظبط المنبه — SocketTimeoutException");
        ok("a failure clears itself", hide[0] == Notice.FAIL_MS);
        ok("a failure stays longer than a result", Notice.FAIL_MS > Notice.RESULT_MS);
        Notice.clear();
        eq("clear empties the line", got[0], "");
        int before = calls[0];
        Notice.detach(screen);
        ok("detached", !Notice.attached());
        Notice.result("مفيش شاشة تسمعني");
        ok("nothing is sent when no screen is attached", calls[0] == before);

        System.out.println("NoticeTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
