package ai.ingobia.voice;

/**
 * How one spoken name is compared with the names in his phone.
 *
 * Two rules decide everything here. First, folding never decides between two people: ص and س, ط and ت,
 * ك and ق, ه and ة and ت stay different letters, and a swap between them costs 0.35 instead of 1. Folding
 * that merges them first would give two different contacts the same key and leave nothing to choose by.
 * Second, a name is only "certain" when it really is the whole name or one whole word of it; anything
 * closer than that goes to the owner as a question, never to a dialler.
 */
public final class Names {

    private Names() { }

    /** Diacritics off, hamza forms to ا, ى to ي, tatweel off, spacing normal. Nothing that merges people. */
    public static String light(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        boolean space = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 0x064B && c <= 0x0655) || c == 0x0670 || c == 0x0640) continue;
            switch (c) {
                case 'أ': case 'إ': case 'آ': case 'ٱ': case 'ٲ': case 'ٳ': c = 'ا'; break;
                case 'ى': case 'ئ': c = 'ي'; break;
                case 'ؤ': c = 'و'; break;
                case 'گ': c = 'ك'; break;
                case 'چ': c = 'ج'; break;
                case 'پ': c = 'ب'; break;
                case 'ڤ': case 'ڨ': c = 'ف'; break;
                default: break;
            }
            if (c >= 'A' && c <= 'Z') c = (char) (c + 32);
            if (c == ' ' || c == '\t' || c == '\n' || c == '،' || c == ',' || c == '.' || c == '؟' || c == '?') {
                if (space) continue;
                space = true;
                sb.append(' ');
            } else {
                space = false;
                sb.append(c);
            }
        }
        String out = sb.toString().trim();
        return out;
    }

    /** Letters that a phone microphone swaps for each other. A swap is a cheap edit, not a different name. */
    private static boolean pair(char a, char b) {
        if (a == b) return true;
        if (one(a, b, 'س', 'ص')) return true;
        if (one(a, b, 'ت', 'ط')) return true;
        if (one(a, b, 'ك', 'ق')) return true;
        if (one(a, b, 'ة', 'ه')) return true;
        if (one(a, b, 'ت', 'ه')) return true;
        if (one(a, b, 'ت', 'ة')) return true;
        if (one(a, b, 'ا', 'ه')) return true;    // «سلمى» / «سلمه»
        if (one(a, b, 'ي', 'ه')) return true;    // ى heard as ه
        if (one(a, b, 'ي', 'ة')) return true;
        return false;
    }

    private static boolean one(char a, char b, char x, char y) {
        return (a == x && b == y) || (a == y && b == x);
    }

    /** Weighted Damerau-Levenshtein: a confusion-pair swap costs 0.35, any other edit costs 1. */
    public static double dist(String a, String b) {
        if (a == null) a = "";
        if (b == null) b = "";
        int n = a.length(), m = b.length();
        double[][] d = new double[n + 1][m + 1];
        for (int i = 0; i <= n; i++) d[i][0] = i;
        for (int j = 0; j <= m; j++) d[0][j] = j;
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                char ca = a.charAt(i - 1), cb = b.charAt(j - 1);
                double sub = ca == cb ? 0 : (pair(ca, cb) ? 0.35 : 1.0);
                double v = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1);
                v = Math.min(v, d[i - 1][j - 1] + sub);
                if (i > 1 && j > 1 && ca == b.charAt(j - 2) && a.charAt(i - 2) == cb) {
                    v = Math.min(v, d[i - 2][j - 2] + 1.0);   // a swapped pair of letters
                }
                d[i][j] = v;
            }
        }
        return d[n][m];
    }

    /** 0..1: how much of the longer word survives the edits. */
    public static double sim(String a, String b) {
        if (a == null || b == null) return 0;
        if (a.length() == 0 || b.length() == 0) return 0;
        int max = Math.max(a.length(), b.length());
        double s = 1.0 - dist(a, b) / max;
        return s < 0 ? 0 : s;
    }

    /** The word as it is, and with a leading «ال» taken off, because he says both. */
    static String[] variants(String word) {
        if (word == null) return new String[]{""};
        String w = word.trim();
        if (w.startsWith("ال") && w.length() > 4) return new String[]{w, w.substring(2)};
        return new String[]{w};
    }

    /** How well the spoken name fits this contact, 0..100. Above Pick.CERTAIN is a whole name or a whole word. */
    public static int score(String contactName, String said) {
        String name = light(contactName);
        String q = light(said);
        if (name.length() == 0 || q.length() == 0) return 0;
        if (name.equals(q)) return 100;
        String[] nv = variants(name);
        String[] qv = variants(q);
        for (int i = 0; i < nv.length; i++) {
            for (int j = 0; j < qv.length; j++) {
                if (nv[i].length() > 0 && nv[i].equals(qv[j])) return 99;   // same name, «ال» on one side only
            }
        }
        String[] words = name.split(" ");
        int best = 0;
        for (int i = 0; i < words.length; i++) {
            String[] wv = variants(words[i]);
            for (int j = 0; j < qv.length; j++) {
                if (qv[j].length() > 0 && wv[0].equals(qv[j])) best = Math.max(best, 92);   // one whole word of the name
                else if (wv.length > 1 && wv[1].equals(qv[j])) best = Math.max(best, 91);
            }
        }
        if (best > 0) return best;
        if (q.length() >= 3 && name.startsWith(q)) return 85;
        if (q.length() >= 3 && name.contains(q)) return 70;
        // fuzzy, but never enough to dial on its own: the ceiling is below Pick.CERTAIN
        double whole = sim(name, q);
        int fuzzy = whole >= 0.6 ? (int) Math.round(whole * 100) : 0;
        for (int i = 0; i < words.length; i++) {
            double s = sim(words[i], q);
            if (s > whole) { whole = s; fuzzy = (int) Math.round(s * 100); }
        }
        if (fuzzy > 90) fuzzy = 90;
        return fuzzy;
    }

    /** True when the second name is close enough to the first that a machine must not choose. */
    public static boolean thinMargin(int best, int second) {
        if (best <= 0) return true;
        if (best < Pick.CERTAIN) return true;
        return second >= Pick.MIN && best - second < Pick.GAP;
    }
}
