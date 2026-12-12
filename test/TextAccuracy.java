// not a suite test: a measurement: it prints accuracy on a set by hand, asserts nothing
import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.IngobiaModel;
import ai.ingobia.voice.TextEngine;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * What the text engine actually buys, on the sentences we have: the fresh sets, the way he speaks, and three
 * kinds of damage we inflict on them ourselves.
 *
 * <p>Honest about what the damage is: these are not recordings of a recogniser mishearing him. They are
 * deterministic single-character faults, so the repair numbers below are a floor on nothing and a ceiling on
 * nothing; they compare two engines on identical input, which is what they are for.
 */
public class TextAccuracy {

    static List<String[]> load(String path) throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t");
            if (f.length < 2) continue;
            out.add(new String[]{f[1].trim(), f[0].trim()});   // sentence, intent
        }
        return out;
    }

    /** One character lost inside the longest word. */
    static String drop(String s) {
        String[] t = s.split(" ");
        int k = longest(t);
        if (t[k].length() < 3) return s;
        int at = t[k].length() / 2;
        t[k] = t[k].substring(0, at) + t[k].substring(at + 1);
        return join(t);
    }

    /** Two adjacent characters swapped inside the longest word. */
    static String swap(String s) {
        String[] t = s.split(" ");
        int k = longest(t);
        if (t[k].length() < 4) return s;
        int at = t[k].length() / 2 - 1;
        t[k] = t[k].substring(0, at) + t[k].charAt(at + 1) + t[k].charAt(at) + t[k].substring(at + 2);
        return join(t);
    }

    /** A letter doubled, the way a fast recogniser stutters. */
    static String stutter(String s) {
        String[] t = s.split(" ");
        int k = longest(t);
        if (t[k].length() < 3) return s;
        int at = t[k].length() / 2;
        t[k] = t[k].substring(0, at) + t[k].charAt(at) + t[k].substring(at);
        return join(t);
    }

    static int longest(String[] t) {
        int k = 0;
        for (int i = 1; i < t.length; i++) if (t[i].length() > t[k].length()) k = i;
        return k;
    }

    static String join(String[] t) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length; i++) { if (i > 0) b.append(' '); b.append(t[i]); }
        return b.toString();
    }

    public static void main(String[] a) throws Exception {
        IngobiaModel model = IngobiaModel.load("assets/model.bin");
        Corrector flat = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
        TextEngine tier = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");

        List<String[]> set = new ArrayList<String[]>();
        set.addAll(load("assets/unseen8.tsv"));
        set.addAll(load("assets/heldout.tsv"));
        System.out.println("sentences: " + set.size() + " (unseen8 + heldout, both labelled)");

        int cleanRightRaw = 0, cleanRightFlat = 0, cleanRightTier = 0;
        int changedCleanFlat = 0, changedCleanTier = 0;
        for (int i = 0; i < set.size(); i++) {
            String s = set.get(i)[0], want = set.get(i)[1];
            if (want.equals(intent(model, s))) cleanRightRaw++;
            String f = flat.correct(s), t = tier.correct(s);
            if (!f.equals(s)) changedCleanFlat++;
            if (!t.equals(s)) changedCleanTier++;
            if (want.equals(intent(model, f))) cleanRightFlat++;
            if (want.equals(intent(model, t))) cleanRightTier++;
        }
        System.out.println();
        System.out.println("on clean text, intent right:  raw " + cleanRightRaw + "/" + set.size()
                + "  flat " + cleanRightFlat + "/" + set.size() + "  tiered " + cleanRightTier + "/" + set.size());
        System.out.println("clean sentences the corrector rewrote:  flat " + changedCleanFlat
                + "  tiered " + changedCleanTier);

        String[] kinds = {"drop", "swap", "stutter"};
        for (int k = 0; k < kinds.length; k++) {
            int restoredFlat = 0, restoredTier = 0, intentFlat = 0, intentTier = 0, intentRaw = 0;
            for (int i = 0; i < set.size(); i++) {
                String s = set.get(i)[0], want = set.get(i)[1];
                String hurt = kinds[k].equals("drop") ? drop(s) : kinds[k].equals("swap") ? swap(s) : stutter(s);
                if (hurt.equals(s)) { restoredFlat++; restoredTier++; intentFlat++; intentTier++; intentRaw++; continue; }
                if (want.equals(intent(model, hurt))) intentRaw++;
                String f = flat.correct(hurt), t = tier.correct(hurt);
                if (f.equals(s)) restoredFlat++;
                if (t.equals(s)) restoredTier++;
                if (want.equals(intent(model, f))) intentFlat++;
                if (want.equals(intent(model, t))) intentTier++;
            }
            System.out.println();
            System.out.println("damage: " + kinds[k]);
            System.out.println("  restored exactly:      flat " + restoredFlat + "  tiered " + restoredTier
                    + "  of " + set.size());
            System.out.println("  intent right after it: raw " + intentRaw + "  flat " + intentFlat
                    + "  tiered " + intentTier + "  of " + set.size());
        }
    }

    static String intent(IngobiaModel m, String s) {
        IngobiaModel.Guess g = m.classify(s);
        return g == null ? "?" : g.intent;
    }
}
