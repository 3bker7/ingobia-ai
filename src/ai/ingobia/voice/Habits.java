package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What he says often, learned from his own use so the loop gets shorter: the same words, resolved the
 * same way, without asking a model again. Pure data and pure rules, so the store can be tested without a
 * phone and inspected by him. It never authorises anything: a learned pattern still goes through the
 * confirmation gate, exactly like a fresh parse.
 */
public final class Habits {

    /** One learned pattern: the words, what they resolved to, and how sure the store is. */
    public static final class Entry {
        public final String said;     // normalised
        public final String verb;     // the command it resolved to, e.g. CALL
        public final String target;   // the resolved name or app
        public int uses;
        public long lastUsed;
        public boolean corrected;     // he corrected it once: it must not win again

        Entry(String said, String verb, String target, int uses, long lastUsed, boolean corrected) {
            this.said = said; this.verb = verb; this.target = target;
            this.uses = uses; this.lastUsed = lastUsed; this.corrected = corrected;
        }
    }

    public static final int CAP = 200;
    /** How many times a pattern must have worked before it may skip the model. */
    public static final int TRUSTED_USES = 2;

    public final List<Entry> entries = new ArrayList<Entry>();

    /** Learn from a confirmed, executed action. Nothing unconfirmed ever reaches this. */
    public void learn(String said, String verb, String target, long now) {
        String key = NameSlot.norm(said);
        if (key.length() == 0 || verb == null || verb.length() == 0) return;
        Entry e = find(key);
        if (e != null) {
            e.uses++;
            e.lastUsed = now;
            // a corrected pattern stays corrected: the correction decays it instead of keeping both
            return;
        }
        entries.add(new Entry(key, verb, target == null ? "" : target, 1, now, false));
        evict(now);
    }

    /** He corrected what the app did: the old entry decays and can no longer win on its own. */
    public void correct(String said) {
        Entry e = find(NameSlot.norm(said));
        if (e != null) e.corrected = true;
    }

    /** The learned answer for those words, or null when there is nothing trustworthy to reuse. */
    public Entry lookup(String said) {
        Entry e = find(NameSlot.norm(said));
        if (e == null || e.corrected || e.uses < TRUSTED_USES) return null;
        return e;
    }

    /** The raw entry for those words, corrected or not; the test and his own list need to see it. */
    public Entry find(String said) {
        String key = NameSlot.norm(said);
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).said.equals(key)) return entries.get(i);
        }
        return null;
    }

    /** Bounded: over the cap, the least used goes first, and the oldest breaks a tie. */
    private void evict(long now) {
        while (entries.size() > CAP) {
            int worst = 0;
            for (int i = 1; i < entries.size(); i++) {
                Entry a = entries.get(i), b = entries.get(worst);
                if (a.uses < b.uses || (a.uses == b.uses && a.lastUsed < b.lastUsed)) worst = i;
            }
            entries.remove(worst);
        }
    }

    public void clear() { entries.clear(); }

    public boolean remove(String said) {
        Entry e = find(NameSlot.norm(said));
        return e != null && entries.remove(e);
    }

    /** Storage: one line per entry, tabs inside a field removed, so it survives an app restart. */
    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (sb.length() > 0) sb.append('\n');
            sb.append(fix(e.said)).append('\t').append(fix(e.verb)).append('\t').append(fix(e.target))
              .append('\t').append(e.uses).append('\t').append(e.lastUsed).append('\t').append(e.corrected ? "1" : "0");
        }
        return sb.toString();
    }

    public static Habits decode(String text) {
        Habits h = new Habits();
        if (text == null) return h;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].length() == 0) continue;
            String[] f = lines[i].split("\t", -1);
            if (f.length < 6) continue;
            int uses;
            long last;
            try { uses = Integer.parseInt(f[3]); last = Long.parseLong(f[4]); }
            catch (Throwable t) { continue; }
            h.entries.add(new Entry(f[0], f[1], f[2], uses, last, "1".equals(f[5])));
        }
        return h;
    }

    private static String fix(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').trim();
    }
}
