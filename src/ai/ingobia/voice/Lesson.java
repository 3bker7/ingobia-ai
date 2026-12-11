package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What the app has learned from its own work, and how much it still trusts it: one entry per phrase,
 * holding the intent it produced, the target it resolved to, and the screen it acted on.
 *
 * The rules it keeps: a success teaches exactly one entry and strengthens it; a correction decays the
 * entry that was wrong and strengthens the one he meant, so the old one loses rather than disappearing;
 * a failure is kept with its reason; and a self-review may only MARK an entry stale, never delete it.
 *
 * There is deliberately no method here that presses, types or opens anything. This class is memory and
 * nothing else, so the review path cannot act by construction.
 */
public final class Lesson {

    public static final int FRESH = 0, DECAYED = 1, STALE = 2;

    /** A decayed entry has lost this share of its weight; a corrected one loses more. */
    public static final double DECAY = 0.5;
    /** An entry that has not worked in this long is a candidate for the review to mark stale. */
    public static final long STALE_AFTER_MS = 30L * 24 * 60 * 60 * 1000;

    public static final class Entry {
        public final String phrase;      // normalised, so the same request is one entry
        public String intent = "";
        public String target = "";
        public String screen = "";       // the signature of the screen it acted on, when there was one
        public String app = "";          // the package it was learned in, so a review can check just that app
        public int hits;
        public int misses;
        public int state = FRESH;
        public String reason = "";       // the last failure's own words
        public long lastAt;

        Entry(String phrase) { this.phrase = phrase == null ? "" : phrase; }

        public double weight() {
            if (state == DECAYED) return hits * DECAY;
            if (state == STALE) return 0;
            return hits;
        }
    }

    public final List<Entry> entries = new ArrayList<Entry>();

    public Lesson() { }

    /** Exactly one entry per phrase: a repeated success strengthens the entry instead of adding one. */
    public Entry success(String phrase, String intent, String target, String screen, long now) {
        return success(phrase, intent, target, screen, "", now);
    }

    public Entry success(String phrase, String intent, String target, String screen, String app, long now) {
        String p = key(phrase);
        if (p.length() == 0) return null;
        Entry e = find(p);
        if (e == null) { e = new Entry(p); entries.add(e); }
        e.intent = intent == null ? "" : intent;
        if (target != null && target.length() > 0) e.target = target;
        if (screen != null && screen.length() > 0) e.screen = screen;
        if (app != null && app.length() > 0) e.app = app;
        e.hits++;
        e.state = FRESH;
        e.reason = "";
        e.lastAt = now;
        return e;
    }

    /** A failure is kept with its reason, and it costs the entry some of its weight. */
    public Entry failure(String phrase, String reason, long now) {
        String p = key(phrase);
        if (p.length() == 0) return null;
        Entry e = find(p);
        if (e == null) { e = new Entry(p); entries.add(e); }
        e.misses++;
        e.reason = reason == null ? "" : reason;
        e.lastAt = now;
        if (e.hits == 0 || e.misses > e.hits) e.state = DECAYED;
        return e;
    }

    /**
     * He corrected it: the entry that was wrong decays at once and the right one takes over. The old one
     * is kept, decayed, so the log can show what it used to believe.
     */
    public Entry correction(String phrase, String rightIntent, long now) {
        String p = key(phrase);
        if (p.length() == 0) return null;
        Entry e = find(p);
        if (e == null) return success(p, rightIntent, "", "", now);
        if (!rightIntent.equals(e.intent)) e.state = DECAYED;
        e.intent = rightIntent;
        e.hits = Math.max(1, (int) Math.round(e.hits * DECAY));
        e.lastAt = now;
        return e;
    }

