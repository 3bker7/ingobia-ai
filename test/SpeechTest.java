import ai.ingobia.voice.Speech;

/** Whether this phone can hear Arabic offline, said plainly, with «مش متأكد» where the phone will not say. */
public class SpeechTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    public static void main(String[] a) {
        Speech.State pack = Speech.of(true, 28);
        ok("the app's own pack means offline", pack.offline());
        ok("and it says so", has(pack.sentence, "من غير نت"));
        ok("with a code for the report", pack.code.equals("PACK_APP"));

        Speech.State device = Speech.of(false, 34);
        ok("a phone that reports its own recogniser is not called offline by this app", !device.offline());
        ok("because the app never calls it: the code says the pack is what is missing",
                device.code.equals("PACK_MISSING"));

        Speech.State old = Speech.of(false, 28);
        ok("an old phone is not claimed to be either", old.kind == Speech.PACK_UNKNOWN);
        ok("and it says the honest thing", has(old.sentence, "مش متأكد") || has(old.sentence, "أقدم"));
        ok("its mode is unknown, not online", old.mode.equals(Speech.MODE_UNKNOWN));

        Speech.State missing = Speech.of(false, 34);
        ok("a new phone that says no is a real no", missing.kind == Speech.PACK_MISSING);
        ok("and it says what that means for him", has(missing.sentence, "محتاج نت"));
        ok("the mode is online, and it is stated", missing.mode.equals(Speech.MODE_ONLINE));

        ok("a pack that is there needs no path", Speech.installPath(true).length() == 0);
        ok("a missing pack points at the one real path", has(Speech.installPath(false), "نزّل حزمة العربي"));
        ok("and never at a settings screen it cannot promise", !has(Speech.installPath(false), "الإعدادات ›"));

        ok("the mode line carries both words and the code", has(Speech.modeLine(missing), "PACK_MISSING"));

        System.out.println("SpeechTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
