import ai.ingobia.voice.AppSections;
import ai.ingobia.voice.SectionPath;

import java.util.ArrayList;
import java.util.List;

/**
 * The sentence before the app moves, and the sentence when it does not arrive (main's three constraints, 23 December).
 *
 * <p>The check has to prove three things, and each one is a way this goes wrong: a line too long to say in one breath
 * does not pass; a failure that offers him nothing to do does not pass; and a row that failed is recorded rather than
 * removed, because a wrong row that is deleted is a wrong row we forget we had.
 */
public final class SectionPathTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    private static List<String> labels(String... l) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < l.length; i++) out.add(l[i]);
        return out;
    }

    public static void main(String[] a) throws Exception {
        // 1. ONE BREATH, AND THE QUESTION IS ANSWERABLE WITH ONE WORD
        String line = SectionPath.ask("الانستجرام", "ستوري", "عمر");
        ok(line.equals("هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟"), "the line is the one main wrote: «" + line + "»");
        ok(SectionPath.oneBreath(line), "and it is one breath");
        ok(SectionPath.oneBreath(SectionPath.ask("الانستجرام", "الملف الشخصي", "عمر")), "a longer place is still one breath");
        ok(!SectionPath.oneBreath("هفتح الانستجرام وأدور على ستوري عمر وبعدين أشوف القصص اللي فوق وأفتح أول واحدة منها "
                + "وبعدين أختار الستوري وأفتحها. أفتح؟"), "a line that runs on does not pass");
        ok(!SectionPath.oneBreath("هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟ تحب أفتح حاجة تانية؟"),
                "two questions do not pass");
        ok(!SectionPath.oneBreath("هفتح الانستجرام، وأدور على ستوري عمر."), "a line with no question does not pass");

        // 2. A FAILURE IS NOT A DEAD END
        AppSections m = AppSections.shipped();
        AppSections.Row wa = m.row("com.whatsapp", "status");
        String missed = SectionPath.missed("واتساب", wa, labels("Chats", "Calls", "Settings"));
        ok(missed.indexOf("مش لاقي") >= 0 && missed.indexOf("الحالات") >= 0, "a failure says what it could not find");
        ok(missed.indexOf("اللي لاقيته") >= 0 && missed.indexOf("Chats") >= 0, "and what it found instead");
        ok(SectionPath.offersSomething(missed), "and it offers him something to do: «" + missed + "»");
        ok(SectionPath.oneBreath(missed), "and it is still one breath with one question");
        ok(!SectionPath.offersSomething("مش لاقي «الحالات» في واتساب، اللي لاقيته «Chats»."),
                "a failure with no offer does not pass");

        // 3. A FAILED ROW IS RECORDED, NOT REMOVED
        SectionPath.clearFails();
        SectionPath.failed("com.whatsapp", "الحالات");
        SectionPath.failed("com.whatsapp", "الحالات");
        ok(SectionPath.failures("com.whatsapp", "الحالات") == 2, "the failure is counted");
        ok(SectionPath.failedRows().size() == 1, "one row is recorded, not two");
        ok(m.row("com.whatsapp", "status") != null, "and the row is still in the table after failing");
        ok(SectionPath.failures("com.instagram", "ستوري") == 0, "another app's row is not affected");

        System.out.println("SectionPathTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
