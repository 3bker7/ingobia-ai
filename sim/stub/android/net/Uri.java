package android.net;

/** A URI as text. The sim only needs it to exist and to encode a phone number the way Android does. */
public final class Uri {
    private final String s;
    private Uri(String s) { this.s = s; }
    public static Uri parse(String s) { return new Uri(s == null ? "" : s); }
    public static Uri withAppendedPath(Uri base, String tail) { return new Uri(base.toString() + "/" + tail); }
    public static String encode(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean safe = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.' || c == '*';
            if (safe) sb.append(c);
            else sb.append('%').append(String.format("%02X", (int) c));
        }
        return sb.toString();
    }
    @Override public String toString() { return s; }
}
