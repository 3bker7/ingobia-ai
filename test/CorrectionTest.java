import ai.ingobia.voice.Correction;

/** «لأ» and what it does: the last lesson loses, and the replacement runs as an ordinary command. */
public class CorrectionTest {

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

    public static void main(String[] a) {
        // ---- the bare correction ----
        ok("«لأ» is a correction", Correction.parse("لأ").correction);
        eq("with nothing to run", Correction.parse("لأ").rest, "");
        ok("«مش ده» is a correction", Correction.parse("مش ده").correction);
        ok("«مش كده» is a correction", Correction.parse("مش كده").correction);
        ok("«غلط» is a correction", Correction.parse("غلط").correction);
        ok("«مش قصدي» is a correction", Correction.parse("مش قصدي").correction);

        // ---- a negation is never a correction: it is him saying no ----
        Correction.Said no = Correction.parse("لا تكلم محمود");
        ok("«لا تكلم محمود» is a refusal, not a correction", no.refusal && !no.correction);
        eq("and nothing runs after it", no.rest, "");
        ok("«لأ افتح الفيسبوك» with no break is a refusal too",
                Correction.parse("لأ افتح الفيسبوك").refusal);
        ok("«لا متفتحش الفيسبوك» is a refusal", Correction.parse("لا متفتحش الفيسبوك").refusal);
        ok("a refusal does not unlearn the command before it",
                !Correction.parse("لا تكلم محمود").correction);
        eq("what he hears", Correction.refusedLine(), "تمام — مش هعمل حاجة");

        // ---- and with the right request in the same breath, when he breaks the sentence ----
        Correction.Said s = Correction.parse("لأ، افتح الفيسبوك");
        ok("«لأ، افتح الفيسبوك» is a correction", s.correction && !s.refusal);
        eq("the rest is the request", s.rest, "افتح الفيسبوك");
        eq("«مش ده وريني بروفايلي»", Correction.parse("مش ده وريني بروفايلي").rest, "وريني بروفايلي");
        ok("a correction phrase that is not a negation still carries its request",
                Correction.parse("غلط وريني بروفايلي").correction);
        ok("an ordinary command is never a refusal", !Correction.parse("افتح الفيسبوك").refusal);
        // the residual, decided and written down in docs/CORRECTION-RESIDUALS.md
        ok("«لأ مش ده» is a refusal, not a dead correction phrase",
                Correction.parse("لأ مش ده").refusal && !Correction.parse("لأ مش ده").correction);
        ok("«مش ده» alone still corrects", Correction.parse("مش ده").correction);

        // ---- an ordinary command is not a correction ----
        ok("«افتح الفيسبوك» is not a correction", !Correction.parse("افتح الفيسبوك").correction);
        ok("«اتصل على محمود» is not a correction", !Correction.parse("اتصل على محمود").correction);
        ok("an empty sentence is not a correction", !Correction.parse("").correction);
        ok("null is not a correction", !Correction.parse(null).correction);
        // a word that merely starts with a correction word is not one
        ok("«لألأ» is not a correction", !Correction.parse("لألأ").correction);

        eq("what he hears", Correction.learnedLine(), "تمام — شلت اللي اتعلمته غلط");

        System.out.println("CorrectionTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
