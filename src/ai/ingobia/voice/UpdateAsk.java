package ai.ingobia.voice;

/**
 * «امتى التحديث الجديد» — the update, answered instead of met with silence.
 *
 * <p>Owner's seventh set (20 December): four sentences about the update reached no command at all and the app said
 * nothing - «امتى التحديث الجديد»، «فيه تحديث جديد»، «التحديث فين»، «عايز أحدث التطبيق». Silence is the worst answer
 * this app can give, and this is the family he asked about by name: the update card, its size, and no download
 * without his press.
 *
 * <p>Since 7.83 the app checks nothing in the background - he asked for that - so the honest answer is not a version
 * number it would have to go and fetch: it is where the answer is, which is the card in the app. The line says that,
 * and it says the one thing that matters about his data: the update is small and it does not start on its own.
 */
public final class UpdateAsk {

    private UpdateAsk() { }

    public static final String LINE = "مفيش فحص في الخلفية — افتح التطبيق وبص على كارت التحديث، هو اللي يقولك فيه جديد ولا لأ وحجمه قد إيه، ومش بينزّل غير لما تدوس";

    /** The words that make a sentence about the update, and the ones that make it a question about it. */
    static final String[] WORDS = {"تحديث", "التحديث", "تحديثات", "update", "updates"};
    static final String[] ASKS = {"امتى", "إمتى", "امتي", "فين", "فيه", "في", "ايه", "إيه", "عايز", "أحدث",
        "احدث", "أحدثه", "حدث", "حدثه", "حدثلي", "نزل", "أنزل", "نزّل", "when", "where", "how"};

    /** True when he is asking about the update itself, not updating an app he named. */
    public static boolean is(String said) {
        if (said == null) return false;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return false;
        String[] w = n.split("\\s+");
        boolean about = false, asks = false;
        for (int i = 0; i < w.length; i++) {
            for (int k = 0; k < WORDS.length; k++) if (w[i].equals(WORDS[k])) about = true;
            for (int k = 0; k < ASKS.length; k++) if (w[i].equals(ASKS[k])) asks = true;
        }
        // «حدّث واتساب» names an app: that is an open or a refusal, not this question
        if (!about) return false;
        for (int i = 0; i < w.length; i++) if (KnownApps.exact(w[i])) return false;
        return asks;
    }
}
