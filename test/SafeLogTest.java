import ai.ingobia.voice.SafeLog;

/**
 * What the machine record is allowed to keep.
 *
 * <p>The record leaves the phone: it is printed to logcat when a device job asks for it. The character rule it used
 * to rely on refused Arabic, so a name written in Latin letters, a phone number and a handle all went in untouched -
 * an outside review found it (SEC2-6 in docs/SECURITY-AUDIT-2.md). This test feeds exactly those three and checks
 * that each one is replaced, and that the things the record exists for still come through.
 */
public final class SafeLogTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
        fail++;
        // the buffer is capped, so its size stops growing: a turn's own share must come from a counter that does not
        // (slice 51023655523: rows kept 6, 3, then 1 code because the count had stopped - 22 December)
        long t0 = ai.ingobia.voice.SafeLog.total();
        for (int i = 0; i < ai.ingobia.voice.SafeLog.MAX + 10; i++) ai.ingobia.voice.SafeLog.add("STAGE", "WOKE");
        ok("the total keeps counting after the buffer is full",
                ai.ingobia.voice.SafeLog.total() - t0 == ai.ingobia.voice.SafeLog.MAX + 10);
        ok("and the buffer itself is still capped",
                ai.ingobia.voice.SafeLog.count() == ai.ingobia.voice.SafeLog.MAX);

        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("a Latin name is not kept", ai.ingobia.voice.SafeLog.fact("Mona").equals(ai.ingobia.voice.SafeLog.DROPPED));
        ok("a phone number is not kept",
                ai.ingobia.voice.SafeLog.fact("01012345678").equals(ai.ingobia.voice.SafeLog.DROPPED));
        ok("a handle is not kept",
                ai.ingobia.voice.SafeLog.fact("mona_hassan").equals(ai.ingobia.voice.SafeLog.DROPPED));
        ok("Arabic is still refused outright",
                ai.ingobia.voice.SafeLog.fact("محمود").equals(ai.ingobia.voice.SafeLog.DROPPED));

        ok("a code comes through", ai.ingobia.voice.SafeLog.fact("WA_MESSAGE").equals("WA_MESSAGE"));
        // a view id keeps its colon form; the slash form never passed the character rule and still does not, which is
        // the same fail-closed choice the class already made
        ok("a view id comes through",
                ai.ingobia.voice.SafeLog.fact("com.whatsapp:id").equals("com.whatsapp:id"));
        ok("and the slash form is still refused outright",
                ai.ingobia.voice.SafeLog.fact("com.whatsapp:id/send").equals(ai.ingobia.voice.SafeLog.DROPPED));
        ok("a package comes through",
                ai.ingobia.voice.SafeLog.fact("ai.ingobia.voice").equals("ai.ingobia.voice"));
        ok("a small count comes through", ai.ingobia.voice.SafeLog.fact("12").equals("12"));

        SafeLog.clear();
        SafeLog.add("CALL", "Mona", "01012345678", "TAPPED");
        String line = SafeLog.lines(1).get(0);
        ok("the whole entry keeps the code and drops the person: " + line,
                line.startsWith("CALL") && line.indexOf("Mona") < 0 && line.indexOf("01012345678") < 0
                        && line.indexOf("TAPPED") > 0);
        SafeLog.clear();

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