    /**
     * The self-review: it may only mark. An entry is marked STALE when its app is gone, or when none of
     * the labels it was learned from is on the screen any more, or when it has not worked for a month.
     * It never deletes, and it never presses: it takes facts, it returns marks.
     */
    public int review(boolean appInstalled, List<String> labelsOnScreen, long now) {
        int marked = 0;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (e.state == STALE) continue;
            boolean stale = false;
            if (!appInstalled) stale = true;
            else if (labelsOnScreen != null && labelsOnScreen.size() > 0 && !anyLabelStillThere(e, labelsOnScreen)) stale = true;
            else if (e.lastAt > 0 && now - e.lastAt > STALE_AFTER_MS) stale = true;
            if (stale) { e.state = STALE; marked++; }
        }
        return marked;
    }

    /**
     * The per-label check, for one app only: an entry is marked stale when the label it was learned from is
     * not on the screen he is looking at now. It marks and never deletes, and it cannot touch another app's
     * entries, so a screen from one app can never mark another app's lessons.
     */
    public int reviewApp(String app, java.util.List<String> labelsOnScreen, long now) {
        if (app == null || app.length() == 0 || labelsOnScreen == null || labelsOnScreen.isEmpty()) return 0;
        int marked = 0;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (e.state == STALE || !app.equals(e.app)) continue;
            if (!anyLabelStillThere(e, labelsOnScreen)) { e.state = STALE; marked++; }
        }
        return marked;
    }

    /** A label is still there when the screen still says what the entry was learned from. */
    private boolean anyLabelStillThere(Entry e, List<String> labels) {
        String want = NameSlot.norm(Normalize.of(e.target));
        if (want.length() == 0) return true;      // nothing to compare: the review does not guess
        for (int i = 0; i < labels.size(); i++) {
            if (NameSlot.norm(Normalize.of(labels.get(i))).contains(want)) return true;
        }
        return false;
    }

    /** The entry that should answer this phrase: the strongest fresh one, never a stale one. */
    public Entry best(String phrase) {
        String p = key(phrase);
        Entry best = null;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (!e.phrase.equals(p)) continue;
            if (e.state == STALE) continue;
            if (best == null || e.weight() > best.weight()) best = e;
        }
        return best;
    }

    public int count() { return entries.size(); }

    public void wipe() { entries.clear(); }

    public Entry find(String phraseKey) {
        String p = key(phraseKey);
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).phrase.equals(p)) return entries.get(i);
        return null;
    }

    static String key(String phrase) {
        return NameSlot.norm(Normalize.of(phrase == null ? "" : phrase)).trim();
    }

    public static String stateName(int state) {
        if (state == DECAYED) return "DECAYED";
        if (state == STALE) return "STALE";
        return "FRESH";
    }

    // ---- storage: one line per entry, tabs and newlines flattened ----

    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (sb.length() > 0) sb.append('\n');
            sb.append(fix(e.phrase)).append('\t').append(fix(e.intent)).append('\t')
              .append(fix(e.target)).append('\t').append(fix(e.screen)).append('\t')
              .append(e.hits).append('\t').append(e.misses).append('\t')
              .append(e.state).append('\t').append(e.lastAt).append('\t').append(fix(e.reason))
              .append('\t').append(fix(e.app));
        }
        return sb.toString();
    }

    public static Lesson decode(String text) {
        Lesson l = new Lesson();
        if (text == null) return l;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].length() == 0) continue;
            String[] f = lines[i].split("\t", -1);
            if (f.length < 9) continue;
            Entry e = new Entry(f[0]);
            e.intent = f[1];
            e.target = f[2];
            e.screen = f[3];
            try { e.hits = Integer.parseInt(f[4]); } catch (Throwable ignored) { }
            try { e.misses = Integer.parseInt(f[5]); } catch (Throwable ignored) { }
            try { e.state = Integer.parseInt(f[6]); } catch (Throwable ignored) { }
            try { e.lastAt = Long.parseLong(f[7]); } catch (Throwable ignored) { }
            e.reason = f[8];
            if (f.length > 9) e.app = f[9];
            l.entries.add(e);
        }
        return l;
    }

    private static String fix(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').trim();
    }
}
