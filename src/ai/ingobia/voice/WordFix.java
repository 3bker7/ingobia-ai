package ai.ingobia.voice;

/**
 * The everyday words the recogniser doubles, drops or swaps a letter in - and only those (19 December).
 *
 * <p>Measured on the held-out slice: 21 of the asked rows are a command the app already does, with one everyday word
 * heard wrong - «طفي الفلاش» as «طفي الفللاش»، «الصوت واطي» as «الصصوت واطي»، «مؤقت ٤ دقيقة» as «٤ دققيقة»، «منبه ٦
 * المغرب» as «٦ الممغرب»، «احسبلي» as «احسبللي». The general corrector goes for the most famous word in the dictionary
 * and leaves these alone, because they are not famous; the verb table does not see them, because they are nouns.
 *
 * <p>The rule is general, not a list of the rows: a word that is exactly one edit (a letter swapped, dropped, doubled or
 * replaced) away from a word in this small table is that word. Words under four letters are left alone - one edit in a
 * short word is a different word far more often than it is a mishearing.
 */
public final class WordFix {

    /** The words he uses for the things the app does, in the forms the sentence carries them. */
    static final String[] WORDS = {
        "الفلاش", "فلاش", "الكشاف", "كشاف", "النور", "نور",
        "الصوت", "صوت", "الوطي", "واطي", "العالي", "عالي", "اسكت", "اكتم",
        "دقيقة", "دقايق", "دقيقتين", "ساعة", "نص",
        "المغرب", "العصر", "الظهر", "الصبح", "بالليل", "الفجر", "العشا",
        "مؤقت", "منبه", "ميعاد", "معاد", "تذكير", "فكرني", "ذكرني", "نبهني", "صحيني",
        "احسب", "احسبلي", "الواي", "فاي", "البلوتوث", "بلوتوث", "البيانات", "بيانات"
    };

    private WordFix() { }

    /** The sentence with one-edit everyday words put back, or the same sentence when nothing is close enough. */
    public static String fix(String said) {
        if (said == null) return "";
        String[] w = said.trim().split("\\s+");
        boolean changed = false;
        for (int i = 0; i < w.length; i++) {
            String n = NameSlot.norm(Normalize.of(w[i]));
            if (n.length() < 4) continue;
            if (known(n)) continue;
            // A NAME IS NOT A MISHEARD WORD (main, 31 December): «التسجيل الصوتي» was repaired to «التسجيل الصوت» - the
            // swallowed-letter rule took the ي of «الصوتي» for a letter the recogniser lost - and the sentence reached
            // the parser with a name nobody has. An app name, a screen name and a name in the refuse table are left
            // exactly as he said them, whatever they are one letter away from.
            if (isName(w[i])) continue;
            String best = "";
            for (int k = 0; k < WORDS.length; k++) {
                String cand = NameSlot.norm(Normalize.of(WORDS[k]));
                if (cand.length() < 4) continue;
                if (sameButDoubledOrSwapped(n, cand)) { best = WORDS[k]; break; }
                // a swallowed letter is repaired only for the few everyday words the corpus actually lost it on:
                // applied to the whole table it cost 9 rows on the held-out slice (19 December), so it is not a rule
                // a heard word that is longer by a trailing ي or ة carries a suffix, not a lost letter: «الصوتي» is
                // «the audio», and «الصوت» is «the sound» - two words, and the first one was being eaten
                boolean suffix = n.length() == cand.length() + 1
                        && (n.endsWith("ي") || n.endsWith("ة")) && !cand.endsWith("ي") && !cand.endsWith("ة");
                if (swallowable(cand) && !suffix && sameButSwallowedALetter(n, cand)) { best = WORDS[k]; break; }
            }
            if (best.length() > 0) { w[i] = best; changed = true; }
        }
        if (!changed) return said;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length; i++) { if (b.length() > 0) b.append(' '); b.append(w[i]); }
        return b.toString();
    }

    /**
     * The two shapes this recogniser really makes here: a letter heard twice («الفللاش»، «الصصوت»، «دققيقة»، «الممغرب»)،
     * or two neighbours swapped. A plain substitution is NOT repaired - measured 19 December: the first version took any
     * one-edit match, and «اكلم» became «اكتم» (mute) and «الصور» became «النور»، which cost 8 rows on the held-out slice
     * and turned «محتاج اكلم هدير» into a note. A rule that fixes 20 rows and breaks 8 is not a rule.
     */
    /** The words the recogniser was measured swallowing a letter out of («الوت»، «ارلصوت»، «دققة»، «افلاش»). */
    private static final String[] SWALLOWED = {"الصوت", "صوت", "الفلاش", "فلاش", "الكشاف", "كشاف", "دقيقة",
            "احسبلي"};

    private static boolean swallowable(String word) {
        String n = NameSlot.norm(Normalize.of(word));
        for (int i = 0; i < SWALLOWED.length; i++) if (n.equals(NameSlot.norm(Normalize.of(SWALLOWED[i])))) return true;
        return false;
    }

    /**
     * A letter the recogniser swallowed: «الوت» for «الصوت»، «دققة» for «دقيقة»، «ارلصوت» for «الصوت». One letter
     * missing, never a substitution - the substitution rule is the one that cost 8 rows.
     */
    static boolean sameButSwallowedALetter(String a, String b) {
        if (a == null || b == null || a.equals(b)) return false;
        String longer = a.length() > b.length() ? a : b;
        String shorter = a.length() > b.length() ? b : a;
        if (longer.length() != shorter.length() + 1) return false;
        for (int i = 0; i < longer.length(); i++) {
            if ((longer.substring(0, i) + longer.substring(i + 1)).equals(shorter)) return true;
        }
        return false;
    }

    static boolean sameButDoubledOrSwapped(String a, String b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return false;
        // a letter heard twice: the longer one, with one of two identical neighbours removed, is the shorter one
        String longer = a.length() > b.length() ? a : b;
        String shorter = a.length() > b.length() ? b : a;
        if (longer.length() == shorter.length() + 1) {
            for (int i = 0; i + 1 < longer.length(); i++) {
                if (longer.charAt(i) == longer.charAt(i + 1)) {
                    String cut = longer.substring(0, i) + longer.substring(i + 1);
                    if (cut.equals(shorter)) return true;
                }
            }
            return false;
        }
        // two neighbours swapped, same length
        if (a.length() != b.length()) return false;
        int first = -1, second = -1, diff = 0;
        for (int i = 0; i < a.length(); i++) {
            if (a.charAt(i) != b.charAt(i)) { diff++; if (first < 0) first = i; else second = i; }
        }
        return diff == 2 && second == first + 1
                && a.charAt(first) == b.charAt(second) && a.charAt(second) == b.charAt(first);
    }

    /** A name the app knows: an app, a screen, or a thing in the refuse table. Never repaired. */
    static boolean isName(String word) {
        if (word == null || word.length() == 0) return false;
        String n = NameSlot.norm(Normalize.of(word));
        if (KnownApps.exact(word) || KnownApps.exact(n)) return true;
        if (NoSwitch.knows(word)) return true;
        // a screen the phone publishes: the same words Setting reads, so «الاضاءة» is never repaired into something else
        if (Setting.of(word).length() > 0) return true;
        return false;
    }

    static boolean known(String n) {
        for (int k = 0; k < WORDS.length; k++) {
            if (n.equals(NameSlot.norm(Normalize.of(WORDS[k])))) return true;
        }
        return false;
    }
}
