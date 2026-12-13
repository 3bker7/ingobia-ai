import ai.ingobia.voice.AskRule;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The ask rule, ported from the Python, with the four changes and their cost measured one at a time.
 *
 * Level 0 is the port exactly as the Python was measured. Levels 1 to 4 add one change each: a device noun
 * completes its own verb, a pronoun object on a call or send verb already said who, a named recipient counts on
 * its own, and the app's English command words are classified rather than questioned.
 *
 * Both sides are printed at every level, because a change that buys the taught set and costs the recall on the
 * sentences that really are incomplete is not a win.
 */
public final class AskRuleTest {

    public static void main(String[] args) throws Exception {
        AskRule.load(new File("assets/apps.tsv"), new File("assets/sections.tsv"));
        List<String[]> taught = rows("data/taught.tsv", true);
        List<String[]> held = rows("data/corpus/heldout.tsv", false);
        Set<String> action = new HashSet<String>(Arrays.asList("CALL", "SEND", "OPEN", "SEARCH", "TORCH",
                "VOLUME", "ALARM", "TIMER", "CALC", "NOTE", "REMIND", "CALENDAR", "STATUS"));
        List<String> askRows = new ArrayList<String>();
        List<String> clearRows = new ArrayList<String>();
        for (String[] r : held) {
            if (r.length < 3) {
                continue;
            }
            if ("ASK".equals(r[1])) {
                askRows.add(r[2]);
            } else if (action.contains(r[1]) && !r[0].startsWith("mangled")) {
                clearRows.add(r[2]);
            }
        }
        int[] taughtAsk = new int[5];
        int[] caught = new int[5];
        int[] falseAsk = new int[5];
        System.out.println("AskRuleTest: level  taught asks   ASK caught   false asks on clear");
        for (int lvl = 0; lvl <= 4; lvl++) {
            AskRule.level = lvl;
            for (String[] r : taught) {
                if (AskRule.needsAsk(r[1])) {
                    taughtAsk[lvl]++;
                }
            }
            for (String s : askRows) {
                if (AskRule.needsAsk(s)) {
                    caught[lvl]++;
                }
            }
            for (String s : clearRows) {
                if (AskRule.needsAsk(s)) {
                    falseAsk[lvl]++;
                }
            }
            System.out.println("  " + lvl + "  " + taughtAsk[lvl] + "/" + taught.size() + "   "
                    + caught[lvl] + "/" + askRows.size() + "   " + falseAsk[lvl] + "/" + clearRows.size());
        }
        int fails = 0;
        if (taughtAsk[0] != 61) {
            System.out.println("FAIL: the port asks " + taughtAsk[0] + " of the taught set, the Python asked 61");
            fails++;
        }
        if (caught[0] != 20) {
            System.out.println("FAIL: the port catches " + caught[0] + " of the held ASK rows, the Python caught 20");
            fails++;
        }
        for (int lvl = 1; lvl <= 4; lvl++) {
            if (caught[lvl] < caught[0]) {
                System.out.println("FAIL: level " + lvl + " catches fewer ASK rows than the port (" + caught[lvl] + ")");
                fails++;
            }
        }
        if (taughtAsk[4] > 46) {
            System.out.println("FAIL: the four changes leave " + taughtAsk[4] + " asks, measured 46");
            fails++;
        }
        if (falseAsk[4] > falseAsk[0]) {
            System.out.println("FAIL: the four changes add false asks (" + falseAsk[4] + " against " + falseAsk[0] + ")");
            fails++;
        }
        if (fails > 0) {
            System.out.println("FAILED " + fails);
            System.exit(1);
        }
        System.out.println("AskRuleTest: PASS");
    }

    private static List<String[]> rows(String path, boolean taught) throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        BufferedReader in = new BufferedReader(new FileReader(path));
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\t");
                if (p.length < 2) {
                    continue;
                }
                out.add(taught ? new String[] {p[0], p[1]}
                        : new String[] {p[0], p[1], p.length > 2 ? p[2] : ""});
            }
        } finally {
            in.close();
        }
        return out;
    }
}
