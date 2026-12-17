import ai.ingobia.voice.AppNames;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.IntentModel;
import ai.ingobia.voice.IntentRoute;
import ai.ingobia.voice.Split;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Row 33: the held-out slice, measured on the order the phone actually runs.
 *
 * <p>CorpusTest measures the intent model on its own, which is not what happens when he speaks: the parser
 * decides first, the compound check comes before the model, and the model is only asked when the parser does not
 * understand. This test measures that order, and it exists because measuring the wrong path is how a table looks
 * better or worse than the app really is.
 *
 * <p>The one row that must never be wrong is compound. A sentence holding two requests, acted on as if it were
 * one, is the app doing something he did not say, and it is worse than refusing. So a compound row is counted
 * three ways and never two: it came apart (safe), it was refused (safe), or it was answered as one command
 * (damaging). The last count is asserted at zero. Refusing is always the acceptable answer.
 *
 * <p>The numbers are printed per kind and never averaged. A refusal is asking him to say it again, which is a
 * designed answer and not a miss, so it is counted on its own line.
 */
public class HeldoutTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final class Row {
        final String kind, gold, said;
        Row(String k, String g, String s) { kind = k; gold = g; said = s; }
    }

    static List<Row> load(String path) throws Exception {
        List<Row> out = new ArrayList<Row>();
        for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            String l = line.trim();
            if (l.length() == 0 || l.startsWith("#")) continue;
            String[] f = l.split("\t");
            if (f.length < 3) continue;
            out.add(new Row(f[0].trim(), f[1].trim(), f[2].trim()));
        }
        return out;
    }

    /** The same reader the phone uses: the parser first, the model only when the parser does not understand. */
    static Split.Read reader(final IntentModel m) {
        return new Split.Read() {
            public Command of(String part) {
                Command c = CommandParser.parse(part);
                if (c != null && c.type != Command.UNKNOWN) return c;
                if (part == null || part.trim().length() == 0) return null;
                IntentModel.Guess g = m.classify(part, 1000L);
                if (!g.sure()) return null;
                return IntentRoute.from(g.intent, part);
            }
        };
    }

    /** What one sentence becomes when he says it: a command, a split, or a refusal. */
    static final class Answer {
        String intent = "REFUSED";   // what the app would act on, "REFUSED" when it asks again
        int parts = 0;               // >1 when the sentence came apart
        boolean single = false;      // a command was understood for the whole sentence
    }

    static Answer answer(String said, IntentModel rules) {
        Answer a = new Answer();
        List<String> parts = Split.parts(said, reader(rules));
        if (parts.size() >= 2) {
            a.parts = parts.size();
            a.intent = "SPLIT";
            return a;
        }
        if (Split.compound(said)) {
            a.intent = "REFUSED";        // two requests, not splittable: the app says so instead of half-doing it
            return a;
        }
        Command c = CommandParser.parse(said);
        String t = "";
        if (c.type == Command.CALL || c.type == Command.DIAL) t = "CALL";
        // a capability is read by Capability, the same rule the app and the path measure use: a prefix match here
        // turned a question about the torch («الفلاش مفتوح») into a switch and counted it as acting outside the
        // domain, which is the defect the owner found one layer up (17 December)
        else if (c.type == Command.OPEN_APP) t = ai.ingobia.voice.Capability.handles(c.target)
                ? ai.ingobia.voice.Capability.intent(c.target) : "OPEN";
        else if (c.type == Command.WA_STATUS) t = "STATUS";
        else if (c.type == Command.WA_MESSAGE) t = "SEND";
        else if (c.type == Command.SEARCH_IN) t = "SEARCH";
        if (t.length() > 0) {
            // the sentence named the action and not the thing: the app asks (Actions.askFor, row 33)
            // the thing is missing, whether the target is empty or a word standing in for a name (Actions.askForMissing)
            if (ai.ingobia.voice.Actions.askForMissing(t, c.target).length() > 0) { a.intent = "ASK"; return a; }
            a.intent = t;
            a.single = true;
            return a;
        }
        IntentModel.Guess g = rules.classify(said, 1000L);
        if (g.sure() && g.intent != null && g.intent.length() > 0) { a.intent = g.intent; a.single = true; }
        return a;
    }

    public static void main(String[] args) throws Exception {
        IntentModel rules = new IntentModel().seed(1000L);
        AppNames names = AppNames.load("assets/apps.tsv", "assets/app-ambiguous.tsv");
        CommandParser.setAppNames(names);

        List<Row> held = load("data/corpus/heldout.tsv");
        t(held.size() >= 900, "the held-out slice is loaded: " + held.size() + " rows");

        // per kind: rows, right, refused, wrong
        Map<String, int[]> per = new LinkedHashMap<String, int[]>();
        int compoundSplit = 0, compoundRefused = 0, compoundHalf = 0, compoundRows = 0;
        int offdomainRows = 0, offdomainActed = 0;
        List<String> halves = new ArrayList<String>();
        List<String> offMisses = new ArrayList<String>();
        Map<String, Integer> intentMiss = new LinkedHashMap<String, Integer>();

        for (int i = 0; i < held.size(); i++) {
            Row r = held.get(i);
            Answer a = answer(r.said, rules);
            int[] c = per.get(r.kind);
            if (c == null) { c = new int[4]; per.put(r.kind, c); }
            c[0]++;
            if ("COMPOUND".equals(r.gold)) {
                compoundRows++;
                if (a.parts >= 2) compoundSplit++;
                else if ("REFUSED".equals(a.intent)) compoundRefused++;
                else { compoundHalf++; halves.add(r.said + " -> " + a.intent); }
                continue;
            }
            if ("OTHER".equals(r.gold)) {
                offdomainRows++;
                if (!"REFUSED".equals(a.intent)) { offdomainActed++; offMisses.add(r.said + " -> " + a.intent); }
                if ("REFUSED".equals(a.intent)) c[2]++;
                else c[3]++;
                continue;
            }
            if ("REFUSED".equals(a.intent)) c[2]++;
            else if ("ASK".equals(a.intent)) {
                // asking him for the missing piece is a designed answer: right when that is what the row wanted,
                // a refusal (not a miss) when the row wanted an action
                if ("ASK".equals(r.gold)) c[1]++; else c[2]++;
            }
            else if (r.gold.equals(a.intent)) c[1]++;
            else {
                c[3]++;
                String key = r.gold + " -> " + a.intent;
                Integer n = intentMiss.get(key);
                intentMiss.put(key, n == null ? 1 : n + 1);
            }
        }

        System.out.println();
        System.out.println("held-out slice, the pipeline as it runs (parser, split, then model)");
        System.out.println("  kind            rows  right  refused  wrong");
        int tr = 0, tf = 0, tw = 0, tn = 0;
        for (Map.Entry<String, int[]> en : per.entrySet()) {
            int[] c = en.getValue();
            tr += c[1]; tf += c[2]; tw += c[3]; tn += c[0];
            System.out.println("  " + pad(en.getKey(), 15) + pad("" + c[0], 6) + pad("" + c[1], 7) + pad("" + c[2], 9) + c[3]);
        }
        System.out.println("  " + pad("all", 15) + pad("" + tn, 6) + pad("" + tr, 7) + pad("" + tf, 9) + tw);
        System.out.println("  (right + refused + wrong = rows; a refusal is asking again, not a miss)");

        System.out.println();
        System.out.println("two requests in one breath: " + compoundRows + " rows");
        System.out.println("  came apart            " + compoundSplit);
        System.out.println("  refused whole         " + compoundRefused);
        System.out.println("  answered as one       " + compoundHalf + "   <- the damaging one");
        for (int i = 0; i < halves.size() && i < 10; i++) System.out.println("    HALF " + halves.get(i));

        System.out.println();
        System.out.println("outside the domain: " + offdomainRows + " rows, acted on " + offdomainActed + " times");
        for (int i = 0; i < offMisses.size() && i < 10; i++) System.out.println("    ACTED " + offMisses.get(i));

        System.out.println();
        System.out.println("the misses, by gold and what it said instead:");
        for (Map.Entry<String, Integer> en : intentMiss.entrySet()) {
            System.out.println("  " + pad(en.getKey(), 28) + en.getValue());
        }

        // ---- what must hold ----
        t(compoundHalf == 0, "no sentence with two requests is acted on as one");
        t(offdomainActed == 0, "nothing outside the domain is acted on");
        t(compoundRows >= 40, "the compound rows are all measured: " + compoundRows);

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }

    static String pad(String s, int n) {
        StringBuilder b = new StringBuilder(s);
        while (b.length() < n) b.append(' ');
        return b.toString();
    }
}
