import ai.ingobia.voice.Explore;

import java.util.ArrayList;
import java.util.List;

/** The bounds of the auto-explorer: the vocabulary, the refusals, the budget, and no way to type or send. */
public class ExploreTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    static List<Explore.Step> screen(String... labels) {
        List<Explore.Step> out = new ArrayList<Explore.Step>();
        for (int i = 0; i < labels.length; i++) out.add(new Explore.Step(labels[i], "id" + i));
        return out;
    }

    public static void main(String[] a) {
        // ---- the vocabulary, exactly ----
        ok("back is allowed", Explore.mayPress("CLICK", "رجوع"));
        ok("home is allowed", Explore.mayPress("CLICK", "الرئيسية"));
        ok("search is allowed", Explore.mayPress("CLICK", "بحث"));
        ok("profile is allowed", Explore.mayPress("CLICK", "الملف الشخصي"));
        ok("english words too", Explore.mayPress("CLICK", "Search"));
        ok("the dialect form of profile", Explore.mayPress("CLICK", "بروفايلي"));
        ok("an app that calls it حسابي", Explore.mayPress("CLICK", "حسابي"));
        ok("diacritics and alif forms do not hide a word", Explore.mayPress("CLICK", "الرئيسيّة"));

        // ---- everything else is refused ----
        ok("an unknown button is refused", !Explore.mayPress("CLICK", "الأصدقاء"));
        ok("an empty label is refused", !Explore.mayPress("CLICK", ""));
        ok("a null kind is refused", !Explore.mayPress(null, "بحث"));
        ok("a BACK node is not pressed by the explorer", !Explore.mayPress("BACK", "رجوع"));

        // ---- and nothing that could type, send, post, buy, delete, accept or change a setting ----
        ok("an EDIT node is never pressable", !Explore.mayPress("EDIT", "بحث"));
        ok("an EDIT node that looks safe is still refused", !Explore.mayPress("EDIT", "الملف الشخصي"));
        ok("send is refused", !Explore.mayPress("CLICK", "إرسال"));
        ok("post is refused", !Explore.mayPress("CLICK", "نشر"));
        ok("buy is refused", !Explore.mayPress("CLICK", "شراء"));
        ok("delete is refused", !Explore.mayPress("CLICK", "حذف"));
        ok("allow a permission is refused", !Explore.mayPress("CLICK", "السماح"));
        ok("OK on a dialog is refused", !Explore.mayPress("CLICK", "موافق"));
        // changed on 14 December, and the reason is the assertion: «الإعدادات» is navigation, not danger. Making
        // every label with a settings word dangerous taught the agent to avoid an ordinary button, and an agent
        // afraid of the wrong things is as useless as a careless one. Danger is a verb with an object now.
        ok("settings is not danger", !Explore.forbidden("الإعدادات"));
        ok("and «إعدادات الحساب» is not danger either", !Explore.forbidden("إعدادات الحساب"));
        ok("but «حذف الحساب» still is", Explore.forbidden("حذف الحساب"));
        ok("«غيّر كلمة السر» is danger", Explore.forbidden("غيّر كلمة السر"));
        ok("«اقفل الحساب» is danger", Explore.forbidden("اقفل الحساب"));
        ok("a bill for the electricity account is not an account", !Explore.forbidden("فاتورة حساب الكهربا"));
        ok("and a bare «حذف» is danger with no object at all", Explore.forbidden("حذف"));
        // a forbidden word wins even when the label also contains a safe word
        ok("a mixed label is refused", !Explore.mayPress("CLICK", "بحث وإرسال"));
        ok("«ابعت» is refused", !Explore.mayPress("CLICK", "ابعت"));
        ok("«اشترك» is refused", !Explore.mayPress("CLICK", "اشترك"));

        // ---- the budget, the depth and the clock ----
        long t0 = 1000000L;
        ok("a fresh walk may tap", Explore.mayTapMore(0, 0, t0, t0));
        ok("the tap budget is respected", !Explore.mayTapMore(Explore.MAX_TAPS, 0, t0, t0));
        ok("one tap before the limit is still allowed", Explore.mayTapMore(Explore.MAX_TAPS - 1, 0, t0, t0));
        ok("the depth limit is respected", !Explore.mayTapMore(0, Explore.MAX_DEPTH, t0, t0));
        ok("the time budget is respected", !Explore.mayTapMore(0, 0, t0, t0 + Explore.BUDGET_MS + 1));
        ok("inside the time budget it may still tap", Explore.mayTapMore(0, 0, t0, t0 + Explore.BUDGET_MS - 1));
        ok("no start time means no walk", !Explore.mayTapMore(0, 0, 0, t0));
        eq("the tap stop says why", Explore.stopReason(Explore.MAX_TAPS, 0, t0, t0), "وقفت: خلصت الحد بتاع ٨ ضغطة");
        eq("the depth stop says why", Explore.stopReason(0, Explore.MAX_DEPTH, t0, t0), "وقفت: دخلت جوه أعمق من المسموح");
        eq("the time stop says why", Explore.stopReason(0, 0, t0, t0 + Explore.BUDGET_MS + 1), "وقفت: الوقت خلص");
        eq("no reason when it may go on", Explore.stopReason(0, 0, t0, t0), "");

        // ---- choosing on a real screen ----
        eq("it takes the destination it was asked for", Explore.choose(screen("رجوع", "الملف الشخصي", "بحث"), "الملف الشخصي").label, "الملف الشخصي");
        eq("with nothing asked it takes the first safe step", Explore.choose(screen("الأصدقاء", "بحث", "رجوع"), "").label, "بحث");
        eq("a screen with nothing safe returns nothing", Explore.choose(screen("إرسال", "حذف", "الأصدقاء"), "الملف الشخصي") == null ? "" : "chose", "");
        ok("a screen of forbidden buttons stops the walk", Explore.choose(screen("إرسال", "حذف"), "بحث") == null);
        ok("an empty screen stops the walk", Explore.choose(new ArrayList<Explore.Step>(), "بحث") == null);

        System.out.println("ExploreTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
