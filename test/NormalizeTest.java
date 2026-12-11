import ai.ingobia.voice.Normalize;

/** The normalisation layer: one form for matching, whole words only, and nothing merged that should stay apart. */
public class NormalizeTest {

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

    public static void main(String[] a) {
        // ---- alif forms, diacritics, tatweel ----
        eq("alif with hamza", Normalize.of("أحمد"), "احمد");
        eq("alif with hamza below", Normalize.of("إسلام"), "اسلام");
        eq("alif with madda", Normalize.of("آخر"), "اخر");
        eq("diacritics are gone", Normalize.of("شغّـّل"), "شغل");
        eq("tatweel is gone", Normalize.of("واتســـاب"), "واتساب");
        eq("alef maqsura", Normalize.of("على"), "علي");

        // ---- the Egyptian imperatives he actually says ----
        eq("open for me", Normalize.of("افتحلي الواتس"), "افتح واتساب");
        eq("open it", Normalize.of("افتحلى الكاميرا"), "افتح الكاميرا");
        eq("turn on", Normalize.of("شغّلي النور"), "شغل النور");
        eq("remind me", Normalize.of("نبّهني بعد ساعة"), "نبه بعد ساعة");
        eq("remind me, other form", Normalize.of("فكرني بعد ساعتين"), "فكر بعد ساعتين");
        eq("call me", Normalize.of("كلملي محمود"), "كلم محمود");
        eq("send me", Normalize.of("ابعتلي رسالة"), "ابعت رسالة");
        eq("say to me", Normalize.of("قوللي الأخبار"), "قول الاخبار");

        // ---- the aliases people use for the same app ----
        eq("the facebook", Normalize.of("الفيسبوك"), "فيسبوك");
        eq("fess", Normalize.of("فيس"), "فيسبوك");
        eq("insta", Normalize.of("انستا"), "انستجرام");

        // ---- and nothing else is touched ----
        eq("a sentence with no aliases is unchanged", Normalize.of("احسب ١٠ زايد ٢٠"), "احسب ١٠ زايد ٢٠");
        eq("empty", Normalize.of(""), "");
        eq("null", Normalize.of(null), "");
        // no stemming: these stay different words, because merging them would merge two commands
        ok("no stemming: شغل and شغال stay apart", !Normalize.of("شغال").equals(Normalize.of("شغل")));
        ok("no stemming: فكر and فكرة stay apart", !Normalize.of("فكرة").equals(Normalize.of("فكر")));
        ok("a word that merely contains an alias is not rewritten", Normalize.of("افتحليات").equals("افتحليات"));
        ok("the alias table is not empty", Normalize.aliasCount() > 10);

        System.out.println("NormalizeTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
