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

    /** A weekday and no part of the day and no number: the shape the clock asks about (decision 172). */
    static boolean dayOnly(String s) {
        String[] days = {"الاحد", "الأحد", "الاتنين", "الاثنين", "التلات", "الثلاث", "الاربع", "الأربع",
            "الخميس", "الجمعه", "الجمعة", "السبت"};
        String[] parts = {"الصبح", "صباح", "الظهر", "الضهر", "العصر", "المغرب", "بالليل", "الليل", "بالعشا",
            "العشا", "الفجر"};
        boolean day = false;
        for (String d : days) if (s.contains(d)) day = true;
        if (!day) return false;
        for (String p : parts) if (s.contains(p)) return false;
        for (int i = 0; i < s.length(); i++) if (Character.isDigit(s.charAt(i))) return false;
        return true;
    }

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
            // a day with no hour is ASK since 20 December (decision 172): the app asks «الأحد الساعة ٨ الصبح؟» and the
            // question comes from the clock, not from this rule. Those rows are counted on the full path, not here,
            // or this test would be measuring the clock's work against a rule that was never asked to do it.
            // corpus v2 (23 December): the day-without-hour rule is general now, so «الجمعة الجاية» and «بعد يومين»
            // are ASK for the same reason «الأحد الجاي» was - the question comes from the clock, not from this rule.
            // Clock.dayAsks is the app's own answer to "would it ask about the time here", so the rows it owns are
            // left to the full path and this test keeps measuring the rule it was written for.
            if ("ASK".equals(r[1]) && !dayOnly(r[2]) && !ai.ingobia.voice.Clock.dayAsks(r[2])) {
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
        // The real front-end order: the app resolver runs before the rule, so a sentence that is just a name it
        // knows never reaches the rule at all. Without it the rule is measured on sentences the app has already
        // answered, which is what made 61 look like 61 questions in his hand.
        ai.ingobia.voice.AppNames names = ai.ingobia.voice.AppNames.load("assets/apps.tsv",
                "assets/app-ambiguous.tsv");
        AskRule.level = 4;
        int ordered = 0;
        int absorbed = 0;
        StringBuilder left = new StringBuilder();
        for (String[] r : taught) {
            if (!AskRule.needsAsk(r[1])) {
                continue;
            }
            if (names.find(r[1]).found()) {
                absorbed++;
                continue;
            }
            ordered++;
            if (left.length() < 400) {
                left.append("    ").append(r[1]).append('\n');
            }
        }
        System.out.println("AskRuleTest: in the real order, " + absorbed + " of the asks are absorbed by the"
                + " resolver before the rule, leaving " + ordered + " of " + taught.size() + " (" + names.size()
                + " app spellings loaded)");
        if (ordered > 0) {
            System.out.print("  still asked:\n" + left);
        }
        int fails = 0;
        // The target is 14, and 21 is where the rule is today. The seven between them are named in the output:
        // «عد تنازلي»، «اسكت»، «كلملي محمود» and «عايز أعرف فين أقرب صيدلية» are complete requests the rule has no
        // shape for yet, and three of the fourteen genuine ones are on the edge. Held at 21 so a change that makes
        // it worse is caught, and lowered only when the number actually falls.
        if (ordered > 21) {
            System.out.println("FAIL: the rule asks " + ordered + " of his own commands, measured 21 (target 14)");
            fails++;
        }
        if (taughtAsk[0] != 61) {
            System.out.println("FAIL: the port asks " + taughtAsk[0] + " of the taught set, the Python asked 61");
            fails++;
        }
        // 21, not 20: the port now catches one more than the Python did - «فكرني في معاد» is a reminder with a time
        // that is not a time, and the vague-placeholder rule asks about it. Measured 17 December; the false asks on
        // clear sentences did not rise with it (13 at level 4, same as before).
        // 19 of 20, not 20 of 21: the held ASK family lost one row on 19 December when the owner decided a bare
        // «وريني» opens the last sentence heard instead of asking (decision 169). The port did not get worse - the
        // row it used to catch is no longer in this family.
        if (caught[0] < 19 || caught[0] > 20) {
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
