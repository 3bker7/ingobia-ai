package ai.ingobia.voice;

/** Where a sentence stops on the app's path, gate by gate. A diagnostic, not a measure. */
public class Why40 {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        java.util.List<String> lines = java.nio.file.Files.readAllLines(
                java.nio.file.Paths.get(a[0]), java.nio.charset.StandardCharsets.UTF_8);
        for (String said : lines) {
            if (said.trim().length() == 0) continue;
            String v = VerbFix.fix(said);
            String w = Waw.maybe(Lead.strip(v));
            String wish = Wish.request(w);
            System.out.println("== " + said);
            System.out.println("  VerbFix: " + v);
            System.out.println("  Lead/Waw: " + w + "   Wish: " + wish);
            System.out.println("  Normalize: " + Normalize.of(w));
            System.out.println("  Numbers.digits: " + Numbers.digits(w));
            System.out.println("  Shape.single: " + Shape.single(w) + "  Talk: " + Talk.declarative(w)
                    + "  Target.mustAsk: " + Target.mustAsk(w) + "  Cannot: " + Cannot.is(w));
            Command c = CommandParser.parse(w);
            System.out.println("  Entry.command: " + (Entry.command(w, null) == null ? "-" : Entry.command(w, null).type)
                    + "  Entry.intent: " + Entry.intent(w) + "  parser: " + (c == null ? "null" : c.type + "/" + c.target));
            System.out.println("  Hybrid: " + Hybrid.of(w));
            Understanding.Guess g = ShippedPath.tr == null ? null : ShippedPath.tr.guess(Hybrid.of(w));
            System.out.println("  guess: " + (g == null ? "null" : g.intent + " " + g.score));
            String[] out = new String[1];
            System.out.println("  ACT: " + ShippedPath.act(said, true, true, out));
        }
    }
}
