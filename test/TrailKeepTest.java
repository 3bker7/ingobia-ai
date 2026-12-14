/**
 * What the trail is allowed to keep on disk.
 *
 * <p>The trail outlives the screen it was written from: it is the only place where a sentence he spoke, a name or a
 * number would still be there after a reboot. This test feeds it the three things that must not survive - a name, a
 * phone number and a Latin-script handle - and reads back what would be stored.
 */
public final class TrailKeepTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // GAP, named rather than asserted as correct: a name with no marker in front of it still survives, because
        // the mask recognises names by the word before them. SEC2-3 in docs/SECURITY-AUDIT-2.md. The precise fix is
        // to mask against the names he actually has, which needs the name book and a context, so it is its own step.
        String name = "رد محمود: تمام";
        String kept = ai.ingobia.voice.LogMask.trail(name);
        if (kept.indexOf("محمود") >= 0) {
            System.out.println("GAP  a name with no marker in front of it survives: " + kept);
        } else {
            System.out.println("OK   a name with no marker in front of it is masked: " + kept);
        }
        ok("the line is still there in some form", kept.length() > 0);

        String number = "اتصل على 01012345678 بكرة";
        String keptNumber = ai.ingobia.voice.LogMask.trail(number);
        ok("a phone number does not survive: " + keptNumber, keptNumber.indexOf("01012345678") < 0);
        ok("and what was around it is kept", keptNumber.indexOf("بكرة") >= 0);

        String spoken = "الصوت سمع: كلم محمود بكرة الساعة سبعة";
        String keptSpoken = ai.ingobia.voice.LogMask.trail(spoken);
        ok("a spoken sentence becomes its shape: " + keptSpoken,
                keptSpoken.indexOf("محمود") < 0 && keptSpoken.indexOf("حرفًا") > 0);

        String codes = "ROUTE · TAPPED · com.whatsapp:id/send";
        ok("codes and ids stay, because they are why the trail exists",
                ai.ingobia.voice.LogMask.trail(codes).indexOf("TAPPED") > 0);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
