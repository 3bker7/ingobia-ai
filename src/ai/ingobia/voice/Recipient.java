package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Who the message is for, decided against his real contacts instead of by taking the first word after
 * «ابعت رسالة». That old rule splits «عبد الرحمن» into the name «عبد» and a body starting with «الرحمن»,
 * which is the largest everyday source of a wrong interpretation, and it happens before anything is shown
 * to him.
 *
 * The rule here: try the first one, two and three words after the trigger against the contact list, keep
 * the candidates that resolve to exactly one person, and use the longest of them. If two candidates
 * resolve to two different people, it does not pick: it says so and lets the chooser ask.
 *
 * The contact list is a Lookup, so this is pure and testable without a phone.
 */
public final class Recipient {

    /** Answers with a stable key for the person a name means, or null when it is nobody or more than one. */
    public interface Lookup {
        String resolve(String name);
    }

    /** The words that introduce a message, as he says them. */
    private static final String[] TRIGGERS = {"رسالة", "رساله", "مسج", "مسدج", "message", "text", "ابعت", "send",
            "قول", "قوله", "قولي"};

    /** The words that separate the name from what he wants to say. */
    /**
     * The words that separate the name from what he wants to say. «قول» is deliberately NOT here: a body can
     * begin with it («ابعت لمحمود قول اني جاي»)، and eating it silently changed the message he was sending.
     * The forms that carry the separation by themselves stay.
     */
    private static final String[] MARKERS = {"بتقول", "بتقولو", "فيها", "فيها", "يقول", ":", "ان", "أن"};

    public static final String AMBIGUOUS = "فيه أكتر من اسم ينفع — مين فيهم؟";

    public static final class Result {
        public final String name;      // the resolved name, or "" when nothing resolved
        public final String body;      // what he wants to say, or ""
        public final boolean ambiguous;
        public final String say;       // the sentence when it could not decide
        Result(String name, String body, boolean ambiguous, String say) {
            this.name = name == null ? "" : name;
            this.body = body == null ? "" : body;
            this.ambiguous = ambiguous;
            this.say = say == null ? "" : say;
        }
        public boolean found() { return name.length() > 0 && !ambiguous; }
    }

    private Recipient() { }

    public static Result split(String said, Lookup lookup) {
        if (said == null || said.trim().length() == 0 || lookup == null) return new Result("", "", false, "");
        String[] tok = said.trim().split("\\s+");
        int start = triggerEnd(tok);
        if (start < 0 || start >= tok.length) return new Result("", "", false, "");
        // The word as he said it is tried first, and the preposition is only taken off when that word
        // resolves to nobody. «لعبد الرحمن» is one word and the ل belongs to the preposition, but «كريم»
        // and «باسم» and «لمياء» are names that happen to start with those letters, and stripping them
        // first turned كريم into ريم and باسم into اسم and quietly lost the person.
        Found found = find(tok, start, lookup);
        if (found.keys.size() == 0) {
            String[] stripped = tok.clone();
            stripped[start] = stripPreposition(tok[start]);
            if (!stripped[start].equals(tok[start])) found = find(stripped, start, lookup);
        }
        if (found.keys.size() > 1) return new Result("", "", true, AMBIGUOUS);
        if (found.at < 0) return new Result("", "", false, "");
        String name = join(found.tok, start, start + found.at);
        String body = body(found.tok, start + found.at);
        // a second name where the message should start is a second recipient, not the words to send: «ابعت رسالة
        // لمحمود وطارق» carried «وطارق» as the message text, so محمود would have been sent the word «وطارق» (found
        // 24 December, the answer-state round). Two people is a question, the same way two names in a call are.
        if (body.length() > 0) {
            String first = body.split("\\s+")[0];
            String bare = first.length() > 1 && first.charAt(0) == 'و' ? first.substring(1) : first;
            if (bare.length() > 0 && lookup.resolve(bare) != null && lookup.resolve(bare).length() > 0) {
                return new Result("", "", true, AMBIGUOUS);
            }
        }
        return new Result(name, body, false, "");
    }

    /** What one pass over the first three words found: the keys, the names, and how many words the best was. */
    static final class Found {
        final String[] tok;
        final List<String> keys = new ArrayList<String>();
        final List<String> names = new ArrayList<String>();
        int at = -1;
        Found(String[] tok) { this.tok = tok; }
    }

    /** One pass: try the first one, two and three words after the trigger and keep whoever resolves. */
    static Found find(String[] tok, int start, Lookup lookup) {
        Found f = new Found(tok);
        for (int n = 1; n <= 3 && start + n <= tok.length; n++) {
            String candidate = join(tok, start, start + n);
            String key = lookup.resolve(candidate);
            if (key == null || key.length() == 0) continue;
            if (!f.keys.contains(key)) { f.keys.add(key); f.names.add(candidate); }
            if (f.at < 0 || n > f.at) f.at = n;
        }
        return f;
    }

    /** Where the name starts: the first token after the trigger word. */
    private static int triggerEnd(String[] tok) {
        for (int i = 0; i < tok.length; i++) {
            if (!isTrigger(tok[i])) continue;
            int j = i + 1;
            while (j < tok.length && isFiller(tok[j])) j++;
            // a program named on the way to the person is not the person: in «ابعت واتس لـهدير» the name started at
            // «واتس» and the book was asked about it, so the message asked «أبعت لمين؟» with هدير in the sentence (found
            // 24 December). Only when the word after it carries the «ل» of «to» - «ابعت رسالة كريم اني جاي» keeps
            // كريم, who is a person even though a program shares the name
            while (j + 1 < tok.length && KnownApps.exact(tok[j]) && startsWithTo(tok[j + 1])) j++;
            return j;
        }
        return -1;
    }

