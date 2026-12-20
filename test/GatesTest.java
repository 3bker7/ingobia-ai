import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.IntentModel;
import ai.ingobia.voice.NextTime;
import ai.ingobia.voice.StateAsk;
import ai.ingobia.voice.Utilities;
import ai.ingobia.voice.Volume;

/**
 * The gates that sit in front of every execution path.
 *
 * <p>Owner review, 17 December: the later-time rule lived in the classifier and the answer only, and the fast path
 * runs a confident local command before either - so «ارن على طارق بكرة» called the man. And a prefix match in the
 * capability table turned a question into an action: «الفلاش مفتوح» started with the torch's own phrase and
 * switched it on. Both are measured here, on the functions the service calls, not on the sentence alone.
 */
public class GatesTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    public static void main(String[] a) throws Exception {
        // ---- 1. a request with a time to come is blocked before it runs
        t(NextTime.has("كلم طارق بكرة"), "the later-time gate reads «بكرة»");
        Command call = CommandParser.parse("كلم طارق بكرة");
        t(call != null && call.type == Command.CALL, "and the parser read a call: " + (call == null ? "null" : call.typeName()));
        t(NextTime.actsNow(call), "so the gate closes on it");
        Command called = CommandParser.parse("اتصل بطارق بكرة");
        t(called != null && NextTime.actsNow(called) && NextTime.has("اتصل بطارق بكرة"), "and on «اتصل بطارق بكرة»");
        Command open = CommandParser.parse("شغل الواتساب بكرة الصبح");
        t(open != null && NextTime.actsNow(open) && NextTime.has("شغل الواتساب بكرة الصبح"),
                "and on «شغل الواتساب بكرة الصبح»");
        Command msg = CommandParser.parse("ابعت رسالة لمحمود بكرة");
        t(msg != null && NextTime.actsNow(msg) && NextTime.has("ابعت رسالة لمحمود بكرة"),
                "and on a message for tomorrow");
        // a reminder for tomorrow is what the app is for: it must NOT be blocked
        Command remind = CommandParser.parse("ذكرني أكلم طارق بكرة");
        t(NextTime.has("ذكرني أكلم طارق بكرة") && !NextTime.actsNow(remind),
                "a reminder for tomorrow is not blocked: " + (remind == null ? "null" : remind.typeName()));
        String aranLater = new IntentModel().seed(1000L).classify("ارن على طارق بكرة", 1000L).intent;
        t(!"CALL".equals(aranLater) && !"OPEN".equals(aranLater) && !"SEND".equals(aranLater),
                "and the model never says call for «ارن على طارق بكرة»: " + aranLater);
        t(!"CANNOT".equals(new IntentModel().seed(1000L).classify("ذكرني أكلم طارق بكرة", 1000L).intent),
                "while «ذكرني أكلم طارق بكرة» keeps its own meaning");

        // ---- 2. a question about the torch is not a switch
        t(Utilities.TORCH_STATE.equals(Utilities.capability("الفلاش مفتوح")),
                "«الفلاش مفتوح» names the state capability, not the switch: " + Utilities.capability("الفلاش مفتوح"));
        t(Utilities.TORCH_STATE.equals(Utilities.capability("الكشاف شغال؟")),
                "and «الكشاف شغال؟» names the state capability: " + Utilities.capability("الكشاف شغال؟"));
        t("".equals(Utilities.capabilityPrefix("الفلاش مفتوح")), "and none by prefix, so nothing is switched on");
        t("".equals(Utilities.capabilityPrefix("الكشاف شغال")), "nor «الكشاف شغال»");
        t(Utilities.TORCH_ON.equals(Utilities.capabilityPrefix("شغل الكشاف لما أخرج")),
                "while «شغل الكشاف لما أخرج» is still the torch command it was");
        t(Utilities.TORCH_ON.equals(Utilities.capability("شغل الكشاف")), "and «شغل الكشاف» is the torch");
        t("TORCH".equals(new IntentModel().seed(1000L).classify("الفلاش مفتوح", 1000L).intent),
                "and the model reads it as the torch, not an app called «الفلاش مفتوح»");
        t(StateAsk.torch("الفلاش مفتوح"), "the question shape is read as a question");
        t(StateAsk.torch("الكشاف شغال؟"), "and so is «الكشاف شغال؟»");
        t(!StateAsk.torch("شغل الكشاف"), "and «شغل الكشاف» is not a question");
        t(!StateAsk.torch("اطفي الفلاش"), "and «اطفي الفلاش» is not a question");
        // «النور» is his word for the torch: the question list named «الفلاش» and «الكشاف» only, so «النور شغال؟»
        // asked nothing while «الفلاش شغال؟» was answered (measured on the held-out slice, 19 December)
        t("TORCH_STATE".equals(ai.ingobia.voice.Utilities.capability("النور شغال؟")), "«النور شغال؟» is the torch's state question");
        t("TORCH_STATE".equals(ai.ingobia.voice.Utilities.capability("النور مقفول")), "«النور مقفول» too");
        t("TORCH_ON".equals(ai.ingobia.voice.Utilities.capability("شغل النور")), "and «شغل النور» is still the switch");

        ai.ingobia.voice.ShippedPath.load();
        for (String conditional : new String[] {"شغل الكشاف لما أخرج", "اطفي الفلاش أول ما أرجع", "ولع الفلاش لو النور قطع"}) {
            t("CANNOT".equals(ai.ingobia.voice.ShippedPath.act(conditional, true, true, new String[1]))
                    && ai.ingobia.voice.ShippedPath.detail(conditional).equals("say=" + NextTime.TORCH_CONDITION),
                    "conditional torch switch is not run now: " + conditional);
        }
        t("TORCH".equals(ai.ingobia.voice.ShippedPath.act("شغل الكشاف", true, true, new String[1])),
                "an immediate torch switch still works");
        t(!NextTime.torchCondition("اكتب ملاحظة شغل الكشاف لما أخرج"), "note content does not activate the torch gate");

        // ---- 3. a request to change the volume is not a question about it
        // THIS EXPECTATION CHANGED, with its reason written down: the line used to assert that «الصوت واطي» is a
        // question, on a PLAN row that called it an owner decision and that no owner message supports. The owner
        // order of 17 December is the opposite - «الصوت واطي» and «علي الصوت» act at once - and the review item
        // the old line came from was about «عايز الصوت عالي». The decision is entry 4 in
        // docs/DECISIONS-2026-12-17.md, and the direction is Volume's, measured in test/VolumeTest.java.
        // owner's correction, 19 December: a state word on its own is what he sees, not what he wants done. The level is
        // said and then the offer «أعلّيه؟»; the command forms still act.
        t(StateAsk.volume("الصوت واطي"), "«الصوت واطي» is a statement about the level, answered with it");
        t("".equals(Volume.id("الصوت واطي")), "and it moves nothing by itself");
        t(Utilities.VOLUME_UP.equals(Volume.id("عايز الصوت عالي")), "while «عايز الصوت عالي» still raises it");
        t(!StateAsk.volume("عايز الصوت عالي"), "«عايز الصوت عالي» is a request to raise it, not a question");
        t(!StateAsk.volume("وطي الصوت"), "and so is «وطي الصوت»");
        t(!StateAsk.volume("ارفع الصوت"), "and «ارفع الصوت»");
        t(!StateAsk.volume("خلي الصوت عالي"), "and «خلي الصوت عالي»");

        System.out.println("GatesTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
