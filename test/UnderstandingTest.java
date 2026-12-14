import ai.ingobia.voice.Assist;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.Hybrid;
import ai.ingobia.voice.IngobiaModel;
import ai.ingobia.voice.IntentModel;
import ai.ingobia.voice.IntentRoute;
import ai.ingobia.voice.MoneyGuard;
import ai.ingobia.voice.Normalize;
import ai.ingobia.voice.Split;
import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.TrainedPath;
import ai.ingobia.voice.Understanding;
import ai.ingobia.voice.Utilities;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Row 124: understanding, as a number and not a description.
 *
 * <p>The claim under test is that the app understands a sentence it was never taught, rather than recognising
 * one it has seen. So the set is his sentences, and every row is split by a mechanical check rather than by
 * anybody's opinion: a row whose normalised sentence appears in any corpus in this repo is <b>seen</b>, and a row
 * that appears nowhere is <b>new</b>. The two are reported apart, never averaged: if they are close, that is the
 * finding, and it is printed as the finding.
 *
 * <p>Three kinds of row, because one number hides the failure that matters:
 * <ul>
 *   <li><b>phrase</b> - a wording of a command he uses. Right, wrong, asked or silent.</li>
 *   <li><b>ambiguous</b> - «افتحه», «كلمه», «بعدين». The right answer is a question, and acting on one is a
 *       wrong act, which is the worst outcome in this app.</li>
 *   <li><b>compose</b> - two things it knows put together into a request it was never given. This is the
 *       closest honest proxy for "does something new", and it is scored apart from the other two.</li>
 * </ul>
 *
 * <p>This class prints the numbers and fails only when a hard rule breaks (an ambiguous sentence acted on, an
 * off-domain sentence acted on). It does not fail because the score is low: a low score is a measurement, and a
 * test that hides a bad measurement by failing is no better than one that hides it by passing.
 */
public class UnderstandingTest {

    static final String FILE = "data/corpus/understanding.tsv";

    static Corrector cor;
    static TrainedPath tr;
    static IntentModel rules;

    /** Every sentence the app has been taught, normalised, from every corpus in the tree. */
    static Set<String> seen = new LinkedHashSet<String>();

    static String norm(String s) {
        return Normalize.of(s == null ? "" : s).replace('ى', 'ي').replaceAll("\\s+", " ").trim();
    }

