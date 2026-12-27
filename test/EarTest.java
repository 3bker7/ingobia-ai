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
        // main, 27 December: a phone with no pack must not quietly open Google's ear. Ahmed pressed the mic and
        // Google asked him to download its Arabic pack from a screen that was supposed to be this app.
        String miss = ai.ingobia.voice.Ear.plan("vosk", false, false, true);
        ok("no pack and no choice of Google means the pack is missing, not Google",
                ai.ingobia.voice.Ear.MISSING.equals(miss));
        ok("and the screen says the pack is missing and where to fetch it",
                ai.ingobia.voice.Ear.screen(miss).indexOf("حزمة العربي مش موجودة") >= 0
                        && ai.ingobia.voice.Ear.screen(miss).indexOf("نزّلها") >= 0);
        ok("Google is used only when he chose Google himself",
                ai.ingobia.voice.Ear.GOOGLE.equals(ai.ingobia.voice.Ear.plan("google", false, false, true)));
        ok("and when he chose Google it says Google needs its own Arabic pack from the phone's settings",
                ai.ingobia.voice.Ear.screen(ai.ingobia.voice.Ear.GOOGLE).indexOf("إعدادات أندرويد") >= 0);
        ok("a chosen Google with no recogniser on the phone says so instead of silence",
                ai.ingobia.voice.Ear.GOOGLE_OFF.equals(ai.ingobia.voice.Ear.plan("google", false, false, false))
                        && ai.ingobia.voice.Ear.screen(ai.ingobia.voice.Ear.GOOGLE_OFF).length() > 0);
        ok("the ready pack still wins, whatever he chose",
                ai.ingobia.voice.Ear.LOCAL.equals(ai.ingobia.voice.Ear.plan("vosk", true, false, true)));
        ok("a missing pack is never reported as a working ear",
                !ai.ingobia.voice.Ear.LOCAL.equals(miss) && !ai.ingobia.voice.Ear.GOOGLE.equals(miss));
        // main, 27 December: two modes he can name, and a line that says which one is running and what is missing.
        ok("the two modes are named in his words, not the code's",
                ai.ingobia.voice.Ear.MODE_PACK.indexOf("من غير نت") >= 0
                        && ai.ingobia.voice.Ear.MODE_PHONE.indexOf("من غير تحميل") >= 0);
        ok("a ready pack says the offline mode is running",
                ai.ingobia.voice.Ear.modeLine("vosk", true, true).indexOf("من غير نت") >= 0);
        ok("the phone mode says it needs the internet and that the voice leaves the phone",
                ai.ingobia.voice.Ear.modeLine("google", false, true).indexOf("محتاج نت") >= 0);
        ok("no pack and no phone recogniser says both are missing and where to fetch the pack",
                ai.ingobia.voice.Ear.modeLine("vosk", false, false).indexOf("نزّل حزمة العربي") >= 0);
        ok("no pack but a phone recogniser offers both ways instead of choosing for him",
                ai.ingobia.voice.Ear.modeLine("vosk", false, true).indexOf("من غير تحميل") >= 0);
        ok("the pack mode has ONE name: the settings row is the constant itself",
                ai.ingobia.voice.AiSettingsPlan.engineWords("vosk").equals(ai.ingobia.voice.Ear.MODE_PACK));
        ok("the settings row reads the same words the modes use",
                ai.ingobia.voice.AiSettingsPlan.engineWords("vosk").equals(ai.ingobia.voice.Ear.MODE_PACK)
                        && ai.ingobia.voice.AiSettingsPlan.engineWords("google").equals(ai.ingobia.voice.Ear.MODE_PHONE));
        System.out.println("EarTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
