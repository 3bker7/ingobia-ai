import ai.ingobia.voice.Repair;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The repairs, and the cases where refusing to repair is the right answer.
 */
public class RepairTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, Object got, Object want) {
        ok(what + " (got " + got + ", want " + want + ")", got == null ? want == null : got.equals(want));
    }

    static Set<String> vocab(String... words) {
        Set<String> s = new HashSet<String>();
        for (int i = 0; i < words.length; i++) s.add(words[i]);
        return s;
    }

    public static void main(String[] a) throws Exception {
        Set<String> v = vocab("اتصل", "كلم", "محمود", "افتح", "واتساب", "ابعت", "رسالة", "سارة", "وريني", "الفيسبوك");

        // ---- a wrong letter ----
        eq("a substituted letter is repaired", Repair.tokens("اتضل محمود", v).get(0), "اتصل");
        eq("a missing letter is repaired", Repair.tokens("واتسا محمود", v).get(0), "واتساب");
        eq("an extra letter is repaired", Repair.tokens("اتصسل محمود", v).get(0), "اتصل");
        eq("two neighbours swapped are repaired", Repair.tokens("اتلص محمود", v).get(0), "اتصل");

        // ---- a merged word ----
        eq("two words the engine merged are cut", Repair.tokens("اتصلمحمود", v).toString(), "[اتصل, محمود]");
        eq("a preposition merged onto a name is cut", Repair.tokens("ابعتواتساب", v).toString(), "[ابعت, واتساب]");

        // ---- and where it must refuse ----
        eq("a token two letters away is left alone", Repair.tokens("اكتب محمود", v).get(0), "اكتب");
        eq("a short token is never repaired by a letter", Repair.tokens("علم محمود", v).get(0), "علم");
        eq("two possible repairs are no repair", Repair.tokens("ساره", vocab("سارة", "سارق")).get(0), "ساره");
        eq("two possible splits are no split",
                Repair.tokens("ابعتصل", vocab("اب", "عتصل", "ابعت", "صل")).toString(), "[ابعتصل]");
        eq("one possible split is taken", Repair.tokens("اتصلكلم", v).toString(), "[اتصل, كلم]");
        eq("an unknown word of unknown shape stays", Repair.tokens("حاجة غريبة", v).toString(), "[حاجة, غريبة]");
        eq("no vocabulary means no repair at all", Repair.tokens("اتضل محمود", null).toString(), "[اتضل, محمود]");
        eq("an empty phrase gives nothing", Repair.tokens("   ", v).size(), 0);

        // ---- the distance itself, on the shapes the engine produces ----
        ok("one substitution is one edit", Repair.oneEdit("اتصل", "اتضل"));
        ok("one deletion is one edit", Repair.oneEdit("اتصل", "اتص"));
        ok("one insertion is one edit", Repair.oneEdit("اتصل", "اتصسل"));
        ok("a swap is one edit", Repair.oneEdit("اتصل", "اتلص"));
        ok("two unrelated changes are not one edit", !Repair.oneEdit("اتصل", "اكتب"));
        ok("a longer word is not one edit", !Repair.oneEdit("اتصل", "اتصلوا"));
        ok("a non-adjacent swap is not one edit", !Repair.oneEdit("محمود", "مومحود"));

        System.out.println("RepairTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
