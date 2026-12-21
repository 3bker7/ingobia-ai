import ai.ingobia.voice.SelfCheck;
import java.util.List;

/** «اختبر نفسك»: every line says one of three things, and the summary counts what works. */
public class SelfCheckTest {

    static int passed = 0, failed = 0;

    static void check(String what, boolean ok) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) {
        check("«اختبر نفسك» opens the screen", SelfCheck.asks("اختبر نفسك"));
        check("«اختبر التطبيق» too", SelfCheck.asks("اختبر التطبيق"));
        check("a reminder is not the self test", !SelfCheck.asks("نبهني بكرة الصبح"));
        check("contacts without permission ask for it", SelfCheck.NEEDS.equals(SelfCheck.contacts(0, false).state));
        check("an empty book says so", SelfCheck.NO.equals(SelfCheck.contacts(0, true).state));
        check("a book of names is whole", SelfCheck.OK.equals(SelfCheck.contacts(143, true).state));
        check("the count is said in his digits", SelfCheck.contacts(143, true).line.contains("١٤٣"));
        check("an emergency number is whole", SelfCheck.OK.equals(SelfCheck.emergency("EG", "123").state));
        check("no number is not a guess", SelfCheck.NEEDS.equals(SelfCheck.emergency("", "").state));
        check("no number offers the system screen", SelfCheck.emergency("", "").line.contains("شاشة الطوارئ"));
        check("the microphone without permission asks for it", SelfCheck.NEEDS.equals(SelfCheck.microphone(false).state));
        check("the microphone with permission is whole", SelfCheck.OK.equals(SelfCheck.microphone(true).state));
        check("usage access without permission asks for it", SelfCheck.NEEDS.equals(SelfCheck.usage(false).state));
        check("the android version is read", SelfCheck.OK.equals(SelfCheck.android("14").state));
        check("an unknown version is not invented", SelfCheck.NO.equals(SelfCheck.android("").state));
        check("a missing app says so", SelfCheck.NO.equals(SelfCheck.app("واتساب", false).state));
        List<SelfCheck.Row> rows = SelfCheck.all(5, true, "EG", "123", true, false, "14", "واتساب", true);
        check("six lines on the screen", rows.size() == 6);
        check("the summary counts what works", SelfCheck.summary(rows).contains("٥ من ٦"));
        check("the summary names what does not", SelfCheck.summary(rows).contains("معرفة البرامج"));
        check("every line says one of the three", everyStateIsKnown(rows));
        System.out.println("SelfCheckTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static boolean everyStateIsKnown(List<SelfCheck.Row> rows) {
        for (int i = 0; i < rows.size(); i++) {
            String s = rows.get(i).state;
            if (!SelfCheck.OK.equals(s) && !SelfCheck.NO.equals(s) && !SelfCheck.NEEDS.equals(s)) return false;
        }
        return true;
    }
}
