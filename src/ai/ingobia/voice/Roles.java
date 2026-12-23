package ai.ingobia.voice;

/**
 * The roles a man can be called by: «الدكتور»، «البواب»، «الحلاق».
 *
 * <p>Owner's seventh set, U22 (19 December): «كلم الدكتور» went into a call. A role is not a name - it is a description of a man
 * he has in mind and has not named - so the app asks «أنهي دكتور؟» instead of ringing whoever it finds first.
 */
public final class Roles {

    private Roles() { }

    static final String[] LIST = {"الدكتور", "دكتور", "الدكتوره", "الدكتورة", "دكتوره", "المهندس", "مهندس",
        "البواب", "بواب", "السواق", "سواق", "الجزار", "جزار", "الحلاق", "حلاق", "الاستاذ", "الأستاذ", "استاذ",
        "المعلم", "معلم", "الشيخ", "شيخ", "العمده", "العمدة", "الممرضه", "الممرضة", "الصيدلي", "صيدلي"};

    /** The role this word is, normalised, or "" when it names a person. */
    public static String of(String word) {
        if (word == null) return "";
        String n = NameSlot.norm(Normalize.of(word)).trim();
        if (n.length() == 0) return "";
        for (int i = 0; i < LIST.length; i++) {
            if (n.equals(NameSlot.norm(Normalize.of(LIST[i])))) return n;
        }
        return "";
    }

    /** The question a role asks for: «أنهي دكتور؟». Kept for the places that have no address book to ask. */
    public static String question(String role) {
        return "أنهي " + role + "؟";
    }

    /**
     * The words when the address book has nobody by that word (main, 23 December): say what the app could not find,
     * then ask the question he can answer - what he calls the man himself. «مفهمتش» is not an answer to «كلم البقال»,
     * and neither is a refusal; the name he uses is something only he knows.
     */
    public static String notFound(String word) {
        String w = word == null ? "" : word.trim();
        if (w.length() == 0) return "مش لاقي حد في جهات الاتصال. انت بتنده عليه إيه؟";
        return "مش لاقي حد اسمه " + w + ". انت بتنده عليه إيه؟";
    }
}
