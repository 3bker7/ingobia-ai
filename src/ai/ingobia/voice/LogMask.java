package ai.ingobia.voice;

/**
 * What he copies out of the log leaves the phone, so the sentence he spoke never goes with it. The trail
 * keeps the full sentence for diagnosis, and the copied log shows its length and the command it produced
 * instead: «الصوت سمع: 34 حرفًا → WA_MESSAGE». The screen he reads always shows the whole sentence.
 * Nothing here tries to recognise the body by its words, so no phrasing can slip past it.
 *
 * The result lines get the other treatment: the person's name is replaced by «…» and everything else,
 * including the reason a command failed, is kept, so the copy is diagnosable without saying who he
 * spoke to. A name is only replaced where a marker introduces it and what follows looks like a name,
 * so «مع موديل groq» and «— SocketTimeoutException» are left alone.
 */
public final class LogMask {

    private LogMask() { }

    private static final String HEARD = "الصوت سمع: ";
    private static final String TYPED = "كتبت: ";
    private static final String SEP = " · ";

    /** «الصوت سمع: 34 حرفًا → WA_MESSAGE»: the shape of the command, never the words. */
    public static String mask(String line) {
        if (line == null || line.length() == 0) return line;
        if (line.startsWith(HEARD)) return summary(line.substring(HEARD.length()), HEARD);
        if (line.startsWith(TYPED)) return summary(line.substring(TYPED.length()), TYPED);
        return line;
    }

    private static String summary(String rest, String prefix) {
        String type = "";
        int at = rest.lastIndexOf(SEP);
        if (at >= 0) {
            type = rest.substring(at + SEP.length()).trim();
            rest = rest.substring(0, at);
        }
        String text = rest.trim();
        StringBuilder sb = new StringBuilder(prefix).append(text.length()).append(" حرفًا");
        if (type.length() > 0) sb.append(" → ").append(type);
        return sb.toString();
    }

    /**
     * The same log for his own eyes on his own phone: the dictated sentence is still taken out, the
     * person's name stays, because on his screen he is the one who needs to see which call failed.
     */
    /**
     * What the trail is allowed to keep on disk: the shape of a line, never a name, a number or a handle.
     *
     * <p>The trail outlives the screen it was written from, so it is the one place where a sentence he spoke would
     * survive a reboot in the clear. Two reductions, in order: the two prefixes the log already summarises keep their
     * summary and anything after a name marker becomes an ellipsis, then any run of digits long enough to be a phone
     * number becomes a word. Codes and view ids stay - they are the reason the trail is worth keeping.
     */
    public static String trail(String line) {
        if (line == null) return "";
        String s = maskNames(mask(line.replace('\n', ' ').trim()));
        s = s.replaceAll("\\+?[0-9][0-9 \\-]{5,}[0-9]", "«رقم»");
        return maskKnownNames(s);
    }

    /**
     * Any word he actually has as a name becomes an ellipsis, whatever comes before it.
     *
     * <p>The marker rule above needs a word like «رد» in front of the name, and a name with no marker in front of it
     * survived it: «رد محمود: تمام» stored محمود. The name book is the list of names this app already knows, so the
     * rule is no longer a guess about shape - it is a lookup, and a lookup fails closed: the word is replaced whole,
     * and punctuation around it is dropped with it.
     */
    static String maskKnownNames(String line) {
        if (line == null || line.length() == 0) return line;
        java.util.List<String> names = NameBook.all();
        if (names == null || names.isEmpty()) return line;
        String[] parts = line.split(" ", -1);
        for (int i = 0; i < parts.length; i++) {
            String word = bare(parts[i]);
            if (word.length() == 0) continue;
            String flat = Names.light(word);
            for (int k = 0; k < names.size(); k++) {
                if (flat.length() > 0 && flat.equals(Names.light(names.get(k)))) { parts[i] = "…"; break; }
            }
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(parts[i]);
        }
        return sb.toString();
    }

    /** The letters of a word, without the punctuation a name is usually wrapped in. */
    static String bare(String w) {
        if (w == null) return "";
        int a = 0, b = w.length();
        while (a < b && !Character.isLetterOrDigit(w.charAt(a))) a++;
        while (b > a && !Character.isLetterOrDigit(w.charAt(b - 1))) b--;
        return w.substring(a, b);
    }

    public static String maskBodies(String all) {
        if (all == null || all.length() == 0) return all;
        String[] lines = all.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append('\n');
            sb.append(mask(lines[i]));
        }
        return sb.toString();
    }

    /** Every line of a log that is leaving the phone: sentences and names out, reasons kept. */
    public static String maskAll(String all) {
        if (all == null || all.length() == 0) return all;
        String[] lines = all.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append('\n');
            sb.append(maskNames(mask(lines[i])));
        }
        return sb.toString();
    }

    /** What introduces a person in a result line: «بتتكلم مع محمود»، «ابعت لـسارة»، «اتصل على …». */
    private static final String[] NAME_MARKERS = {" مع ", " لـ", " إلى ", " الى ", " على "};

    /** Where a name stops: the reason after it, a comma, or the end of the line. */
    private static final String[] NAME_STOPS = {" — ", " · ", "،", ".", "(", ")"};

    /** The person's name out, everything else in, so a failure still explains itself. */
    public static String maskNames(String line) {
        if (line == null || line.length() == 0) return line;
        String out = line;
        for (int m = 0; m < NAME_MARKERS.length; m++) {
            String marker = NAME_MARKERS[m];
            int at = out.indexOf(marker);
            int guard = 0;
            while (at >= 0 && guard++ < 8) {
                int start = at + marker.length();
                int end = out.length();
                for (int k = 0; k < NAME_STOPS.length; k++) {
                    int stop = out.indexOf(NAME_STOPS[k], start);
                    if (stop >= 0 && stop < end) end = stop;
                }
                String candidate = out.substring(start, end).trim();
                if (!looksLikeName(candidate)) { at = out.indexOf(marker, start); continue; }
                out = out.substring(0, start) + "…" + out.substring(end);
                at = out.indexOf(marker, start + 1);
            }
        }
        return out;
    }

    /**
     * A name, not a phrase: one to three Arabic words, short, and no Latin letters or digits in it. That
     * is what keeps «مع موديل groq» and «على 01012345678» out of the masker.
     */
    static boolean looksLikeName(String s) {
        if (s == null) return false;
        String t = s.trim();
        if (t.length() == 0 || t.length() > 24) return false;
        int words = 0;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')) return false;
            if (ch == ' ') words++;
        }
        return words <= 2;
    }
}
