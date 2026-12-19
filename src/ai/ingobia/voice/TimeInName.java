package ai.ingobia.voice;

/**
 * A time phrase is not a name.
 *
 * <p>Owner's blind set, 18 December: «كلم الدكتور على الموبايل بعد نص ساعة» and «كلم مها بعد نص ساعة» both placed a call -
 * «بعد نص ساعة» went into the name and the app rang whoever it found. A call that has been placed cannot be taken back,
 * so a call sentence that carries a time asks before it rings.
 */
public final class TimeInName {

    private TimeInName() { }

    /** The words that start a time phrase, and the units that finish it. */
    static final String[] STARTS = {"بعد", "بعدين", "خلال", "بعدما"};
    static final String[] UNITS = {"دقيقة", "دقيقه", "دقايق", "دقائق", "ساعة", "ساعه", "ساعات", "ساعتين",
        "نص", "ربع", "تلت", "يوم", "اسبوع", "شهر", "ثانية", "ثواني"};

    /** The days and parts of the day: a call that carries one is a call he has not said when to make. */
    static final String[] DAYS = {"بكره", "بكرة", "النهارده", "النهاردة", "غدا", "الصبح", "صباحا", "الضهر", "الظهر",
        "العصر", "المغرب", "بالليل", "بالعشا", "بعدين"};

    /** True when the sentence names a day or a part of the day: «كلم ماما بكرة» is not «كلم ماما» now. */
    public static boolean dayHas(String said) {
        if (said == null) return false;
        String[] t = IngobiaModel.norm(said).split(" ");
        for (int i = 0; i < t.length; i++) {
            for (int k = 0; k < DAYS.length; k++) {
                if (t[i].equals(IngobiaModel.norm(DAYS[k]))) return true;
            }
        }
        return false;
    }

    /** True when the sentence carries a length of time, wherever it sits: «بعد نص ساعة»، «بعد ١٠ دقايق». */
    public static boolean has(String said) {
        if (said == null) return false;
        String[] t = IngobiaModel.norm(said).split(" ");
        for (int i = 0; i < t.length; i++) {
            if (!isStart(t[i])) continue;
            for (int k = i + 1; k < t.length && k <= i + 4; k++) {
                if (isUnit(t[k])) return true;
            }
        }
        return false;
    }

    /**
     * The sentence without its time phrase: «كلم مها بعد نص ساعة» is «كلم مها». A name that is only a time («كلم بعد نص
     * ساعة») comes back with no name at all, which is the question the app has to ask.
     */
    public static String without(String said) {
        if (said == null) return "";
        String[] t = IngobiaModel.norm(said).split(" ");
        StringBuilder b = new StringBuilder();
        int i = 0;
        while (i < t.length) {
            if (isStart(t[i])) {
                int j = i + 1;
                while (j < t.length && (isUnit(t[j]) || isNumber(t[j]) || t[j].equals("و") || t[j].equals("نص"))) j++;
                i = j;
                continue;
            }
            if (b.length() > 0) b.append(' ');
            b.append(t[i]);
            i++;
        }
        return b.toString().trim();
    }

    static boolean isStart(String w) {
        for (int i = 0; i < STARTS.length; i++) if (w.equals(STARTS[i])) return true;
        return false;
    }

    static boolean isUnit(String w) {
        String bare = w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
        for (int i = 0; i < UNITS.length; i++) if (bare.equals(UNITS[i]) || w.equals(UNITS[i])) return true;
        return false;
    }

    static boolean isNumber(String w) {
        for (int i = 0; i < w.length(); i++) if (Character.isDigit(w.charAt(i))) return true;
        String[] nums = {"نص", "ربع", "تلت", "واحد", "اتنين", "تلات", "تلاتة", "اربعة", "خمسة", "ستة", "سبعة",
            "تمانية", "تسعة", "عشرة", "عشر"};
        for (int i = 0; i < nums.length; i++) if (w.equals(nums[i])) return true;
        return false;
    }
}
