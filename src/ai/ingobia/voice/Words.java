package ai.ingobia.voice;

/**
 * Pulls the words out of the small JSON the recogniser returns:
 * {"text" : "اتصل على محمود"} and {"partial" : "اتصل"}. Plain Java, tested off the device, because a
 * wrong unescape here turns a correct recognition into a garbled command.
 */
public final class Words {

    private Words() { }

    /** The value of one string field, unescaped, or "" when the field is missing. */
    public static String field(String json, String key) {
        if (json == null || key == null) return "";
        String needle = "\"" + key + "\"";
        int at = json.indexOf(needle);
        if (at < 0) return "";
        int i = at + needle.length();
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= json.length() || json.charAt(i) != ':') return "";
        i++;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= json.length() || json.charAt(i) != '"') return "";
        i++;
        StringBuilder sb = new StringBuilder();
        while (i < json.length()) {
            char c = json.charAt(i++);
            if (c == '"') return Grammar.clean(sb.toString());
            if (c != '\\') { sb.append(c); continue; }
            if (i >= json.length()) break;
            char e = json.charAt(i++);
            switch (e) {
                case 'n': sb.append('\n'); break;
                case 't': sb.append('\t'); break;
                case 'r': sb.append('\r'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'u':
                    if (i + 4 <= json.length()) {
                        try {
                            sb.append((char) Integer.parseInt(json.substring(i, i + 4), 16));
                            i += 4;
                        } catch (NumberFormatException bad) {
                            sb.append('u');
                        }
                    }
                    break;
                default: sb.append(e); break;   // \" \\ \/ and anything unexpected stand for themselves
            }
        }
        return Grammar.clean(sb.toString());
    }
}
