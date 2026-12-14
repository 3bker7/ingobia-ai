package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * «اكتب ملاحظة …» and «اقرا ملاحظاتي»: a small local store, on his phone only, never uploaded.
 * Plain text lines with a timestamp, bounded, so it survives a restart and cannot grow without limit.
 */
public final class Notes {

    /** An empty store, and the only way to make one besides decode. */
    public Notes() { }

    public static final int CAP = 100;

    public static final class Note {
        public final String text;
        public final long at;
        Note(String text, long at) { this.text = text; this.at = at; }
    }

    public final List<Note> notes = new ArrayList<Note>();

    /** Adds one note and keeps the store bounded: the oldest goes first. */
    public void add(String text, long now) {
        String t = text == null ? "" : text.replace('\n', ' ').replace('\t', ' ').trim();
        if (t.length() == 0) return;
        notes.add(new Note(t, now));
        while (notes.size() > CAP) notes.remove(0);
    }

    /** The last few, newest first, as the sentence to say back. */
    public String readBack(int howMany) {
        if (notes.isEmpty()) {
            return damaged > 0 ? "الملف فيه كلام مش قادر أقراه — مفيش ملاحظة سليمة فيه" : "مفيش ملاحظات محفوظة";
        }
        int n = Math.min(howMany, notes.size());
        StringBuilder sb = new StringBuilder(n == 1 ? "آخر ملاحظة: " : "آخر " + Calc.toArabicDigits(String.valueOf(n)) + " ملاحظات: ");
        for (int i = 0; i < n; i++) {
            Note note = notes.get(notes.size() - 1 - i);
            if (i > 0) sb.append("، و");
            sb.append(note.text);
        }
        return sb.toString();
    }

    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < notes.size(); i++) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(notes.get(i).at).append('\t').append(notes.get(i).text);
        }
        return sb.toString();
    }

    /**
     * How many lines of the file could not be read.
     *
     * A damaged line used to be dropped without a word, so a store with three notes and one unreadable line
     * looked exactly like a store with three notes. Now the count travels with the store and the sentence he
     * hears says that something could not be read: he is the only one who can tell us what it said.
     */
    public int damaged;

    public static Notes decode(String text) {
        Notes out = new Notes();
        if (text == null) return out;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].length() == 0) continue;
            int tab = lines[i].indexOf('\t');
            if (tab <= 0) { out.damaged++; continue; }
            try { out.notes.add(new Note(lines[i].substring(tab + 1), Long.parseLong(lines[i].substring(0, tab)))); }
            catch (Throwable ignored) { out.damaged++; }
        }
        return out;
    }
}