    /** «لعبد» -> «عبد»، «بمحمود» -> «محمود»: the preposition is glued to the name as people say it. */
    static String stripPreposition(String w) {
        if (w == null) return "";
        String s = w.trim();
        // «لـطارق» is how the preposition is written when a name follows it, and only the «ل» was coming off: the
        // tatweel stayed, the book was asked for «ـطارق»، and a message addressed to طارق asked «أبعت لمين؟» (found
        // 24 December, driving Recipient.split with the mirror's own contact list). The tatweel is a writing mark, not
        // a letter, so it goes before anything else is read
        s = s.replace("\u0640", "");
        if (s.length() < 3) return s;
        char c = s.charAt(0);
        if ((c == 'ل' || c == 'ب' || c == 'ك') && s.charAt(1) != ' ') return s.substring(1);
        if (s.startsWith("الي") && s.length() > 4) return s.substring(3);
        return s;
    }

    /** Whether the word carries the «ل» of «to»: «لـهدير»، «لهدير»، «لمحمود». */
    static boolean startsWithTo(String w) {
        String n = ArabicText.normText(w == null ? "" : w).replace("\u0640", "");
        return n.startsWith("ل") || n.startsWith("الي");
    }

    private static boolean isTrigger(String w) {
        String n = ArabicText.normText(w);
        for (int i = 0; i < TRIGGERS.length; i++) if (n.equals(ArabicText.normText(TRIGGERS[i]))) return true;
        return false;
    }

    private static boolean isFiller(String w) {
        if (isTrigger(w)) return true;      // «ابعت رسالة …» has two trigger words in a row
        String n = ArabicText.normText(w);
        String[] f = {"ل", "الي", "علي", "في", "ب", "على", "to", "the", "a", "an", "علي", "لو"};
        for (int i = 0; i < f.length; i++) if (n.equals(ArabicText.normText(f[i]))) return true;
        return false;
    }

    private static boolean isMarker(String w) {
        String n = ArabicText.normText(w);
        for (int i = 0; i < MARKERS.length; i++) if (n.equals(ArabicText.normText(MARKERS[i]))) return true;
        return false;
    }

    private static String body(String[] tok, int from) {
        int i = from;
        while (i < tok.length && (isMarker(tok[i]) || pronounVerb(tok[i]))) i++;
        StringBuilder sb = new StringBuilder();
        for (; i < tok.length; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(tok[i]);
        }
        return sb.toString().trim();
    }

    /**
     * The seam between the name and the message when the speaking verb carries the person: «قوله»، «قولها»، «قولهم»،
     * «قلها»، «بلغه». A bare «قول» is deliberately not one - a message can begin with it («ابعت لمحمود قول اني جاي»)
     * - but the forms with the pronoun attached are the seam, and they were going out inside the message: «ابعت رسالة
     * لـطارق قوله اني جاي» carried the body «قوله اني جاي» (found 24 December, measuring the body after the name).
     */
    static boolean pronounVerb(String w) {
        String n = ArabicText.normText(w == null ? "" : w).replace("\u0640", "");
        if (n.length() < 3) return false;
        String[] verbs = {"قول", "قل", "بلغ"};
        int at = -1;
        for (int i = 0; i < verbs.length; i++) {
            if (n.startsWith(verbs[i])) { at = verbs[i].length(); break; }
        }
        if (at < 0 || n.length() <= at) return false;
        String rest = n.substring(at);
        String[] ends = {"هم", "هن", "ها", "ني", "لي", "كي", "ه", "ك", "ي"};
        for (int i = 0; i < ends.length; i++) if (rest.equals(ends[i])) return true;
        return false;
    }

    /**
     * The «و» that introduces the message body is not a conjunction: «ابعت لمحمود وقوله اني جاي» is one send whose
     * body begins with «قوله»، not two requests. It is joined here, once, before any reader sees the sentence, so the
     * splitter, the shape reader and the send reader cannot disagree about it (main, 24 December: the two look alike
     * and mean different things - «ابعت لمحمود وقوله اني جاي» asks which name, «افتح الكاميرا وصور» runs in order).
     */
    public static String joinSeam(String said) {
        if (said == null) return "";
        String[] w = said.trim().split("\\s+");
        // only a message has a body: «كلم ماما وقولها إني جاي بكرة» is a call and then a message, two requests, and
        // the suite holds that sentence. The seam is the send's own
        boolean send = false, call = false;
        for (int i = 0; i < w.length; i++) {
            String n = ArabicText.normText(w[i]).replace("\u0640", "");
            if (n.startsWith("و") && n.length() > 1) n = n.substring(1);
            if (n.equals("ابعت") || n.equals("رساله") || n.equals("رسالة") || n.equals("مسج") || n.equals("واتس")
                    || n.equals("واتساب") || n.equals("send")) send = true;
            if (n.equals("كلم") || n.equals("اتصل") || n.equals("رن") || n.equals("كلمي") || n.equals("كلمه")) call = true;
        }
        if (!send || call) return said.trim();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            String t = w[i];
            if (t.length() > 1 && t.charAt(0) == 'و' && pronounVerb(t.substring(1))) t = t.substring(1);
            if (sb.length() > 0) sb.append(' ');
            sb.append(t);
        }
        return sb.toString();
    }

    private static String join(String[] tok, int from, int to) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < to && i < tok.length; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(tok[i]);
        }
        return sb.toString().trim();
    }
}
