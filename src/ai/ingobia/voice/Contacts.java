package ai.ingobia.voice;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/** Contact lookup by spoken Arabic or English name. */
public final class Contacts {

    public static class P {
        public final String name;
        public final String number;
        public P(String n, String num) { name = n; number = num; }
    }

    /** One possible person and how well the spoken name fits him. */
    public static class Cand {
        public final P p;
        public final int score;
        public Cand(P p, int score) { this.p = p; this.score = score; }
    }

    private static List<P> cache;
    private static long cacheAt;

    /**
     * The contacts as they are right now, ignoring the two-minute cache. Used only where the number is about
     * to be dialled or messaged: the cache is fine for a suggestion, never for the act.
     */
    public static List<P> fresh(Context c) {
        cache = null;
        cacheAt = 0;
        return all(c);
    }

    public static List<P> all(Context c) {
        long now = System.currentTimeMillis();
        if (cache != null && now - cacheAt < 120000L) return cache;
        List<P> out = new ArrayList<P>();
        try {
            ContentResolver cr = c.getContentResolver();
            Cursor cur = cr.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                                 ContactsContract.CommonDataKinds.Phone.NUMBER},
                    null, null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC");
            if (cur != null) {
                while (cur.moveToNext() && out.size() < 5000) {
                    String n = cur.getString(0);
                    String num = cur.getString(1);
                    if (n != null && num != null && n.trim().length() > 0) out.add(new P(n, num));
                }
                cur.close();
            }
        } catch (Throwable ignored) { }
        cache = out;
        cacheAt = now;
        return out;
    }

    /**
     * The name for one number, by the phone's own index. A ring is a broadcast with a deadline, and reading
     * every contact in it is how the announcement arrives after the phone stopped ringing: one indexed
     * query answers the same question without touching the rest of his contacts.
     */
    public static String nameForNumber(Context c, String number) {
        if (number == null || number.trim().length() == 0) return "";
        try {
            android.net.Uri uri = android.net.Uri.withAppendedPath(
                    ContactsContract.PhoneLookup.CONTENT_FILTER_URI, android.net.Uri.encode(number.trim()));
            Cursor cur = c.getContentResolver().query(uri,
                    new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME}, null, null, null);
            if (cur != null) {
                try {
                    if (cur.moveToFirst()) {
                        String n = cur.getString(0);
                        return n == null ? "" : n.trim();
                    }
                } finally {
                    cur.close();
                }
            }
        } catch (Throwable ignored) { }
        return "";
    }

    /** The answer for one spoken name: the best person, whether he is certain, and everyone close. */
    public static class Match {
        public final P p;
        public final boolean ambiguous;
        public final List<Cand> options;
        public final int score;
        public final int second;
        public Match(P p, boolean ambiguous, List<Cand> options, int score, int second) {
            this.p = p; this.ambiguous = ambiguous; this.options = options;
            this.score = score; this.second = second;
        }
    }

    private static String digitsOnly(String number) {
        if (number == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < number.length(); i++) {
            char ch = number.charAt(i);
            if (ch >= '0' && ch <= '9') sb.append(ch);
            else if (ch >= '\u0660' && ch <= '\u0669') sb.append((char) ('0' + (ch - '\u0660')));
        }
        return sb.toString();
    }

    /** What a contact that carries the kinship word he said scores: a name he used, short of an exact match. */
    public static final int KIN_SCORE = 90;

    /** How well one contact name fits what was said. Pure: no Android, so it can be tested off device. */
    public static int score(String contactName, String query, String rawQuery) {
        // the name rules live in Names: no folding that merges two people, weighted edits, article forms
        int s = Names.score(contactName, query);
        // A KINSHIP WORD IS A NAME HE USES (main, 26 December): «كلم خالتي» and the contact saved as «خالتي هدى» are
        // one person. The word folds to the person it names (Kin), and a contact carrying that same word is that
        // person - the rest of the contact's name is the person inside it. Read before the name score is returned:
        // the letters gave «خالة» against «خالتي هدى» a partial score of 73, which is a guess at a word, not the
        // person he named.
        if (Kin.matches(contactName, query)) return Math.max(s, KIN_SCORE);
        if (s > 0) return s;
        if (rawQuery != null && Translit.same(contactName, rawQuery)) return 55;
        if (rawQuery != null) {
            String[] raw = contactName.split(" ");
            for (int i = 0; i < raw.length; i++) if (Translit.same(raw[i], rawQuery)) return 52;
        }
        return 0;
    }

    /** Everyone who could be the person asked for, best first, one entry per phone number. */
    public static List<Cand> rank(Context c, String query) {
        List<Cand> out = new ArrayList<Cand>();
        if (query == null) return out;
        String q = ArabicText.normText(query).trim();
        if (q.length() == 0) return out;
        // every name this app looks up is remembered, whether or not anyone answers to it: a name that
        // was searched for is a name that could end up in a log line, and the report has to take it out
        NameBook.add(query);
        LinkedHashMap<String, Cand> byNumber = new LinkedHashMap<String, Cand>();
        for (P p : all(c)) {
            int s = score(p.name, q, query);
            if (s < Pick.MIN) continue;
            String key = digitsOnly(p.number);
            if (key.length() == 0) key = ArabicText.normText(p.name);
            Cand prev = byNumber.get(key);
            if (prev == null || s > prev.score) byNumber.put(key, new Cand(p, s));
        }
        out.addAll(byNumber.values());
        // the names that came back are the ones a log line would use, so they are remembered too
        for (int i = 0; i < out.size() && i < 3; i++) NameBook.add(out.get(i).p.name);
        Collections.sort(out, new Comparator<Cand>() {
            public int compare(Cand a, Cand b) {
                if (a.score != b.score) return b.score - a.score;
                return a.p.name.compareTo(b.p.name);
            }
        });
        return out;
    }

    /** Best contact for a spoken name, refusing to guess between two people. */
    public static Match find2(Context c, String query) {
        List<Cand> list = rank(c, query);
        if (list.isEmpty()) return null;
        int best = list.get(0).score;
        int second = list.size() > 1 ? list.get(1).score : 0;
        boolean choice = Names.thinMargin(best, second);
        if (!choice && closeName(list.get(0).p.name, list)) choice = true;   // «بابا» heard as «ماما»
        return new Match(list.get(0).p, choice, list, best, second);
    }

    /** True when another person's name is one or two letters away: that is a guess, not a match. */
    static boolean closeName(String name, List<Cand> all) {
        String a = ArabicText.normText(name);
        for (int i = 1; i < all.size(); i++) {
            String b = ArabicText.normText(all.get(i).p.name);
            if (b.length() == 0) continue;
            if (ArabicText.lev(a, b) <= 2) return true;
        }
        return false;
    }

    public static P find(Context c, String query) {
        Match m = find2(c, query);
        return m == null || m.ambiguous ? null : m.p;
    }
}
