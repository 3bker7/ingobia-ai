import ai.ingobia.voice.AppNames;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.IngobiaModel;
import ai.ingobia.voice.IntentModel;
import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.Untrusted;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Row 32: the judgement, on his own data, in two labelled columns.
 *
 * <p>One figure is not an answer. The question a person can act on has two halves and they are not the same
 * number: <b>how often the app helps him</b> (his command understood, his app name found, his own misspelling
 * fixed) and <b>how often it hurts him</b> (a sentence he said correctly coming back changed). A high help
 * figure with a non-zero hurt figure is worse than a lower one with none, because the hurt is invisible to him:
 * the app quietly edits what he said and he has no way to know.
 *
 * <p>So the hurt column is asserted at zero and the help column is printed, by kind, and never averaged. The
 * sets are his, not generated: `data/his-correct.tsv` (65 sentences he said right), `data/his-touched.tsv` (rows
 * from his 762 real messages, the ones the engine used to change), `data/taught.tsv` (172 commands the app
 * teaches, the closest thing in the tree to how he talks), `data/apps-seed.tsv` (the app names he is likely to
 * say) and `data/his-examples.tsv` (his own misspellings, with what he meant).
 *
 * <p>Both engines are measured on the commands, because the shipped default is the rules and the model is one
 * switch away; one number would hide which of them is the one that fails.
 */
