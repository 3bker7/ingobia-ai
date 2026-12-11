import ai.ingobia.voice.IntentModel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The only accuracy number that means anything: sentences the model was never trained on, 79 of them,
 * written the way he speaks. Dev half calibrates the threshold; the test half is what gets reported.
 */
public class HeldOutTest {
    static int bad = 0;
    static void t(boolean c, String label) { if (!c) bad++; System.out.println((c ? "OK   " : "BAD  ") + label); }

    public static void main(String[] a) throws Exception {
        List<String[]> all = new ArrayList<String[]>();
        for (String l : Files.readAllLines(Paths.get("assets/heldout.tsv"), StandardCharsets.UTF_8)) {
            if (l.trim().length() == 0 || l.startsWith("#")) continue;
            String[] f = l.split("\t");
            if (f.length >= 2) all.add(new String[]{f[1].trim(), f[0].trim()});
        }
        t(all.size() >= 70, "heldout: sentences loaded -> " + all.size());
        List<String[]> dev = all.subList(0, all.size() / 2);
        List<String[]> test = all.subList(all.size() / 2, all.size());
        long now = 1000L;
        IntentModel m = new IntentModel().seed(now);
        double thr = m.calibrate(dev, now);
        int[] d = m.accuracy(dev, now);
        int[] te = m.accuracy(test, now);
        System.out.println("     threshold=" + thr + " dev=" + d[0] + "/" + d[1] + " test=" + te[0] + "/" + te[1]);
        t(te[0] * 100 / te[1] >= 70, "heldout: test accuracy " + te[0] + "/" + te[1] + " is at least 70%");
        // a wrong answer must never be preferred to asking: count how many misses were refusals vs wrong picks
        int refused = 0, wrong = 0;
        for (String[] s : test) {
            String got = m.classify(s[0], now).intent;
            if (s[1].equals(got)) continue;
            if (got.length() == 0) refused++; else wrong++;
        }
        // the shipped threshold must resolve a one-word command without calibrating anything at runtime
        IntentModel shipped = new IntentModel().seed(now);
        String one = shipped.classify("النور", now).intent;
        t("TORCH".equals(one), "heldout: a one-word command resolves at the shipped threshold -> " + one);
        t(shipped.threshold() == IntentModel.DEFAULT_THRESHOLD, "heldout: the shipped threshold is the default one");
        t(ai.ingobia.voice.IntentRoute.routable("OPEN") && !ai.ingobia.voice.IntentRoute.routable("CALC"),
                "heldout: commands route through IntentRoute, assistant intents through Assist");
        // the assistant answers: no confirmation for the two that change nothing, one for the four that create
        ai.ingobia.voice.Assist.Reply calc = ai.ingobia.voice.Assist.decide("CALC", "احسب ١٠ زايد ٢٠", now);
        t(calc != null && !calc.needsConfirm() && calc.say.contains("٣٠"), "assist: the calculator answers with no confirmation");
        ai.ingobia.voice.Assist.Reply note = ai.ingobia.voice.Assist.decide("NOTE", "اكتب ملاحظة اشتري فاكهة", now);
        t(note != null && !note.needsConfirm() && note.say.contains("اشتري فاكهة"), "assist: the note is written with no confirmation");
        ai.ingobia.voice.Assist.Reply alarm = ai.ingobia.voice.Assist.decide("ALARM", "نبهني ٧ الصبح", now);
        t(alarm != null && alarm.needsConfirm() && alarm.at > now, "assist: the alarm confirms first, with its time");
        ai.ingobia.voice.Assist.Reply timer = ai.ingobia.voice.Assist.decide("TIMER", "مؤقت ١٠ دقايق", now);
        t(timer != null && timer.needsConfirm(), "assist: the timer confirms first");
        ai.ingobia.voice.Assist.Reply rem = ai.ingobia.voice.Assist.decide("REMIND", "فكرني بعد ساعة بـ«كلم الدكتور»", now);
        t(rem != null && rem.needsConfirm() && rem.say.contains("الدكتور") == false, "assist: the reminder confirms first");
        ai.ingobia.voice.Assist.Reply cal = ai.ingobia.voice.Assist.decide("CALENDAR", "ضيف موعد بكرة ٥ العصر", now);
        t(cal != null && cal.needsConfirm(), "assist: a calendar event always confirms");
        t(ai.ingobia.voice.Assist.decide("CALENDAR", "ضيف موعد", now).needsConfirm() == false,
                "assist: a calendar sentence with no time is refused, not confirmed");
        t(ai.ingobia.voice.Assist.decide("CALL", "اتصل على محمود", now) == null,
                "assist: it does not answer intents that belong to the command path");
        t(wrong <= 3, "heldout: at most 3 confident wrong answers -> wrong=" + wrong + " refused=" + refused);
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
