package ai.ingobia.voice;

import java.util.List;

/**
 * «وريني اسماء الناس اللي عندي»: the contacts, answered from the phone.
 *
 * <p>Main's decision, 21 December: the app reads his contacts out loud, with limits, because they are his own data on
 * his own phone and he is the one listening. The limits are the whole design:
 *
 * <ol>
 *   <li>a count and the first three names, never the list: «عندك ١٤٣ اسم، أولهم محمود وسارة وبابا»</li>
 *   <li>a name and nothing else - no numbers, no emails, nothing but the name, ever</li>
 *   <li>a question about one person is answered with whether he is there, and nobody else is read</li>
 *   <li>an empty book or a refused permission is said plainly instead of silence</li>
 *   <li>said out loud like any other answer: not hidden, and never more than he asked for</li>
 * </ol>
 *
 * <p>The danger is somebody sitting next to him, and that is answered by the limit, not by refusing the capability.
 * Pure: it is given the names, and it decides what may be said.
 */
public final class ContactsSay {

    public static final String EMPTY = "جهات الاتصال فاضية — مفيش أسماء على التليفون";
    public static final String DENIED = "مش مسموح لي أقرا جهات الاتصال — افتح الإذن وأنا أقولك";

    /** How many names may be said. Three, and the count, and nothing else. */
    public static final int SHOW = 3;

    /** The words that make a sentence a question about the contacts. Word identity, never a substring. */
    static final String[] ASKS = {"جهات الاتصال", "جهات الإتصال", "الاتصال", "الكونتاكتس", "contacts",
            "اسماء الناس", "أسماء الناس", "اسماء اللي عندي", "أسماء اللي عندي", "الناس اللي عندي",
            "اسماء جهات", "أسماء جهات", "اسم جهة", "اسم جهه", "اسماء", "أسماء", "كام اسم", "كام إسم",
            "في التليفون", "على التليفون",
            "عدد الاسماء", "عدد الأسماء"};

    /** Words that ask about one person rather than the whole book. */
    /** Words that ask about one person. «حد» is not one of them: «حد داخل الشقة» is somebody in the flat, not a
     *  question about a name (found while measuring this release: the broad word turned an emergency sentence into a
     *  contacts question). */
    static final String[] ONE = {"اسمه", "اسمها", "اسم"};

    private ContactsSay() { }

    static String norm(String w) { return NameSlot.norm(Normalize.of(w)).trim(); }

    /** Whether the sentence carries one of the words the question about the book is made of. */
    static boolean isAskWord(String said) {
        if (said == null) return false;
        String n = norm(said);
        if (n.length() == 0) return false;
        for (int i = 0; i < ASKS.length; i++) {
            if (WordMatch.has(n, norm(ASKS[i]))) return true;
        }
        return false;
    }

    /** Whether the word is part of the question itself rather than the person it asks about. */
    static boolean functionWord(String w) {
        String x = norm(w);
        for (int k = 0; k < ONE.length; k++) {
            if (x.equals(norm(ONE[k]))) return true;
        }
        return isAskWord(w);
    }

    /** Verbs that open something. With a place word after them, the sentence is a place inside an app. */
    static final String[] OPENV = {"افتح", "افتحي", "افتحلي", "خش", "ادخل", "ادخلي", "شغل", "وريني", "خدني"};

    /**
     * «افتح الاشعارات في جهات الاتصال» is the contacts app opened at a section, not a question about the book: the
     * app already knows how to open it. Six of his own held-out rows are that shape, and reading them as a contacts
     * question took them away from the route that opened them (found while measuring this release, before shipping).
     */
    static boolean placeInside(String said) {
        String n = norm(said);
        boolean verb = false;
        for (int i = 0; i < OPENV.length; i++) {
            if (WordMatch.has(n, norm(OPENV[i]))) { verb = true; break; }
        }
        // «الستوري بتاعت جهات الاتصال» names a section of the contacts app with no verb at all, so the belonging word
        // is a place on its own
        String[] belong = {"بتاعت جهات", "بتاعت الكونتاكت", "بتاعت الكونتاكتس"};
        for (int i = 0; i < belong.length; i++) {
            if (WordMatch.has(n, norm(belong[i]))) return true;
        }
        if (!verb) return false;
        String[] place = {"في جهات", "في الكونتاكت", "في الاتصال", "في الكونتاكتس"};
        for (int i = 0; i < place.length; i++) {
            if (WordMatch.has(n, norm(place[i]))) return true;
        }
        return false;
    }

    /** Words that say he wants the names read, not the app shown. */
    static final String[] WANT = {"اسماء", "الاسماء", "أسماء", "الأسماء", "الناس", "مين", "عندي", "بتوع", "بتاعت",
            "كلها", "كلهم"};

    /**
     * «وريني جهات الاتصال» alone is the app opened: showing him the list is what the app already does, and the test
     * that pins it has said OPEN since before this release. The moment the sentence says what he wants read
     * («اسماء»، «الناس»، «مين»، «اللي عندي») it is a reading, not an app.
     */
    static boolean appOnly(String said) {
        String n = norm(said);
        boolean verb = false;
        for (int i = 0; i < OPENV.length; i++) {
            if (WordMatch.has(n, norm(OPENV[i]))) { verb = true; break; }
        }
        if (!verb) return false;
        for (int i = 0; i < WANT.length; i++) {
            if (WordMatch.has(n, norm(WANT[i]))) return false;
        }
        return true;
    }

    /** Whether the sentence asks about his contacts at all: the book, or one person in it. */
    public static boolean asks(String said) {
        if (placeInside(said)) return false;
        if (appOnly(said)) return false;
        return isAskWord(said) || about(said).length() > 0;
    }

    /** The person he asked about, or "" when he asked about the book as a whole. */
    public static String about(String said) {
        if (said == null) return "";
        String[] raw = said.trim().split("\\s+");
        String[] n = norm(said).split(" ");
        if (raw.length != n.length) return "";
        for (int i = 0; i < n.length - 1; i++) {
            for (int k = 0; k < ONE.length; k++) {
                if (n[i].equals(norm(ONE[k]))) {
                    String next = raw[i + 1].trim().replace("\u061F", "").replace("?", "").replace(".", "")
                            .replace("،", "").replace("!", "").trim();
                    // the word after the question word is the person, unless it is another word the question is made of
                    if (next.length() > 1 && !functionWord(next)) return next;
                }
            }
        }
        return "";
    }

    /**
     * What he hears for the whole book: the count, and the first three names. A book of one is one name; a book with
     * nothing in it says so rather than reading an empty sentence.
     */
    public static String list(List<String> names) {
        if (names == null || names.isEmpty()) return EMPTY;
        int count = names.size();
        StringBuilder b = new StringBuilder();
        b.append("عندك ").append(Calc.toArabicDigits(String.valueOf(count)));
        b.append(count == 1 ? " اسم" : count == 2 ? " اسمين" : " اسم");
        if (count > 10) b.append("، أولهم ");
        else b.append(": ");
        int shown = Math.min(SHOW, count);
        for (int i = 0; i < shown; i++) {
            if (i > 0) b.append(i == shown - 1 ? " و" : " و");
            b.append(names.get(i).trim());
        }
        return b.toString();
    }

    /** What he hears when he asked about one person: whether he is there, and nothing about anybody else. */
    public static String found(String name, boolean there) {
        String who = name == null ? "" : name.trim();
        if (who.length() == 0) return EMPTY;
        return there ? "أيوه، " + who + " عندك" : "مفيش حد اسمه " + who + " عندك";
    }
}
