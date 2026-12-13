import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.Untrusted;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The lexicon-trust change, measured rather than asserted by hand: the list, the work each entry does, and the
 * three things that must not move.
 *
 * <p>Before is the list cleared, which is the engine as it ships today. After is the list loaded. The only
 * difference between the two runs is the list.
 */
public class UntrustedTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static boolean arabic(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= 0x0600 && s.charAt(i) <= 0x06FF) return true;
        return false;
    }

    static String[] rows(String path) throws Exception {
        List<String> out = new ArrayList<String>();
        for (String l : Files.readAllLines(new File(path).toPath(), StandardCharsets.UTF_8)) {
            if (l.trim().length() == 0 || l.startsWith("#")) continue;
            out.add(l);
        }
        return out.toArray(new String[0]);
    }

    static int changed(TextEngine e, String path) throws Exception {
        int n = 0;
        for (String r : rows(path)) {
            String sent = null;
            for (String c : r.split("\t")) if (arabic(c)) { sent = c.trim(); break; }
            if (sent == null || sent.length() == 0) continue;
            if (!e.correct(sent).equals(sent)) n++;
        }
        return n;
    }

    /** heard, the sentence it should come out as. One row per entry on the list. */
    static final String[][] WORK = {
            {"افتح وتساب", "افتح واتساب"},
            {"افتح واتسب", "افتح واتساب"},
            {"افتح فيسبك", "افتح فيسبوك"},
            {"افتح يوتوب", "افتح يوتيوب"},
            {"افتح يتيوب", "افتح يوتيوب"},
            {"افتح واتسا", "افتح واتساب"},
            {"افتح واتسبا", "افتح واتساب"},
            {"افتحفيسبوك", "افتح فيسبوك"},
            {"ابعتواتس لمحمود", "ابعت واتس لمحمود"},
            {"كلممحمود", "كلم محمود"},
            // the phrase that made the first attempt worse: WhatsApp Business must stay one word. the last word
            // keeps his hamza now that his spelling survives a repair (see HisSpellingTest)
            {"ممكن تفتح وتساب بزنس قبل ما أنام", "ممكن تفتح واتساب بزنس قبل ما أنام"}
    };

    /** Real Egyptian words one letter away from other real words. The list must never grow to cover these. */
    static final String[] REAL = {"دلوقي", "تبعت", "وتنساش", "ومتنساش", "انهارده", "محتج", "كلهم", "الصت",
            "نبني", "صحلي", "النهارده", "سلام"};

    static final String[] GOLD = {"assets/heldout.tsv", "assets/unseen2.tsv", "assets/unseen3.tsv",
            "assets/unseen4.tsv", "assets/unseen5.tsv", "assets/unseen6.tsv", "assets/unseen7.tsv",
            "assets/unseen8.tsv", "assets/coverage-shaped.tsv", "assets/coverage-unseen.tsv"};

    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        File list = new File("assets/untrusted.tsv");

        Untrusted.clear();
        t(!Untrusted.has("وتساب"), "with no list loaded nothing is untrusted: the engine is as it ships");
        int[] before = new int[GOLD.length];
        for (int i = 0; i < GOLD.length; i++) before[i] = changed(e, GOLD[i]);

        Untrusted.load(list);
        // the list grew from ten to eleven when the count gate moved to greater-than-zero: «الخر» is a word the
        // corpus only knows because our damage put it there, and his own example «صباح الخر» must still repair
        t(Untrusted.size() == 11, "the list has eleven entries: " + Untrusted.size());
        t(Untrusted.has("وتساب") && Untrusted.has("كلممحمود"), "a listed token is untrusted after the load");
        t(!Untrusted.has("دلوقي"), "a word that is merely rare is not on the list");

        // every entry was trusted by the gate (count >= 3) and now gets repaired
        for (String[] w : WORK) {
            String tok = w[0].split(" ")[0];
            Untrusted.clear();
            String was = e.correct(w[0]);
            Untrusted.load(list);
            String now = e.correct(w[0]);
            t(now.equals(w[1]), "after: «" + w[0] + "» -> «" + now + "»");
            t(!was.equals(w[1]), "before: «" + w[0] + "» was left as «" + was + "», so this entry does work");
            if (tok.length() > 0) {
                int c = e.count(tok);
                if (c > 0) t(c >= TextEngine.MIN, "the gate was the blocker for «" + tok + "» (count " + c + ")");
            }
        }

        // the three things that must not move
        Untrusted.clear();
        int hisBefore = 0, hisTotal = 0, meantUntouched = 0, meantTotal = 0;
        for (String r : rows("data/his-examples.tsv")) {
            String[] p = r.split("\t");
            if (p.length < 2) continue;
            String out = e.correct(p[0].trim());
            hisTotal++;
            if (p[1].trim().startsWith("app:") ? out.indexOf("واتساب") >= 0 : out.equals(p[1].trim())) hisBefore++;
            if (!p[1].trim().startsWith("app:")) {
                meantTotal++;
                if (e.correct(p[1].trim()).equals(p[1].trim())) meantUntouched++;
            }
        }
        Untrusted.load(list);
        int hisAfter = 0;
        for (String r : rows("data/his-examples.tsv")) {
            String[] p = r.split("\t");
            if (p.length < 2) continue;
            String out = e.correct(p[0].trim());
            if (p[1].trim().startsWith("app:") ? out.indexOf("واتساب") >= 0 : out.equals(p[1].trim())) hisAfter++;
        }
        t(hisAfter >= hisBefore, "his own examples do not get worse: " + hisBefore + " -> " + hisAfter
                + " of " + hisTotal);
        t(meantUntouched == meantTotal, "his own correct sentences are untouched: " + meantUntouched + " of "
                + meantTotal);

        int worse = 0;
        for (int i = 0; i < GOLD.length; i++) {
            int now = changed(e, GOLD[i]);
            t(now <= before[i], "a correct set is not rewritten more than before: " + GOLD[i]
                    + " " + before[i] + " -> " + now);
            if (now > before[i]) worse++;
        }
        t(worse == 0, "no gold set got worse");

        // the guard on the list itself: real words one letter from other real words come through untouched
        for (String w : REAL) {
            String out = e.correct(w);
            t(out.equals(w), "a real word is left alone: «" + w + "» (count " + e.count(w) + ")");
        }

        // and the list is a file with a reason on every line
        int entries = 0, withReason = 0;
        for (String l : Files.readAllLines(list.toPath(), StandardCharsets.UTF_8)) {
            if (l.trim().length() == 0 || l.startsWith("#")) continue;
            entries++;
            if (l.indexOf('\t') > 0 && l.substring(l.indexOf('\t') + 1).trim().length() > 10) withReason++;
        }
        t(entries == 11 && withReason == entries, "every entry says why it is there: " + withReason + " of " + entries);

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
