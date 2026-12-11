package ai.ingobia.voice;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract;

import java.util.ArrayList;
import java.util.List;

/** Contact lookup by spoken Arabic or English name. */
public final class Contacts {

    public static class P {
        public final String name;
        public final String number;
        public P(String n, String num) { name = n; number = num; }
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

    public static class Match {
        public final P p;
        public final boolean ambiguous;
        public final String other;
        public final int score;
        public Match(P p, boolean ambiguous, String other, int score) {
            this.p = p; this.ambiguous = ambiguous; this.other = other; this.score = score;
        }
    }

    /** Best contact for a spoken name, in Arabic or Latin spelling, refusing to guess between two people. */
    public static Match find2(Context c, String query) {
        if (query == null) return null;
        String q = ArabicText.normText(query).trim();
        if (q.length() == 0) return null;
        P best = null;
        int bestScore = 0;
        String bestName = null;
        P second = null;
        for (P p : all(c)) {
            String name = ArabicText.normText(p.name);
            if (name.length() == 0) continue;
            int score = 0;
            if (name.equals(q)) {
                score = 100;
            } else {
                String[] words = name.split(" ");
                for (int i = 0; i < words.length; i++) {
                    if (words[i].equals(q)) { score = 92; break; }
                }
                if (score == 0 && name.startsWith(q)) score = 85;
                if (score == 0 && name.contains(q)) score = 70;
                if (score == 0 && ArabicText.near(name, q)) score = 62;
                if (score == 0) {
                    for (int i = 0; i < words.length; i++) {
                        if (ArabicText.near(words[i], q)) { score = 58; break; }
                    }
                }
                if (score == 0 && Translit.same(p.name, query)) score = 55;
                if (score == 0) {
                    String[] words2 = p.name.split(" ");
                    for (int i = 0; i < words2.length; i++) {
                        if (Translit.same(words2[i], query)) { score = 52; break; }
                    }
                }
            }
            if (score > bestScore) {
                second = best;
                bestScore = score;
                best = p;
                bestName = p.name;
            } else if (score == bestScore && score >= 52 && best != null && !p.number.equals(best.number)) {
                second = p;
            }
        }
        if (bestScore < 52) return null;
        boolean ambiguous = second != null && bestScore < 85;
        return new Match(best, ambiguous, ambiguous ? second.name : null, bestScore);
    }

    public static P find(Context c, String query) {
        Match m = find2(c, query);
        return m == null ? null : m.p;
    }
}
