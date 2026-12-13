import ai.ingobia.voice.ReadScreen;
import ai.ingobia.voice.Records;
import ai.ingobia.voice.Screen;
import ai.ingobia.voice.ScreenText;

import java.util.ArrayList;
import java.util.List;

/**
 * The first rung of the bill ladder: words already on the screen, read in the order a person reads them, and
 * nothing turned into a record until he presses.
 *
 * The path is the real one: a screen as the accessibility walk produces it -> ScreenText -> BillText -> a plan.
 * No phone and no engine, which is exactly why this rung is the one built first.
 */
public class ScreenTextTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String read(String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    static Screen.Node n(String text, int left, int top, int right, int bottom) {
        return new Screen.Node("", text, "", "android.widget.TextView", left, top, right, bottom,
                false, false, true, true, false);
    }

    static Screen.Node secret(String text, int left, int top, int right, int bottom) {
        return new Screen.Node("", text, "", "android.widget.EditText", left, top, right, bottom,
                false, true, true, true, true);
    }

    public static void main(String[] args) {
        long now = 1765584000000L;

        // --- a bill as it appears in another app: title, total, a date line, and a password field
        List<Screen.Node> nodes = new ArrayList<Screen.Node>();
        nodes.add(n("فاتورة كهربا", 40, 900, 700, 940));
        nodes.add(n("الإجمالي", 40, 980, 300, 1020));
        nodes.add(n("240.50", 340, 980, 700, 1020));
        nodes.add(n("قبل 25/12/2026", 40, 1060, 700, 1100));
        nodes.add(n("240.50", 340, 980, 700, 1020));            // the same cell, read twice
        nodes.add(secret("1234", 40, 1140, 700, 1180));          // never read
        Screen bill = Screen.of("com.example.bill", 1080, 1920, now, nodes, true);

        String text = ScreenText.of(bill);
        ok("the total comes after its label", text.indexOf("الإجمالي") < text.indexOf("240.50"));
        ok("the date line is in the text", text.contains("قبل 25/12/2026"));
        ok("a repeated line appears once", text.split("240.50", -1).length - 1 == 1);
        ok("a password field is never read", !text.contains("1234"));
        ok("enough to work with", ScreenText.enough(text));

        // --- the real path: that text becomes a plan with the amount from the screen, not invented
        ReadScreen.Result r = ReadScreen.read(bill, now);
        ok("a plan came out of the screen", r.ok());
        ok("the amount is the one on the screen", r.ok() && r.plan.lines.get(0).piastres == 24050);
        ok("the date line did not become the amount", r.ok() && r.plan.lines.get(0).piastres != 2512);
        ok("what was read is kept for him to see", r.text.contains("الإجمالي"));
        ok("the preview shows the label before the number",
                ReadScreen.preview(r.text, 3, 20).indexOf("الإجمالي") < ReadScreen.preview(r.text, 3, 20).indexOf("240.50"));

        // --- a screen with words but no amount: he hears why, and nothing is invented
        List<Screen.Node> noMoney = new ArrayList<Screen.Node>();
        noMoney.add(n("أهلا بيك", 40, 100, 700, 140));
        noMoney.add(n("اختار من القايمة", 40, 200, 700, 240));
        ReadScreen.Result empty = ReadScreen.read(Screen.of("com.example", 1080, 1920, now, noMoney, true), now);
        ok("no amount means no plan", !empty.ok());
        ok("and it says so in one sentence", ReadScreen.NO_AMOUNT.equals(empty.reason));
        ok("it still shows what it read", empty.text.contains("أهلا بيك"));

        // --- an empty screen says it plainly
        ReadScreen.Result blank = ReadScreen.read(Screen.empty("com.example", now), now);
        ok("an empty screen has nothing to read", !blank.ok() && ReadScreen.NOTHING.equals(blank.reason));
        ok("a hidden node is not read",
                !ScreenText.of(Screen.of("p", 1, 1, now, java.util.Arrays.asList(
                        new Screen.Node("", "مخفي", "", "t", 0, 0, 10, 10, false, false, true, false, false)), true))
                        .contains("مخفي"));

        // --- he asks for it, in his words
        ok("he can ask for the screen to be read", ScreenText.asks("اقرا اللي على الشاشة"));
        ok("and in the short form", ScreenText.asks("اقرا الشاشة"));
        ok("a bill phrase counts", ScreenText.asks("اقرا الفاتورة"));
        ok("a money sentence is not a screen read", !ScreenText.asks("دفعت 20 مواصلات"));
        ok("an empty sentence is not one", !ScreenText.asks(""));

        // --- the wiring, checked against the files that ship: it runs only when he asks, and it shows what it
        // --- read before anything is saved
        String listen = read("src/ai/ingobia/voice/ListeningService.java");
        String confirm = read("src/ai/ingobia/voice/ConfirmRecords.java");
        ok("the voice path asks first, and only then reads", listen.contains("ScreenText.asks(heardText)"));
        ok("it reads the screen he is looking at", listen.contains("Live.read(svc"));
        ok("it opens the same confirmation screen as a spoken sentence",
                listen.contains("ConfirmRecords.intent(this, rr.plan"));
        ok("it passes what it read to that screen", listen.contains("ConfirmRecords.EXTRA_READ"));
        ok("the confirmation screen shows what was read", confirm.contains("EXTRA_READ")
                && confirm.contains("اللي قريته من "));
        ok("and it names the rung that read it", confirm.contains("EXTRA_ROUTE")
                && confirm.contains("getStringExtra(EXTRA_ROUTE)"));
        ok("the screen read happens before any money sentence is parsed",
                listen.indexOf("ScreenText.asks(heardText)") < listen.indexOf("Records.reads(heardText)"));
        ok("nothing is saved by the reading itself", !listen.contains("RecordStore.append"));        ok("the notification has a button for it", listen.contains("اقرا الشاشة")
                && listen.contains("ACTION_READ"));
        ok("the button and the phrase land in the same place",
                listen.contains("readScreenAndConfirm()"));
        ok("the button reads before any screen of ours opens", listen.contains("ACTION_READ.equals(intent.getAction())"));
        ok("the reading opens the confirmation screen, never a save", listen.contains("ConfirmRecords.intent(this, rr.plan"));


        System.out.println("ScreenTextTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
