package ai.ingobia.voice;

import java.lang.reflect.Field;

/** Today's five cycles, run through the order the app actually runs: parser, corrector, model, route. */
public class EndToEnd {
    static void init() throws Exception {
        TextEngine tier = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        Corrector cor = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
        cor.tier = tier;
        Field f = ShippedPath.class.getDeclaredField("cor"); f.setAccessible(true); f.set(null, cor);
        Field g = ShippedPath.class.getDeclaredField("tr"); g.setAccessible(true);
        g.set(null, new TrainedPath(IngobiaModel.load("assets/model.bin")));
        Field h = ShippedPath.class.getDeclaredField("rules"); h.setAccessible(true);
        IntentModel rules = new IntentModel(); rules.seed(1000L); h.set(null, rules);
    }
    public static void main(String[] a) throws Exception {
        init();
        KnownApps.load("assets/apps.tsv");
        String[][] rows = {
                // the frame: a reminder that mentions calling is not a call
                {"فكرني لما أوصل الشغل أكلم المدير", "not-call"},
                {"افتكرني أكلم المدير بكرة", "not-call"},
                {"نبهني أكلم المدير الصبح", "not-call"},
                {"فكرني أبعت للمدير الرسالة", "not-send"},
                // the torch
                {"اطفي النور", "torch-off"},
                {"ولع الكشاف", "torch-on"},
                {"اقفل الكشاف", "torch-off"},
                // شوف
                {"شوف الواتساب", "open"},
                {"شوف أخبار الأهلي", "search"},
                // real calls and messages must survive
                {"كلم المدير", "call"},
                {"ابعت لماما إني جاي", "send"},
        };
        int right = 0, wrong = 0, other = 0;
        for (int i = 0; i < rows.length; i++) {
            String said = rows[i][0];
            String want = rows[i][1];
            String[] out = new String[1];
            String acted = ShippedPath.act(said, true, true, out);
            String heard = out[0] == null ? said : out[0];
            // What the app did, in one word - the app's own verdict, not a second reading of what it said.
            // main, 25 December: «أي مِرور بيقلّد نص المسار هو مِرور بيكذب». This used to re-parse the echo with
            // CommandParser.parse and grade that: a grader that reads the sentence again is not grading the app, it
            // is grading its own parser, and the two part company exactly where the corrector, the model or the split
            // did the work. «acted» is what the shipped path returned.
            String did;
            if ("CALL".equals(acted)) did = "call";
            else if ("SEND".equals(acted)) did = "send";
            else if ("TORCH".equals(acted)) did = "torch";
            else if ("OPEN".equals(acted) && Utilities.capability(heard).startsWith("TORCH")) did = "torch";
            else if ("OPEN".equals(acted)) did = "open";
            else if ("SEARCH".equals(acted)) did = "search";
            else did = "nothing/ask";
            String mark;
            if (want.equals("not-call") || want.equals("not-send")) {
                boolean ok = !did.equals("call") && !did.equals("send");
                if (ok) { right++; mark = "right"; } else { wrong++; mark = "WRONG"; }
            } else if (want.startsWith("torch")) {
                String cap = Utilities.capability(heard);
                boolean ok = want.equals("torch-off") ? cap.equals("TORCH_OFF") : cap.equals("TORCH_ON");
                if (ok) { right++; mark = "right"; } else if (cap.length() == 0) { other++; mark = "ask"; } else { wrong++; mark = "WRONG"; }
                did = cap.length() == 0 ? "no torch" : cap;
            } else if (want.equals(did)) { right++; mark = "right"; }
            else { other++; mark = "other"; }
            System.out.println(mark + "  «" + said + "» -> heard «" + heard + "» -> " + did + "  (want " + want + ", acted " + acted + ")");
        }
        System.out.println("RESULT right=" + right + " wrong=" + wrong + " other=" + other + " of " + rows.length);
    }
}
