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

    /** How well one contact name fits what was said. Pure: no Android, so it can be tested off device. */
    static int score(String contactName, String query, String rawQuery) {
        String name = ArabicText.normText(contactName);
        String q = ArabicText.normText(query).trim();
        if (name.length() == 0 || q.length() == 0) return 0;
        if (name.equals(q)) return 100;
        String[] words = name.split(" ");
        for (int i = 0; i < words.length; i++) if (words[i].equals(q)) return 92;
        if (name.startsWith(q)) return 85;
        if (name.contains(q)) return 70;
        if (ArabicText.near(name, q)) return 62;
        for (int i = 0; i < words.length; i++) if (ArabicText.near(words[i], q)) return 58;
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
        boolean choice = Pick.needsChoice(best, second);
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
