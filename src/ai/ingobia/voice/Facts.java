package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * «افتكر إن …» and «فاكر إيه عن …»: what he told the app to keep, and the answer when he asks again.
 *
 * <p>Ahmed, 16 December: the app should carry what he told it, not only what it learned about his phone. A fact is
 * his own words, kept on his phone only, newest wins for the same words, and bounded so it cannot grow forever.
 * When he asks about something the app has nothing on, it says that - an empty answer is a sentence, not silence.
 */
public final class Facts {

    public static final int CAP = 200;

    public static final class Fact {
        public final String text;
        public final long at;
        public Fact(String text, long at) {
            this.text = text == null ? "" : text;
            this.at = at;
        }
    }

    public final List<Fact> facts = new ArrayList<Fact>();

    /** The verbs that put a fact in, longest first so the shorter ones never eat the longer. */
    static final String[] PUT = {"افتكر ان", "افتكر إن", "خليك فاكر ان", "خليك فاكر إن", "احفظ ان", "احفظ إن",
            "سجل ان", "سجل إن", "افتكر", "خليك فاكر", "احفظ", "سجل"};

    /** The fact itself, with the verb taken off; "" when he said the verb and nothing after it. */
    public static String body(String said) {
        String t = clean(said);
        if (t.length() == 0) return "";
        String n = NameSlot.norm(Normalize.of(t));
        for (int i = 0; i < PUT.length; i++) {
            String v = NameSlot.norm(Normalize.of(PUT[i]));
            if (!n.startsWith(v)) continue;
            String rest = t.substring(Math.min(t.length(), PUT[i].length())).trim();
            // the normaliser may fold letters the raw sentence keeps, so the cut is redone on the raw words
            if (rest.length() == 0 || n.length() == v.length()) {
                String[] w = t.split("\\s+");
                int take = PUT[i].split("\\s+").length;
                StringBuilder sb = new StringBuilder();
                for (int j = take; j < w.length; j++) { if (sb.length() > 0) sb.append(' '); sb.append(w[j]); }
                rest = sb.toString().trim();
            }
            rest = rest.replaceFirst("^(إن|ان|أن)\\s+", "").trim();
            return rest;
        }
        return "";
    }

    /** What he asked about: the words after «عن», or "" when he did not name anything. */
    public static String topic(String said) {
        String t = clean(said);
        String[] w = t.split("\\s+");
        for (int i = 0; i < w.length; i++) {
            String x = NameSlot.norm(Normalize.of(w[i]));
            if (!x.equals("عن") && !x.equals("على") && !x.equals("علي")) continue;
            StringBuilder sb = new StringBuilder();
            for (int j = i + 1; j < w.length; j++) { if (sb.length() > 0) sb.append(' '); sb.append(w[j]); }
            return sb.toString().trim();
        }
        return "";
    }

    /** Keeps the fact, newest wins for the same words, oldest dropped past the cap. */
    public void remember(String text, long now) {
        String t = clean(text);
        if (t.length() == 0) return;
        String key = NameSlot.norm(Normalize.of(t));
        for (int i = facts.size() - 1; i >= 0; i--) {
            if (NameSlot.norm(Normalize.of(facts.get(i).text)).equals(key)) facts.remove(i);
        }
        facts.add(new Fact(t, now));
        while (facts.size() > CAP) facts.remove(0);
    }

    /**
     * The newest fact about what he asked, or "" when nothing carries his words.
     *
     * <p>A match is every word of the question being in the fact as a whole word: «شقة» is not inside «شقتين».
     */
    public String recall(String topic) {
        String q = clean(topic);
        if (q.length() == 0) return "";
        String[] want = NameSlot.norm(Normalize.of(q)).split("\\s+");
        for (int i = facts.size() - 1; i >= 0; i--) {
            String have = " " + NameSlot.norm(Normalize.of(facts.get(i).text)) + " ";
            boolean all = true;
            for (int j = 0; j < want.length; j++) {
                if (want[j].length() == 0) continue;
                if (!have.contains(" " + want[j] + " ")) { all = false; break; }
            }
            if (all) return facts.get(i).text;
        }
        return "";
    }

    /** Everything kept, newest first, at most {@code most} lines. */
    public List<String> recent(int most) {
        List<String> out = new ArrayList<String>();
        int n = Math.min(most, facts.size());
        for (int i = 0; i < n; i++) out.add(facts.get(facts.size() - 1 - i).text);
        return out;
    }

    public boolean empty() { return facts.isEmpty(); }

    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < facts.size(); i++) {
            sb.append(facts.get(i).at).append('\t').append(facts.get(i).text.replace('\t', ' ')).append('\n');
        }
        return sb.toString();
    }

    public static Facts decode(String text) {
        Facts f = new Facts();
        if (text == null) return f;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().length() == 0) continue;
            int tab = lines[i].indexOf('\t');
            if (tab <= 0) continue;
            long at = 0L;
            try { at = Long.parseLong(lines[i].substring(0, tab).trim()); } catch (Throwable ignored) { }
            f.facts.add(new Fact(lines[i].substring(tab + 1).trim(), at));
        }
        return f;
    }

    /** What he hears when it was kept, and when it was not. */
    public static String kept(String body) { return "حفظت: " + clean(body); }
    public static String nothingToKeep() { return "افتكر إيه؟"; }
    public static String notSaved() { return "مش عارف أحفظ — جرب تاني"; }
    public static String about(String topic, String fact) {
        return "فاكر عن " + clean(topic) + ": " + fact;
    }
    public static String nothingAbout(String topic) { return "مفيش حاجة محفوظة عن " + clean(topic); }
    public static String nothingKept() { return "مفيش حاجة محفوظة عندي لسه"; }

    /**
     * What «امسح كل اللي اتعلمه» says about his own memories: how many went, and when they could not be removed
     * that is said too - a button that promises to erase everything and leaves his words behind is a broken promise.
     */
    public static String erased(int count) {
        if (count < 0) return "الشاشات والدروس والموديل اتمسحوا، بس مش قادر أمسح الذكريات — جرب تاني";
        if (count == 0) return "اتمسح: الشاشات والدروس والموديل — ومفيش ذكريات كانت محفوظة";
        return "اتمسح: الشاشات والدروس والموديل، و" + count + " حاجة كنت قايلها";
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\n', ' ').replace('\t', ' ').trim().replaceAll("\\s+", " ");
    }
}
