/**
 * Which ear hears him, and what he is told before it does.
 *
 * <p>Ahmed's rule of 16 December: the pack is the ear, the phone's recogniser is a second option beside it, and
 * if it needs the network he hears that before he uses it.
 */
public class EarTest {
    static int pass = 0, fail = 0;
    static void ok(String what, boolean good) {
        if (good) pass++; else { fail++; System.out.println("FAIL " + what); }
    }
    public static void main(String[] a) {
        ok("a ready pack is the ear, even when the phone has one too",
                ai.ingobia.voice.Ear.LOCAL.equals(ai.ingobia.voice.Ear.pick(true, true)));
        ok("no pack and a phone recogniser means the phone hears him",
                ai.ingobia.voice.Ear.PHONE.equals(ai.ingobia.voice.Ear.pick(false, true)));
        ok("neither means nothing, and it is said rather than silent",
                ai.ingobia.voice.Ear.NONE.equals(ai.ingobia.voice.Ear.pick(false, false))
                        && ai.ingobia.voice.Ear.said(ai.ingobia.voice.Ear.NONE, false).length() > 0);

        ok("the pack says nothing, because it is the app as he knows it",
                ai.ingobia.voice.Ear.said(ai.ingobia.voice.Ear.LOCAL, false).length() == 0);
        String off = ai.ingobia.voice.Ear.said(ai.ingobia.voice.Ear.PHONE, true);
        ok("the phone's own offline recogniser is named and says it stays on the phone",
                off.indexOf("التليفون") >= 0 && off.indexOf("من غير نت") >= 0);
        String net = ai.ingobia.voice.Ear.said(ai.ingobia.voice.Ear.PHONE, false);
        ok("a recogniser that needs the network says the voice leaves the phone", net.indexOf("جوجل") >= 0
                && (net.indexOf("بيطلع") >= 0 || net.indexOf("بيخرج") >= 0));
        ok("and it is the only case that counts as leaving the phone",
                ai.ingobia.voice.Ear.leavesPhone(ai.ingobia.voice.Ear.PHONE, false)
                        && !ai.ingobia.voice.Ear.leavesPhone(ai.ingobia.voice.Ear.PHONE, true)
                        && !ai.ingobia.voice.Ear.leavesPhone(ai.ingobia.voice.Ear.LOCAL, false));
        ok("each ear has a short name for the screen",
                ai.ingobia.voice.Ear.name(ai.ingobia.voice.Ear.LOCAL).length() > 0
                        && ai.ingobia.voice.Ear.name(ai.ingobia.voice.Ear.PHONE).length() > 0);
        System.out.println("EarTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
