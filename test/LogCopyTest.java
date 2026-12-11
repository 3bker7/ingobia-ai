import ai.ingobia.voice.LogBook;
import ai.ingobia.voice.LogCopy;

/** The two copies out of the log: the safe one carries no dictated words, the full one says it does. */
public class LogCopyTest {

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

    public static void main(String[] a) {
        String log = "الصوت سمع: اتصل على محمود · CALL\n"
                + "كتبت: ابعت لسارة رسالة\n"
                + "الصوت: النتيجة بعد 640 مللي — بتتكلم مع محمود\n"
                + "المفتاح: شغال";

        // ---- the safe copy: the shape of every command, none of his words ----
        String safe = LogCopy.safe(log);
        ok("safe copy drops the sentence he spoke", !safe.contains("اتصل على محمود · CALL"));
        ok("safe copy drops the sentence he typed", !safe.contains("ابعت لسارة"));
        ok("safe copy keeps the heard line", safe.contains("الصوت سمع: 14 حرفًا → CALL"));
        // the known limit, asserted so it cannot change by accident: a result line repeats the name it
        // acted on, and it is kept whole because that line is where a failure names itself
        ok("a result line still carries the name it acted on", safe.contains("بتتكلم مع محمود"));
        ok("safe copy keeps the typed line", safe.contains("كتبت: "));
        ok("safe copy keeps other lines untouched", safe.contains("المفتاح: شغال"));
        eq("safe copy keeps the same number of lines", "" + safe.split("\n", -1).length,
                "" + log.split("\n", -1).length);

        // ---- the full copy: what he said, and the button says so ----
        eq("full copy is the log itself", LogCopy.full(log), log);
        ok("full copy keeps his sentence", LogCopy.full(log).contains("اتصل على محمود"));
        eq("full copy of nothing is empty, not null", LogCopy.full(null), "");

        // ---- the words that keep the two apart ----
        ok("the two labels differ", !LogCopy.SAFE_LABEL.equals(LogCopy.FULL_LABEL));
        ok("the full label says it is full", LogCopy.FULL_LABEL.contains("كامل"));
        ok("the warning names his own words", LogCopy.FULL_WARNING.contains("كلامك"));
        ok("the warning is one line", LogCopy.FULL_WARNING.indexOf('\n') < 0);
        ok("the safe confirmation says no words left", LogCopy.SAFE_DONE.contains("من غير كلامك"));

        // ---- the buffer behind both ----
        LogBook.clear();
        eq("empty book", LogBook.text(), "");
        LogBook.add("أول");
        LogBook.add("تاني");
        eq("newest line first", LogBook.text(), "تاني\nأول");
        LogBook.seed("من الديسك");
        eq("seeding does not overwrite live lines", LogBook.text(), "تاني\nأول");
        LogBook.clear();
        LogBook.seed("من الديسك");
        eq("seeding fills an empty book", LogBook.text(), "من الديسك");
        LogBook.clear();
        LogBook.add("  \n ");
        eq("blank lines are not kept", LogBook.text(), "");
        for (int i = 0; i < LogBook.MAX_LINES + 40; i++) LogBook.add("سطر " + i);
        eq("the book stops at its cap", "" + LogBook.size(), "" + LogBook.MAX_LINES);
        ok("the cap keeps the newest", LogBook.text().startsWith("سطر " + (LogBook.MAX_LINES + 39)));
        LogBook.clear();

        System.out.println("LogCopyTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
