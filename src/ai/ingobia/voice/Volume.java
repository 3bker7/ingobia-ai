package ai.ingobia.voice;

/**
 * The volume, in the words he says it with.
 *
 * <p>Owner order, 17 December: «الصوت واطي» and «علي الصوت» must act at once, one step per request, instead of
 * answering with a question about the volume. Seven held-out rows were standing on this, and «عايز الصوت عالي»
 * was on the owner's own review list.
 *
 * <p>Which way a sentence points is the whole question, and it is not the word alone:
 * <ul>
 *   <li><b>a verb</b> says what to do: «ارفع» و«زود» و«كبر» up, «نزل» و«قلل» و«خفض» و«وطّي» down.</li>
 *   <li><b>a wish or a making</b> («عايز»، «عاوز»، «خلي»، «سيب») makes the state word the target: «عايز الصوت
 *       عالي» raises it and «خلي الصوت واطي» lowers it.</li>
 *   <li><b>a state word alone is a complaint</b>, so it asks for the opposite: «الصوت واطي» raises and «الصوت
 *       عالي» lowers. Saying it back to him as a fact is not an answer to a man telling you the sound is low.</li>
 * </ul>
 *
 * <p>A question about the volume is not a request: «الصوت كام» and «الصوت على كام» stay questions, answered
 * from the phone. Word identity throughout, never a substring.
 */
public final class Volume {

    private Volume() { }

    static final String[] THING = {"الصوت", "صوت", "الصوته"};
    // «الرنة» is the sound he hears when someone calls, and it is a different stream in the phone from the
    // music. Measured on the 816 foreign sentences (31 December): «زود الرنة» and «خفت الرنة» asked a question
    // instead of acting, because the only thing-word here was «الصوت».
    static final String[] RING = {"الرنة", "رنة", "الرنه", "رنه", "النغمة", "نغمة", "النغمه", "نغمه",
            "الرنين", "رنين", "نغمة الرنين", "رنة الموبايل"};
    static final String[] UP_VERB = {"علي", "علّي", "ارفع", "أرفع", "زود", "كبر", "أعلي", "اعلي", "هات"};
    static final String[] DOWN_VERB = {"وطي", "وطّي", "نزل", "قلل", "خفض", "أوطي", "اوطي", "خفت", "أخفت", "اخفت",
            "خفضت", "قللت", "وطيت", "نزلت"};
    static final String[] UP_STATE = {"عالي", "عاليه", "على", "عليه"};
    static final String[] DOWN_STATE = {"واطي", "واطيه", "واطية", "هادي"};
    static final String[] TARGET = {"خلي", "خليه", "خليها", "سيب", "سيبها", "عايز", "عاوز", "نفسي", "أريد", "اريد"};
    static final String[] ASK = {"كام", "قد", "ايه", "إيه", "مستواه", "مستوى", "شحنه"};

    /** {@link Utilities#VOLUME_UP}, {@link Utilities#VOLUME_DOWN}, or empty when the sentence is not one. */
    public static String id(String said) {
        String[] w = words(said);
        if (w.length == 0) return "";
        // a write verb with a person in it is a message about a voice, not the phone's own sound: «سجل صوت لبابا على
        // واتساب» read the preposition «على» as the state word «عالي» and turned the volume down (found 21 December on
        // a set of 816 commands written by someone else)
        if (Addressed.writes(said) && Addressed.person(said).length() > 0) return "";
        if (!has(w, THING) && !has(w, RING)) return "";
        // a question about the volume is answered, never acted on
        if (has(w, ASK)) return "";
        boolean target = has(w, TARGET);
        boolean upVerb = has(w, UP_VERB);
        boolean downVerb = has(w, DOWN_VERB);
        if (upVerb && !downVerb) return Utilities.VOLUME_UP;
        if (downVerb && !upVerb) return Utilities.VOLUME_DOWN;
        boolean upState = has(w, UP_STATE);
        boolean downState = has(w, DOWN_STATE);
        // a state word on its own is what he sees, not what he wants done: «الصوت واطي» is answered with the level and
        // then the offer to change it (owner's correction, 19 December: «أنا اللي خلطت بينهم في ١٧ ديسمبر»)
        if (!upVerb && !downVerb && !target && (upState || downState)) return "";
        if (upState && downState) return "";
        if (upState) return target ? Utilities.VOLUME_UP : Utilities.VOLUME_DOWN;
        if (downState) return target ? Utilities.VOLUME_DOWN : Utilities.VOLUME_UP;
        return "";
    }

    /** True when he said the volume is low or high and asked for nothing: the sentence is a statement to be answered. */
    public static boolean stateOnly(String said) {
        String[] w = words(said);
        if (w.length == 0) return false;
        if (!has(w, THING) && !has(w, RING)) return false;
        if (has(w, ASK)) return false;
        if (has(w, TARGET)) return false;
        if (has(w, UP_VERB) || has(w, DOWN_VERB)) return false;
        return has(w, UP_STATE) || has(w, DOWN_STATE);
    }

    /** Which way he would want it moved after saying it is low or high: the offer the answer ends with. */
    public static String offer(String said) {
        String[] w = words(said);
        if (has(w, DOWN_STATE) && !has(w, UP_STATE)) return "أعلّيه؟";
        if (has(w, UP_STATE) && !has(w, DOWN_STATE)) return "أوطّيه؟";
        return "";
    }

    /** True when the sentence is a request about the volume at all, which the route reads before asking. */
    public static boolean is(String said) {
        return id(said).length() > 0;
    }

    /**
     * True when the sound he named is the ringer and not the music: «زود الرنة» moves the ring stream, and
     * «زود الصوت» moves the music. Naming both («الصوت والرنة») is read as the music, because that is the sound the
     * phone plays when he asks about «الصوت» with no other word.
     */
    public static boolean ring(String said) {
        String[] w = words(said);
        if (w.length == 0) return false;
        return has(w, RING) && !has(w, THING);
    }

    static String[] words(String said) {
        if (said == null) return new String[0];
        String t = NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", "").trim();
        return t.length() == 0 ? new String[0] : t.split("\\s+");
    }

    static boolean has(String[] w, String[] list) {
        for (int i = 0; i < w.length; i++) {
            String b = w[i].startsWith("ال") && w[i].length() > 3 ? w[i].substring(2) : w[i];
            for (int j = 0; j < list.length; j++) {
                String t = NameSlot.norm(Normalize.of(list[j]));
                if (w[i].equals(t) || b.equals(t)) return true;
            }
        }
        return false;
    }
}
