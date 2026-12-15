package ai.ingobia.voice;
public class Why {
    public static void main(String[] a) throws Exception {
        TrainedPath tr = new TrainedPath(IngobiaModel.load("assets/model.bin"));
        IntentModel rules = new IntentModel(); rules.seed(1000L);
        String[] rows = {"شوف الواتساب", "شوف أخبار الأهلي", "فكرني أبعت للمدير الرسالة"};
        for (int i = 0; i < rows.length; i++) {
            String s = rows[i];
            Command c = CommandParser.parse(s);
            Understanding.Guess tg = tr.guess(s);
            IntentModel.Guess g = rules.classify(s, 1000L);
            System.out.println("«" + s + "»");
            System.out.println("   parser: " + (c == null ? "null" : "type=" + c.type + " target=" + c.target + " text=" + c.text));
            System.out.println("   trained: " + (tg == null ? "null" : tg.intent + " @" + tg.score));
            System.out.println("   rules: " + (g == null ? "null" : g.intent + " sure=" + g.sure()));
        }
    }
}
