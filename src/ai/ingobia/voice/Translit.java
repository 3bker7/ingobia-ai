package ai.ingobia.voice;

/**
 * Compares a name written in Arabic with the same name spoken or written in Latin letters
 * (including Franco digits). It folds both into a consonant skeleton, so «محمود» and "Mahmoud"
 * and "mahm0ud" all come out the same.
 */
public final class Translit {

    private Translit() { }

    private static String arabic(char ch) {
        switch (ch) {
            case 'ا': case 'أ': case 'إ': case 'آ': case 'ٱ': return "a";
            case 'ب': return "b";
            case 'ت': return "t";
            case 'ث': return "th";
            case 'ج': return "g";
            case 'ح': return "h";
            case 'خ': return "kh";
            case 'د': return "d";
            case 'ذ': return "z";
            case 'ر': return "r";
            case 'ز': return "z";
            case 'س': return "s";
            case 'ش': return "sh";
            case 'ص': return "s";
            case 'ض': return "d";
            case 'ط': return "t";
            case 'ظ': return "z";
            case 'ع': return "a";
            case 'غ': return "gh";
            case 'ف': return "f";
            case 'ق': return "k";
            case 'ك': return "k";
            case 'ل': return "l";
            case 'م': return "m";
            case 'ن': return "n";
            case 'ه': return "h";
            case 'ة': return "a";
            case 'و': return "w";
            case 'ي': case 'ى': return "y";
            case 'ئ': return "y";
            case 'ؤ': return "w";
            case 'ء': return "a";
            default: return null;
        }
    }

    /** Franco-Arabic digits people type instead of letters. */
    private static String franco(char ch) {
        switch (ch) {
            case '2': return "a";
            case '3': return "a";
            case '4': return "z";
            case '5': return "kh";
            case '6': return "t";
            case '7': return "h";
            case '8': return "gh";
            case '9': return "s";
            case '0': return "o";
            default: return null;
        }
    }

    /** Consonant skeleton: vowels dropped, doubled letters collapsed, both scripts folded together. */
    public static String skeleton(String s) {
        if (s == null) return "";
        String low = s.toLowerCase(java.util.Locale.ROOT).trim();
        StringBuilder raw = new StringBuilder();
        for (int i = 0; i < low.length(); i++) {
            char ch = low.charAt(i);
            String m = arabic(ch);
            if (m == null) {
                if (ch >= 'a' && ch <= 'z') m = String.valueOf(ch);
                else if (ch >= '0' && ch <= '9') m = franco(ch);
            }
            if (m != null) raw.append(m);
        }
        String t = raw.toString();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            boolean vowel = ch == 'a' || ch == 'e' || ch == 'i' || ch == 'o' || ch == 'u';
            boolean glide = ch == 'w' || ch == 'y';
            if (i > 0 && (vowel || glide)) continue;
            if (out.length() > 0 && out.charAt(out.length() - 1) == ch) continue;
            out.append(ch);
        }
        // "kh"/"sh"/"th"/"gh" collapse to one letter so spelling differences stop mattering
        String sk = out.toString().replace("kh", "k").replace("sh", "s").replace("th", "t").replace("gh", "g");
        // a trailing ه/ة is often just how the same name got written twice
        while (sk.length() > 2 && sk.charAt(sk.length() - 1) == 'h') sk = sk.substring(0, sk.length() - 1);
        return sk;
    }

    /** Edit distance, capped, for small spelling differences inside the same skeleton. */
    public static int distance(String a, String b) {
        if (a == null || b == null) return 99;
        int n = a.length(), m = b.length();
        if (n == 0 || m == 0) return Math.max(n, m);
        int[] prev = new int[m + 1];
        int[] cur = new int[m + 1];
        for (int j = 0; j <= m; j++) prev[j] = j;
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[m];
    }

    /** True when the two spellings plausibly name the same person. */
    public static boolean same(String a, String b) {
        String sa = skeleton(a);
        String sb = skeleton(b);
        if (sa.length() == 0 || sb.length() == 0) return false;
        if (sa.equals(sb)) return true;
        int d = distance(sa, sb);
        return d <= (Math.min(sa.length(), sb.length()) >= 4 ? 1 : 0);
    }
}
