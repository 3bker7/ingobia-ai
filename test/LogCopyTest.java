import ai.ingobia.voice.LogBook;
import ai.ingobia.voice.LogCopy;
import java.io.File;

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


    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static String read(File r, String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(new File(r, path).toPath()),
                    java.nio.charset.Charset.forName("UTF-8"));
        } catch (Exception e) {
            System.out.println("could not read " + path + ": " + e);
            return "";
        }
    }

    static boolean has(File r, String path, String needle) { return read(r, path).indexOf(needle) >= 0; }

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
        // the name goes, the reason stays
        ok("a result line loses the name", !safe.contains("محمود"));
        ok("a result line keeps its shape", safe.contains("بتتكلم مع …"));

        // the screen on his own phone keeps the name: it is the copy that goes out that must not
        ok("the screen log keeps the name", ai.ingobia.voice.LogMask.maskBodies(
                "الصوت: النتيجة بعد 640 مللي — بتتكلم مع محمود").contains("محمود"));

        // ---- the person's name out of a result line, the reason kept ----
        eq("call result", ai.ingobia.voice.LogMask.maskNames("الصوت: النتيجة بعد 640 مللي — بتتكلم مع محمود"),
                "الصوت: النتيجة بعد 640 مللي — بتتكلم مع …");
        eq("send failure keeps its reason",
                ai.ingobia.voice.LogMask.maskNames("مقدرتش أبعت لـسارة — المفتاح مرفوض"),
                "مقدرتش أبعت لـ… — المفتاح مرفوض");
        eq("two-word name", ai.ingobia.voice.LogMask.maskNames("رسالة اتبعتت لـمحمود عبد الله"),
                "رسالة اتبعتت لـ…");
        eq("a reason with no name is untouched",
                ai.ingobia.voice.LogMask.maskNames("مقدرتش أظبط المنبه — SocketTimeoutException"),
                "مقدرتش أظبط المنبه — SocketTimeoutException");
        eq("a latin word after «مع» is not a name",
                ai.ingobia.voice.LogMask.maskNames("شغال مع موديل groq"),
                "شغال مع موديل groq");
        eq("a number is not a name",
                ai.ingobia.voice.LogMask.maskNames("اتصل على 01012345678"),
                "اتصل على 01012345678");
        eq("a step line is untouched",
                ai.ingobia.voice.LogMask.maskNames("وقفت عند الخطوة 1 من 2: فتح واتساب — مش لاقي البرنامج"),
                "وقفت عند الخطوة 1 من 2: فتح واتساب — مش لاقي البرنامج");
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

        // --- item 13 (19 December): «اللوج» is a word from a workshop, not from his kitchen
        ok("the page is called what happened, not the log", LogCopy.TITLE.indexOf("اللوج") < 0);
        ok("and the button says it in two words", LogCopy.CHIP.indexOf("اللوج") < 0 && LogCopy.CHIP.length() > 3);
        ok("the copy buttons say it too", LogCopy.SAFE_LABEL.indexOf("اللوج") < 0 && LogCopy.FULL_LABEL.indexOf("اللوج") < 0);

        File r = root();
        String[] screens = {"src/ai/ingobia/voice/LogPage.java", "src/ai/ingobia/voice/MainActivity.java",
                "src/ai/ingobia/voice/EnterScreen.java", "src/ai/ingobia/voice/VoiceEngine.java"};
        for (int i = 0; i < screens.length; i++) {
            String src = read(r, screens[i]);
            ok("no «اللوج» left in the words of " + screens[i], src.indexOf("\"اللوج\"") < 0);
        }
        ok("the page title comes from here", has(r, "src/ai/ingobia/voice/LogPage.java", "LogCopy.TITLE"));
        ok("and the button too", has(r, "src/ai/ingobia/voice/MainActivity.java", "LogCopy.CHIP"));

        // --- item 18 (19 December): the page is Arabic and simple, not the developer's log
        ok("the page says what it shows", LogCopy.SUB.indexOf("كلامك") >= 0);
        ok("and says when there is nothing", LogCopy.EMPTY.length() > 3);
        ok("the sub line has no Latin", !LogCopy.SUB.matches(".*[A-Za-z].*"));
        String trail = "12/12 16:05 · سمعت: افتح يوتيوب\n12/12 16:06 · فتحت يوتيوب\n12/12 16:07 · engine=vosk ok";
        String shown = LogCopy.readable(trail, 5);
        ok("the newest line comes first", shown.startsWith("12/12 16:07 · engine") ? false : shown.startsWith("12/12 16:06"));
        ok("a line with Latin in it is left out: " + shown, shown.indexOf("engine") < 0);
        ok("his own lines are kept", shown.indexOf("فتحت يوتيوب") >= 0);
        ok("and it keeps no more than he asked for", LogCopy.readable(trail, 1).split("\n").length == 1);
        ok("nothing to show says so", LogCopy.readable("", 5).length() == 0);

        String page = read(r, "src/ai/ingobia/voice/LogPage.java");
        ok("the page has no monospace", page.indexOf("MONOSPACE") < 0);
        ok("and no word for the developer", page.indexOf("مطوّر") < 0);
        ok("and no privacy statement", page.indexOf("خصوصية") < 0);
        ok("and it draws its lines from this class", page.indexOf("LogCopy.readable") >= 0);
        ok("and nothing on it is under 18sp", page.indexOf("setTextSize(11") < 0 && page.indexOf("setTextSize(13") < 0);

        System.out.println("LogCopyTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
