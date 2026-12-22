package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the app learned about him, in one place, with the newest answer winning.
 *
 * <p>Ahmed, 15 December: what it learned about him and about his apps lives in one permanent place, and when
 * something changes - an app's name, a way through a screen, a person's name - the new answer replaces the old one
 * instead of both being carried. A memory that keeps two answers for the same question is a memory that will act on
 * the wrong one.
 *
 * <p>A record is a kind, a key and a value: «app:whatsapp» is «واتساب», «person:محمود» is his number's owner,
 * «screen:com.whatsapp:status» is the way in. The newest record for a key is the only one kept.
 */
public final class Memory {

    /** One thing learned: what kind it is, what it is about, and what it says now. */
    public static final class Record {
        public final String kind;
        public final String key;
        public final String value;
        public final long at;
        public Record(String kind, String key, String value, long at) {
            this.kind = kind == null ? "" : kind;
            this.key = key == null ? "" : key;
            this.value = value == null ? "" : value;
            this.at = at;
        }
        public String line() { return kind + "\t" + key + "\t" + value + "\t" + at; }
    }

    private final List<Record> records = new ArrayList<Record>();

    /**
     * The same key with a new value replaces the old one: one answer per question, and it is the newest.
     *
     * <p>NEWEST BY THE TIME ON THE RECORD, NOT BY THE ORDER THE LINES ARRIVED. Reading a snapshot and then a log, or
     * a phone whose clock went back, or a write from another path, all put an older line last - and taking the last
     * line would let the older answer win, so the app forgets something it learned and nobody notices (main,
     * 22 December). A record with no time at all is the fallback: then the last line wins, because there is nothing
     * else to order them by.
     */
    public synchronized void put(String kind, String key, String value, long at) {
        String k = (kind == null ? "" : kind).trim(), id = (key == null ? "" : key).trim();
        if (k.length() == 0 || id.length() == 0) return;
        for (int i = records.size() - 1; i >= 0; i--) {
            Record r = records.get(i);
            if (!r.kind.equals(k) || !r.key.equals(id)) continue;
            // both have a time: the older one never replaces the newer one
            if (at > 0 && r.at > 0 && r.at > at) return;
            records.remove(i);
            break;
        }
        records.add(new Record(k, id, value, at));
    }

    /** What it says now, or "" when it never learned it. */
    public synchronized String get(String kind, String key) {
        String k = (kind == null ? "" : kind).trim(), id = (key == null ? "" : key).trim();
        for (int i = records.size() - 1; i >= 0; i--) {
            Record r = records.get(i);
            if (r.kind.equals(k) && r.key.equals(id)) return r.value;
        }
        return "";
    }

    public synchronized int size() { return records.size(); }

    public synchronized List<Record> all() { return new ArrayList<Record>(records); }

    /** Everything of one kind, newest first, so a caller can show what it knows about his apps or his people. */
    public synchronized List<Record> of(String kind) {
        List<Record> out = new ArrayList<Record>();
        for (int i = records.size() - 1; i >= 0; i--) if (records.get(i).kind.equals(kind)) out.add(records.get(i));
        return out;
    }

    /** What is saved, one record per line. */
    public synchronized String save() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < records.size(); i++) {
            if (b.length() > 0) b.append('\n');
            b.append(records.get(i).line());
        }
        return b.toString();
    }

    /** Reads back what was saved. A malformed line is dropped, never trusted. */
    public static Memory load(String text) {
        Memory m = new Memory();
        if (text == null) return m;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String[] f = lines[i].split("\t");
            if (f.length != 4) continue;
            long at = 0;
            try { at = Long.parseLong(f[3].trim()); } catch (Throwable ignored) { continue; }
            m.put(f[0], f[1], f[2], at);
        }
        return m;
    }

    /**
     * The same memory with a changed fact corrected: when he says a new name for an app or a person, the record is
     * replaced rather than added beside it. This is the one place that decides which answer is the current one.
     */
    public synchronized void correct(String kind, String key, String value, long at) {
        put(kind, key, value, at);
    }
}