public class HisOwnTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static List<String[]> rows(String path) throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            if (line.trim().length() == 0 || line.startsWith("#")) continue;
            out.add(line.split("\t", -1));
        }
        return out;
    }

    /** The order the app runs: the parser decides first, and the model is asked only when it does not. */
    static String pipeline(IntentModel rules, String said) {
        Command c = CommandParser.parse(said);
        String t = "";
        if (c.type == Command.CALL || c.type == Command.DIAL) t = "CALL";
        else if (c.type == Command.OPEN_APP) {
            // an OPEN whose target is a capability is the torch/volume kind, which is what the taught set calls it
            // a capability command carries the capability id, and the taught set names each family separately
            if (ai.ingobia.voice.Utilities.isCapabilityId(c.target)) {
                if (c.target.startsWith("TORCH")) t = "TORCH";
                else if (c.target.startsWith("VOL")) t = "VOLUME";
                else t = "OPEN";        // the camera and the radios are taught as OPEN
            } else {
                t = "OPEN";
            }
        }
        else if (c.type == Command.WA_STATUS) t = "STATUS";
        else if (c.type == Command.WA_MESSAGE) t = "SEND";
        else if (c.type == Command.SEARCH_IN) t = "SEARCH";
        if (t.length() > 0) return t;
        String i = rules.classify(said, 1000L).intent;
        return i == null || i.length() == 0 ? "UNKNOWN" : i;
    }

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        Untrusted.load(new File("assets/untrusted.tsv"));
        AppNames names = AppNames.load("assets/apps.tsv", "assets/app-ambiguous.tsv");
        IntentModel rules = new IntentModel().seed(1000L);
        // the parser asks the same table the app does, so a bare app name is a command here too
        CommandParser.setAppNames(names);
        IngobiaModel model = IngobiaModel.load("assets/model.bin");

        // ---- the column that says we do not hurt him ----
        List<String[]> correct = rows("data/his-correct.tsv");
        int damaged = 0;
        List<String> damagedRows = new ArrayList<String>();
        for (int i = 0; i < correct.size(); i++) {
            String said = correct.get(i)[0];
            String got = e.correct(said);
            if (!got.equals(said)) {
                damaged++;
                damagedRows.add(said + " -> " + got);
            }
        }

        List<String[]> touched = rows("data/his-touched.tsv");
        int leaveRows = 0, leaveChanged = 0;
        for (int i = 0; i < touched.size(); i++) {
            if (touched.get(i).length < 3 || !"leave".equals(touched.get(i)[2].trim())) continue;
            leaveRows++;
            String said = touched.get(i)[0];
            String want = touched.get(i)[1].trim().length() > 0 ? touched.get(i)[1] : said;
            String got = e.correct(said);
            if (!got.equals(want)) {
                leaveChanged++;
                System.out.println("  CHANGED " + said + " -> " + got);
            }
        }

        // ---- the column that says we help him ----
        List<String[]> taught = rows("data/taught.tsv");
        int rulesRight = 0, modelRight = 0;
        Map<String, int[]> byIntent = new LinkedHashMap<String, int[]>();
        for (int i = 0; i < taught.size(); i++) {
            if (taught.get(i).length < 2) continue;
            String want = taught.get(i)[0].trim();
            String said = taught.get(i)[1].trim();
            String r = pipeline(rules, said);
            String m = model == null ? "" : model.classify(said).intent;
            if (want.equals(r)) rulesRight++;
            else System.out.println("  PIPELINE MISS " + said + " -> " + r + ", taught as " + want);
            if (want.equals(m)) modelRight++;
            int[] c = byIntent.get(want);
            if (c == null) { c = new int[3]; byIntent.put(want, c); }
            c[0]++;
            if (want.equals(r)) c[1]++;
            if (want.equals(m)) c[2]++;
        }

        List<String[]> seed = rows("data/apps-seed.tsv");
        int appRows = 0, appFound = 0;
        for (int i = 0; i < seed.size(); i++) {
            if (seed.get(i).length < 3) continue;
            String pkg = seed.get(i)[0].trim();
            String arabic = seed.get(i)[1].trim();
            if (pkg.length() == 0 || arabic.length() == 0) continue;
            appRows++;
            AppNames.Answer an = names.find(arabic);
            if (an.found() && pkg.equals(an.app.pkg)) appFound++;
        }

        List<String[]> examples = rows("data/his-examples.tsv");
        int exampleRows = 0, exampleFixed = 0, exampleGap = 0;
        for (int i = 0; i < examples.size(); i++) {
            if (examples.get(i).length < 2) continue;
            String heard = examples.get(i)[0];
            String meant = examples.get(i)[1];
            String where = examples.get(i).length > 2 ? examples.get(i)[2] : "";
            boolean knownGap = where.contains("known gap");
            String got = e.correct(heard);
            if (meant.startsWith("app:")) {
                String pkg = meant.substring(4);
                String last = got.contains(" ") ? got.substring(got.lastIndexOf(' ') + 1) : got;
                AppNames.Answer whole = names.find(got);
                AppNames.Answer tail = names.find(last);
                boolean hit = (whole.found() && pkg.equals(whole.app.pkg))
                        || (tail.found() && pkg.equals(tail.app.pkg));
                exampleRows++;
                if (hit) exampleFixed++;
                else if (knownGap) exampleGap++;
            } else {
                exampleRows++;
                if (got.equals(meant)) exampleFixed++;
                else if (knownGap) exampleGap++;
            }
        }

        // ---- the table, both columns labelled ----
        System.out.println();
        System.out.println("his own data, by kind  (14 December 2026)");
        System.out.println("  WE HURT HIM  (a sentence he said right comes back changed)");
        System.out.println("    his correct sentences          " + damaged + " of " + correct.size() + " changed");
        System.out.println("    his real messages marked leave " + leaveChanged + " of " + leaveRows + " changed");
        System.out.println("  WE HELP HIM");
        System.out.println("    his commands, the pipeline     " + rulesRight + " of " + taught.size() + " understood");
        System.out.println("    his commands, trained model    " + modelRight + " of " + taught.size() + " understood");
        for (Map.Entry<String, int[]> en : byIntent.entrySet()) {
            int[] c = en.getValue();
            System.out.println("      " + en.getKey() + "  pipeline " + c[1] + "/" + c[0] + "  model " + c[2] + "/" + c[0]);
        }
        System.out.println("    app names he would say         " + appFound + " of " + appRows + " resolved to a package");
        System.out.println("    his own misspellings           " + exampleFixed + " of " + exampleRows + " fixed"
                + (exampleGap > 0 ? "  (" + exampleGap + " known gap, not counted as fixed)" : ""));
        for (int i = 0; i < damagedRows.size(); i++) System.out.println("  DAMAGED " + damagedRows.get(i));

        // ---- what must hold, and only that ----
        t(damaged == 0, "no sentence he said correctly comes back changed");
        t(leaveChanged == 0, "no message of his that must be left alone is changed");
        t(correct.size() >= 65, "his correct set is still the full set: " + correct.size());
        t(taught.size() >= 172, "the taught commands are all measured: " + taught.size());
        t(appRows >= 30, "the app names are all measured: " + appRows);

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