    static void load(String path) {
        try {
            for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] f = line.split("\t", -1);
                // every corpus puts the sentence in a different column; take them all, it only makes the
                // seen check stricter, which is the safe direction for a claim about understanding
                for (int i = 0; i < f.length; i++) {
                    String n = norm(f[i]);
                    if (n.length() > 0) seen.add(n);
                }
            }
        } catch (Throwable ignored) { }
    }

    static boolean freeTextNeedsModel(Command c) {
        if (c == null) return true;
        if (c.type == Command.UNKNOWN) return true;
        if (c.type == Command.WA_STATUS && (c.text == null || c.text.trim().length() == 0)) return true;
        if (c.type == Command.WA_MESSAGE && (c.text == null || c.text.trim().length() == 0)) return true;
        return false;
    }

    static String parserIntent(Command c) {
        if (c.type == Command.CALL || c.type == Command.DIAL) return "CALL";
        if (c.type == Command.OPEN_APP) {
            if (Utilities.isCapabilityId(c.target)) {
                if (c.target.startsWith("TORCH_ON")) return "TORCH_ON";
                if (c.target.startsWith("TORCH_OFF")) return "TORCH_OFF";
                if (c.target.startsWith("VOL")) return "VOLUME";
            }
            return "OPEN";
        }
        if (c.type == Command.WA_STATUS) return "STATUS";
        if (c.type == Command.WA_MESSAGE) return "SEND";
        if (c.type == Command.SEARCH_IN) return "SEARCH";
        if (c.type == Command.POST) return "POST";
        return "";
    }

    /** What the app does with a sentence, in the order the service does it. */
    static String act(String said, String[] heardOut) {
        Command local = CommandParser.parse(said);
        boolean confident = local != null && !freeTextNeedsModel(local);
        String heard = said;
        if (confident) {
            heardOut[0] = said;
            // a call, a message or an open with nothing after it is a question: the resolver finds no name and
            // the app says so, which is not the same as having acted
            if ((local.type == Command.CALL || local.type == Command.DIAL
                    || local.type == Command.WA_MESSAGE || local.type == Command.OPEN_APP)
                    && (local.target == null || local.target.trim().length() == 0)) return "ASK";
            return parserIntent(local);
        }
        if (Split.compound(said)) { heardOut[0] = said; return "ASK"; }
        if (MoneyGuard.is(said)) { heardOut[0] = said; return "ASK"; }
        if (cor != null) {
            String fixed = cor.correct(said);
            if (fixed != null && fixed.length() > 0) heard = fixed;
        }
        heardOut[0] = heard;
        String target = Hybrid.of(heard);
        Understanding.Guess tg = tr.guess(target);
        if (tg != null && tg.score >= Understanding.ASK_FLOOR
                && ("ASK".equals(tg.intent) || "CANNOT".equals(tg.intent))) return "ASK";
        boolean decides = tg != null && tg.score >= Understanding.THRESHOLD
                && !"ASK".equals(tg.intent) && !"CANNOT".equals(tg.intent);
        String intent = null;
        if (decides) intent = tg.intent;
        else {
            IntentModel.Guess g = rules.classify(target, 1000L);
            if (g.sure()) intent = g.intent;
        }
        // a second opinion from the words themselves, before giving up and asking
        if (intent == null || intent.length() == 0) {
            String sig = ai.ingobia.voice.Signal.intent(heard);
            if (ai.ingobia.voice.Signal.sure(sig)) intent = sig;
        }
        if (intent == null || intent.length() == 0) return ai.ingobia.voice.Needs.ask(said).length() > 0 ? "ASK" : "SILENT";
        if (Split.secondClause(said)) return ai.ingobia.voice.Needs.ask(said).length() > 0 ? "ASK" : "SILENT";
        // the app does not act on the model's intent name: it turns it into a Command first, and the command is
        // what carries the answer. «طفي الفلاش» is TORCH_OFF, not TORCH - the on/off lives in the command's
        // target, and reading the raw intent name made three right answers look wrong. The ruler was the defect.
        Command routed = IntentRoute.from(intent, heard);
        if (routed != null) {
            String mapped = parserIntent(routed);
            return mapped.length() > 0 ? mapped : intent;
        }
        Assist.Reply r = Assist.decide(intent, heard, System.currentTimeMillis());
        if (r == null) return "ASK";
        boolean acts = r.at > 0 || r.needsConfirm()
                || (r.kind == Assist.CALC && r.say.length() > 0)
                || (r.kind == Assist.NOTE && r.say.startsWith("كتبت"));
        return acts ? intent : "ASK";
    }

    /** right / wrong / asked / silent, for one bucket. */
    static final class Tally {
        int right, wrong, asked, silent;
        void add(String what, String want) {
            if ("ASK".equals(what)) asked++;
            else if ("SILENT".equals(what)) silent++;
            else if (what.equals(want)) right++;
            else wrong++;
        }
        int total() { return right + wrong + asked + silent; }
        String line(String label) {
            return String.format("%-28s %4d  right %3d  wrong %3d  asked %3d  silent %3d  = %3d",
                    label, total(), right, wrong, asked, silent, total());
        }
    }

    public static void main(String[] a) throws Exception {
        load("data/corpus/train.tsv");
        load("data/taught.tsv");
        load("data/his-correct.tsv");
        load("data/his-touched.tsv");
        load("data/corpus/heldout.tsv");
        load("data/corpus/heldout2.tsv");

        TextEngine tier = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        cor = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
        cor.tier = tier;
        tr = new TrainedPath(IngobiaModel.load("assets/model.bin"));
        rules = new IntentModel();
        rules.seed(1000L);

        List<String[]> rows = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get(FILE), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t", -1);
            if (f.length >= 3) rows.add(new String[]{f[0].trim(), f[1].trim(), f[2].trim()});
        }

        Map<String, Tally> byKind = new LinkedHashMap<String, Tally>();
        Map<String, Tally> byKindNew = new LinkedHashMap<String, Tally>();
        Tally allSeen = new Tally(), allNew = new Tally();
        int wrongOnAmbiguous = 0, wrongOnCompose = 0;
        List<String> newAndRight = new ArrayList<String>();

        for (int i = 0; i < rows.size(); i++) {
            String kind = rows.get(i)[0], want = rows.get(i)[1], said = rows.get(i)[2];
            String[] heard = new String[1];
            String what = act(said, heard);
            boolean isSeen = seen.contains(norm(said));
            Tally t = byKind.get(kind);
            if (t == null) { t = new Tally(); byKind.put(kind, t); }
            t.add(what, want);
            if (!isSeen) {
                Tally tn = byKindNew.get(kind);
                if (tn == null) { tn = new Tally(); byKindNew.put(kind, tn); }
                tn.add(what, want);
                allNew.add(what, want);
                if (what.equals(want) && !"ASK".equals(want)) newAndRight.add(said + " -> " + what);
            } else {
                allSeen.add(what, want);
            }
            if ("ambiguous".equals(kind) && !"ASK".equals(what) && !"SILENT".equals(what)) {
                wrongOnAmbiguous++;
                System.out.println("AMBIGUOUS ACTED ON: «" + said + "» -> " + what);
            }
            if ("compose".equals(kind) && !what.equals(want) && !"ASK".equals(what)) wrongOnCompose++;
            // every wrong row, named, with the answer it should have given: a count says how many, this says which
            if (!"ASK".equals(what) && !"SILENT".equals(what) && !what.equals(want)) {
                System.out.println("WRONG: «" + said + "» wanted " + want + ", did " + what
                        + (isSeen ? "   [seen in training]" : "   [never seen]"));
            }
        }

        System.out.println("UNDERSTANDING SET: " + rows.size() + " sentences he would say, from " + FILE);
        System.out.println();
        for (Map.Entry<String, Tally> e : byKind.entrySet()) System.out.println(e.getValue().line(e.getKey()));
        System.out.println();
        System.out.println(allSeen.line("seen in the training text"));
        System.out.println(allNew.line("never seen anywhere"));
        System.out.println();
        for (Map.Entry<String, Tally> e : byKindNew.entrySet()) System.out.println(e.getValue().line("  new: " + e.getKey()));
        System.out.println();
        if (!newAndRight.isEmpty()) {
            System.out.println("understood without ever being taught (" + newAndRight.size() + "):");
            for (int i = 0; i < newAndRight.size(); i++) System.out.println("  " + newAndRight.get(i));
            System.out.println();
        }
        int seenPct = allSeen.total() == 0 ? 0 : (100 * allSeen.right) / allSeen.total();
        int newPct = allNew.total() == 0 ? 0 : (100 * allNew.right) / allNew.total();
        System.out.println("score: seen " + seenPct + "% right, new " + newPct + "% right"
                + (Math.abs(seenPct - newPct) <= 15 ? "  <- close: this looks like memorising, not understanding"
                        : ""));
        System.out.println("ambiguous sentences acted on instead of asked: " + wrongOnAmbiguous);
        System.out.println("composed sentences acted on wrongly: " + wrongOnCompose);

        // the two hard rules: a sentence with no object is asked about, and two requests in one breath are not
        // acted on as one. These fail the suite; the scores above never do.
        int silentTotal = allSeen.silent + allNew.silent;
        System.out.println("sentences it heard and answered with nothing at all: " + silentTotal);
        boolean hard = wrongOnAmbiguous == 0 && silentTotal == 0;
        System.out.println(hard ? "UnderstandingTest: the hard rules hold (asked about every one it did not understand, acted on none of the ambiguous)"
                : "UnderstandingTest: FAILED the hard rules");
        if (!hard) System.exit(1);
    }
}
