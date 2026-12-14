import ai.ingobia.voice.Assist;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.IngobiaModel;
import ai.ingobia.voice.IntentModel;
import ai.ingobia.voice.IntentRoute;
import ai.ingobia.voice.Strip;
import ai.ingobia.voice.Utilities;
import ai.ingobia.voice.TrainedPath;
import ai.ingobia.voice.Understanding;

/**
 * The strip: what is on it, and that every button on it does something.
 *
 * <p>A button that runs a sentence the app does not understand is worse than a button that is missing, because
 * he presses it, hears nothing, and stops trusting the strip. So every item is put through the same path a
 * spoken sentence takes, and an item that reaches nothing fails this test.
 */
public class StripTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    /** True when the app would do something with this sentence: a command, or the assistant's answer. */
    static boolean does(String phrase, TrainedPath tr, IntentModel rules) {
        Command c = CommandParser.parse(phrase);
        if (c != null && c.type != Command.UNKNOWN) {
            boolean freeText = c.type == Command.WA_STATUS || c.type == Command.WA_MESSAGE;
            if (!freeText || (c.text != null && c.text.trim().length() > 0)) return true;
        }
        Understanding.Guess tg = tr.guess(phrase);
        if (tg != null && tg.score >= Understanding.THRESHOLD
                && !"ASK".equals(tg.intent) && !"CANNOT".equals(tg.intent)) return true;
        IntentModel.Guess g = rules.classify(phrase, 1000L);
        if (g.sure()) {
            if (IntentRoute.from(g.intent, phrase) != null) return true;
            Assist.Reply r = Assist.decide(g.intent, phrase, System.currentTimeMillis());
            if (r != null && (r.at > 0 || r.needsConfirm() || r.say.length() > 0)) return true;
        }
        return false;
    }

    public static void main(String[] a) throws Exception {
        TrainedPath tr = new TrainedPath(IngobiaModel.load("assets/model.bin"));
        IntentModel rules = new IntentModel();
        rules.seed(1000L);

        t(Strip.ITEMS.length >= 4, "the strip has the commands he named and more: " + Strip.ITEMS.length);
        for (int i = 0; i < Strip.ITEMS.length; i++) {
            Strip.Item it = Strip.ITEMS[i];
            t(it.label.length() > 0, "item " + i + " has a label he hears: «" + it.label + "»");
            // a short sentence can be its own label («كلم محمود»); a long one may not be read back whole
            t(it.label.length() <= it.phrase.length(), "the label is short enough to read: «" + it.label + "»");
            t(does(it.phrase, tr, rules), "and pressing it does something: «" + it.phrase + "»");
        }
        // the four he named are on it, in his order
        t(Strip.ITEMS[0].phrase.contains("فيسبوك"), "his first is the Facebook post");
        t(Strip.ITEMS[1].phrase.contains("منبه"), "his second is the alarm");
        t(Strip.ITEMS[2].phrase.contains("فكرني"), "his third is the reminder");

        // the drag: inside the screen, never over the microphone, never off the top
        t(Strip.place(-50, 2000, 200, 300) == 0, "dragged above the top, it stops at the top");
        t(Strip.place(5000, 2000, 200, 300) == 1500, "dragged below, it stops above the microphone");
        t(Strip.place(800, 2000, 200, 300) == 800, "in the middle it stays where he put it");
        t(Strip.place(800, 150, 200, 300) == 0, "on a screen too short for it, it still stays on screen");
        t(Strip.said().length() > 0 && Strip.said().contains(Strip.ITEMS[0].label),
                "it says its own name and its first button when it appears");

        // «وغيرهم»: every candidate he is offered must do something, and none may be offered twice
        t(Strip.CANDIDATES.length >= 10, "there is a real list to offer him: " + Strip.CANDIDATES.length);
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (int i = 0; i < Strip.CANDIDATES.length; i++) {
            Strip.Candidate c = Strip.CANDIDATES[i];
            t(seen.add(c.phrase), "offered once only: «" + c.phrase + "»");
            t(c.label.length() > 0 && c.what.length() > 0, "it has a name and says what it does: «" + c.what + "»");
            t(does(c.phrase, tr, rules), "and offering it is not offering a dead button: «" + c.phrase + "»");
        }
        // what he approved is what is on the strip, after his three
        Strip.Item[] two = Strip.withApproved(new String[]{"افتح يوتيوب", "شغل الكشاف"});
        t(two.length == 5, "his three plus two he approved: " + two.length);
        t(two[0].phrase.equals(Strip.ITEMS[0].phrase) && two[1].phrase.equals(Strip.ITEMS[1].phrase)
                && two[2].phrase.equals(Strip.ITEMS[2].phrase), "his three are still first");
        t(two[3].phrase.equals("افتح يوتيوب") && two[4].phrase.equals("شغل الكشاف"), "then what he approved, in his order");
        t(Strip.withApproved(new String[]{"افتح يوتيوب", "افتح يوتيوب"}).length == 4, "approving the same thing twice adds it once");
        t(Strip.withApproved(new String[]{"حاجة مش في الليستة"}).length == 3, "a phrase he was never offered is not added");

        // «نور» is the flashlight, not a room light, and every word for it must be the same thing
        t("TORCH_ON".equals(Utilities.capability("شغل النور")), "«شغل النور» is the torch, on");
        t("TORCH_ON".equals(Utilities.capability("شغل الكشاف")), "and so is «شغل الكشاف»");
        t("TORCH_ON".equals(Utilities.capability("شغل الفلاش")), "and «شغل الفلاش»");
        t("TORCH_ON".equals(Utilities.capability("شغل الفلاشة")), "and «شغل الفلاشة»");
        t("TORCH_OFF".equals(Utilities.capability("اقفل النور")), "«اقفل النور» is the torch, off");
        t("TORCH_OFF".equals(Utilities.capability("طفي الكشاف")), "and «طفي الكشاف»");
        t("TORCH_OFF".equals(Utilities.capability("اقفل الفلاشة")), "and «اقفل الفلاشة»");
        boolean torchOn = false, torchOff = false;
        for (int i = 0; i < Strip.ITEMS.length; i++) {
            String cap = Utilities.capability(Strip.ITEMS[i].phrase);
            if ("TORCH_ON".equals(cap)) torchOn = true;
            if ("TORCH_OFF".equals(cap)) torchOff = true;
        }
        t(torchOn, "the strip has a button that turns the torch on");
        t(torchOff, "and one that turns it off");

        System.out.println(bad == 0 ? "StripTest: all passed" : "StripTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
