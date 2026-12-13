package ai.ingobia.voice;

/**
 * The tokens a correction must never touch, whatever the corpus thinks of them.
 *
 * <p>A sentence is not a bag of words to be tidied: some tokens carry the whole meaning of the command. The name
 * is who gets called, the number is who gets dialled, the negation is whether it happens at all, the destination
 * is where it goes. Correcting any of them silently changes the command, and a plausible-looking correction to a
 * name is the worst kind of wrong because it still looks like a sentence.
 *
 * <p>This sits in front of every correction, split and join, and it answers one question: is this token one of
 * those. It does not decide what a correction may be; it decides what may not be corrected at all.
 */
public final class Protect {

    /** Words that turn a command over: مش، ما، لا، بدون، بلاش، مفيش، غير. */
    static final String[] NEGATIONS = {"مش", "ما", "لا", "مفيش", "بلاش", "بدون", "غير", "مش", "لأ"};

    /** What a recipient or destination is introduced by: ل، إلى، على، في، عند. */
    static final String[] TO_TRIGGERS = {"ل", "الى", "إلى", "على", "علي", "في", "عند", "لـ"};

    /** The verbs that take a recipient straight after them, with the ل often glued to the name. */
    static final String[] TO_VERBS = {"ابعت", "ابعتلى", "ابعتلي", "كلم", "اتصل", "رن", "رسالة", "رساله",
            "قول", "اسأل", "اسال", "حول"};

    private Protect() { }

    /** True when this token must be left exactly as it was heard. */
    public static boolean token(String t, int i, String[] tokens, DeviceWords device) {
        if (t == null || t.length() == 0) return true;
        if (number(t)) return true;                       // a dialled number, a time, an amount
        if (device != null && device.match(t) != null) return true;   // one of his own contacts or app labels
        String folded = TextEngine.fold(t);
        for (int k = 0; k < NEGATIONS.length; k++) if (folded.equals(TextEngine.fold(NEGATIONS[k]))) return true;
        return false;
    }

    /** Digits, Arabic-Indic digits, and the separators a number can carry. A word is never a number. */
    public static boolean number(String t) {
        if (t == null || t.length() == 0) return false;
        boolean digit = false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= '0' && c <= '9') { digit = true; continue; }
            if (c >= '\u0660' && c <= '\u0669') { digit = true; continue; }   // ٠١٢٣٤٥٦٧٨٩
            if (c >= '\u06F0' && c <= '\u06F9') { digit = true; continue; }   // ۰۱۲۳۴۵۶۷۸۹
            if (c == ':' || c == '.' || c == '/' || c == '-' || c == '+') continue;
            return false;
        }
        return digit;
    }

    /**
     * What a message is sent to, and it can stand between the verb and the name: «ابعت واتس لمحمود».
     *
     * <p>This is the hole that was measured on 13 December 2026: with only the token immediately before the name
     * examined, «ابعت واتس محمود» looked like an ordinary word and a correction was free to change it to
     * «لمحمود», which changes who receives the message. The form was one letter; the effect was the wrong
     * recipient, which is the class this class exists for.
     */
    static final String[] OBJECTS = {"واتس", "واتساب", "رساله", "مسج", "شات", "حاله", "صوره", "فيديو"};

    /**
     * The token after a recipient trigger: «ابعت لمحمود» makes محمود the recipient even if the corpus has never
     * heard of him, and the engine must not turn him into a word it knows better.
     *
     * <p>One noun may stand between the verb and the name («ابعت واتس لمحمود»), and nothing else may: a second
     * noun, or a verb of its own, and the look-back stops rather than reaching further and protecting a word that
     * is not a recipient.
     */
    public static boolean recipient(int i, String[] tokens) {
        if (i <= 0 || tokens == null) return false;
        // the preposition itself is not the recipient: «ابعت واتس ل محمود» must still be allowed to join its «ل»
        if (trigger(TextEngine.fold(tokens[i])) || object(TextEngine.fold(tokens[i]))) return false;
        String prev = TextEngine.fold(tokens[i - 1]);
        if (trigger(prev)) return true;
        if (object(prev) && i >= 2) {
            String before = TextEngine.fold(tokens[i - 2]);
            return trigger(before);
        }
        return false;
    }

    /** A preposition or a verb that introduces a recipient. */
    static boolean trigger(String folded) {
        for (int k = 0; k < TO_TRIGGERS.length; k++) {
            if (folded.equals(TextEngine.fold(TO_TRIGGERS[k]))) return true;
        }
        // «ابعت لمحمود»: the ل is glued to the name, so the verb before it is the trigger
        for (int k = 0; k < TO_VERBS.length; k++) {
            if (folded.equals(TextEngine.fold(TO_VERBS[k]))) return true;
        }
        return false;
    }

    /** The thing a message is sent to, which may sit between the verb and the name. */
    static boolean object(String folded) {
        for (int k = 0; k < OBJECTS.length; k++) {
            if (folded.equals(TextEngine.fold(OBJECTS[k]))) return true;
        }
        return false;
    }

    /** Everything in one call, for the places that only want the answer. */
    public static boolean keep(String[] tokens, int i, DeviceWords device) {
        if (tokens == null || i < 0 || i >= tokens.length) return true;
        if (token(tokens[i], i, tokens, device)) return true;
        return recipient(i, tokens);
    }

    /** A short line for the log, so a skipped correction can be explained rather than guessed at. */
    public static String why(String[] tokens, int i, DeviceWords device) {
        if (tokens == null || i < 0 || i >= tokens.length) return "";
        if (number(tokens[i])) return "رقم";
        if (device != null && device.match(tokens[i]) != null) return "اسم من عنده";
        String folded = TextEngine.fold(tokens[i]);
        for (int k = 0; k < NEGATIONS.length; k++) if (folded.equals(TextEngine.fold(NEGATIONS[k]))) return "نفي";
        if (recipient(i, tokens)) return "المستلم";
        return "";
    }
}
