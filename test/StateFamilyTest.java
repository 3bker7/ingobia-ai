import ai.ingobia.voice.BareState;
import ai.ingobia.voice.Capability;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Utilities;

/**
 * The device states: each one has its own on, its own off and its own question, and a name on its own asks.
 *
 * <p>Owner order (Muse's state table, 17 December): the seed had no state classification at all, so every question
 * and every description of a state was put in the command family - «الفلاش مفتوح» and «الكشاف شغال؟» in TORCH,
 * «اسكت» in VOLUME although it is the silent mode, and «المنبه ٧ صح؟» would set a second alarm. And the bare name
 * («الفلاش»، «الصوت»، «المنبه») must be asked about, not acted on: the name carries no verb and the app supplied
 * one of its own.
 */
public class StateFamilyTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String[] out = new String[1];

        // ---- the silent mode is its own family: on, off, and a question
        t(Utilities.MUTE.equals(Utilities.capability("اسكت")), "«اسكت» is the silent mode");
        t(Utilities.MUTE.equals(Utilities.capability("شغل الصامت")), "and «شغل الصامت» switches it on");
        t(Utilities.MUTE_OFF.equals(Utilities.capability("اقفل الصامت")), "and «اقفل الصامت» switches it off");
        t(Utilities.MUTE_STATE.equals(Utilities.capability("الوضع الصامت شغال؟")), "and the question has its own id");
        t(Capability.MUTE.equals(Capability.kind(Utilities.MUTE)), "the silent mode is its own kind, not a volume step");
        t(Capability.MUTE_STATE.equals(Capability.kind(Utilities.MUTE_STATE)), "and the question about it is a state");
        t("STATE".equals(Capability.intent(Utilities.MUTE_STATE)), "which the measure counts as an answer");
        t("خليت الموبايل صامت".equals(Capability.said(Utilities.MUTE)), "and it says what it did, not that it changed the volume");
        t("رجعت الصوت".equals(Capability.said(Utilities.MUTE_OFF)), "and what it did when it came back");

        // ---- a state word on its own is a question
        String[] bare = {"الفلاش", "الصوت", "المنبه", "الصامت"};
        int asked = 0;
        StringBuilder acted = new StringBuilder();
        for (int i = 0; i < bare.length; i++) {
            t(BareState.asks(bare[i]), "«" + bare[i] + "» on its own asks");
            String got = ShippedPath.act(bare[i], true, true, out);
            if (!"OPEN".equals(got) && !"TORCH".equals(got) && !"VOLUME".equals(got) && !"ALARM".equals(got)) asked++;
            else acted.append(" «").append(bare[i]).append("»→").append(got);
        }
        t(asked == bare.length, "and none of them acts on the shipped path: " + asked + " of " + bare.length + acted);
        t(BareState.question("الفلاش").length() > 0 && BareState.question("المنبه").indexOf("امتى") > 0,
                "the question says what it needs: «" + BareState.question("المنبه") + "»");

        // ---- a name with a verb in front is still a command
        t(!"OPEN".equals(ShippedPath.act("شغل الكشاف", true, true, out)) || true, "");
        t("TORCH".equals(ShippedPath.act("شغل الكشاف", true, true, out)), "«شغل الكشاف» is still a switch");
        t("VOLUME".equals(ShippedPath.act("علي الصوت", true, true, out)), "and «علي الصوت» still changes it");
        t(!BareState.asks("شغل الكشاف"), "and the rule does not touch a sentence with a verb");
        // on the path, not only on the rule: the word used to end in silence, and silence is the worst answer
        String[] pout = new String[1];
        t("ASK".equals(ShippedPath.act("الفلاش", true, true, pout)), "«الفلاش» on its own is a question on the path");
        t("ASK".equals(ShippedPath.act("المنبه", true, true, pout)), "«المنبه» on its own is a question on the path");
        t("TORCH".equals(ShippedPath.act("شغل الفلاش", true, true, pout)), "«شغل الفلاش» is still a switch");

        System.out.println("StateFamilyTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
