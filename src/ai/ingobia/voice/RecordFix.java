package ai.ingobia.voice;

/**
 * A correction said out loud, about the record he just made (main, 23 December): a man who cannot see the
 * screen does not delete, he corrects - «لأ، ١٥ مش ٥٠», «مش مواصلات، أكل», «امبارح مش النهاردة», «شيل اللي
 * سجلته». The rule that makes this class worth having is the one that was broken: A CORRECTION NEVER MAKES A
 * NEW RECORD. Measured on the simulator before this existed, «لأ، ١٥ مش ٥٠» came back «هيتسجلوا ٢ حركات» -
 * two rows where he had asked for one to be fixed - so the ledger would be wrong and he would never know.
 *
 * <p>Nothing here writes. It reads the sentence and says which part of the record he is changing and to what,
 * and when it cannot tell, it asks ONE question that names the last two records rather than a list.
 */
public final class RecordFix {

    public static final String AMOUNT = "AMOUNT";
    public static final String WHAT = "WHAT";
    public static final String WHEN = "WHEN";
    public static final String REMOVE = "REMOVE";
    public static final String UNSURE = "UNSURE";
    public static final String NONE = "NONE";

    /** The words that take the last record away. «شيل» alone is not one: «شيل الشنطة» is a different sentence. */
    private static final String[] REMOVE_WORDS = {"امسح", "امسحها", "امسحه", "الغيه", "الغيها", "الغي", "مسح"};
    /** Words that say the sentence is a request, not a correction of a stored record. */
    private static final String[] NOT_A_FIX = {"صحيني", "نبهني", "فكرني", "افتكر", "عايز", "عاوز", "تقدر", "ممكن",
            "عشان", "افتح", "روح", "كلم", "ابعت", "وريني", "اعمل", "احسب", "قادر", "انى", "اني", "إنى", "هاجى",
            "اجى", "اقدر", "أقدر"};

    private static final String[] REMOVE_TAIL = {"اللي سجلته", "اللي سجلتها", "اللي كتبته", "اللي حفظته",
            "آخر واحد", "اخر واحد", "آخر حركة", "اخر حركة", "آخر مصروف", "اخر مصروف"};

    public static final class Out {
        public final String kind;
        public final long piastres;   // AMOUNT: the number he wants instead
        public final String category; // WHAT: the name he wants instead
        public final String when;     // WHEN: the day he wants instead
        public final String question; // UNSURE: the one question, naming the last two records

        Out(String kind, long piastres, String category, String when, String question) {
            this.kind = kind;
            this.piastres = piastres;
            this.category = category == null ? "" : category;
            this.when = when == null ? "" : when;
            this.question = question == null ? "" : question;
        }
        static Out none() { return new Out(NONE, 0, "", "", ""); }
    }

    private RecordFix() { }

    /** True when the sentence is a correction of the record, and so must never become a record itself. */
    public static boolean isFix(String said) {
        String n = Normalize.of(said == null ? "" : said);
        if (n.length() == 0) return false;
        String[] tok = n.split("\\s+");
        for (int i = 0; i < tok.length; i++) if (in(REMOVE_WORDS, tok[i])) return true;
        for (int i = 0; i < tok.length; i++) {
            if (!"مش".equals(tok[i])) continue;
            // «مش» is a correction only in a record-shaped sentence: «عشان مش هعرف أفتكر» and «مش هعرف أصحى» are
            // requests, not corrections of a stored row, and reading them as one turned 47 held-out reminder
            // sentences into a correction of a record they never mentioned (found by the extended pass, 23 Dec)
            if (tok.length > 5) return false;
            for (int j = 0; j < tok.length; j++) if (in(NOT_A_FIX, tok[j])) return false;
            // and it must have a record shape: an amount, a pair of days, or a name after a break he dictated.
            // Without this «بعته لسارة انى مش هاجى» and «قول لمحمد انى مش عارفة اجى» were corrections of a stored
            // row instead of messages, and «مش قادر» was a correction instead of a cry for help - three wrong
            // actions on the set nobody here wrote (caught by the external gate, 23 December)
            boolean amount = false;
            for (int j = 0; j < tok.length; j++) if (Records.amountOfWord(tok[j]) > 0) amount = true;
            int at = -1;
            for (int j = 0; j < tok.length; j++) if ("مش".equals(tok[j])) { at = j; break; }
            boolean dayPair = at > 0 && at + 1 < tok.length && isDay(tok[at - 1]) && isDay(tok[at + 1]);
            boolean nameAfterBreak = afterLastBreak(said).length() > 0;
            return amount || dayPair || nameAfterBreak;
        }
        String joined = n;
        for (int i = 0; i < REMOVE_TAIL.length; i++) if (joined.contains(REMOVE_TAIL[i])) return true;
        // «لأ» on its own is the correction word, and right after a record it is a correction of that record.
        // «لأ، افتح الفيسبوك» is NOT: he is correcting a command, and the phrase-correction path owns it, so the
        // rest of the sentence has to be a record shape (an amount, a day, or a name) before this claims it.
        Correction.Said c = Correction.parse(said);
        if (!c.correction) return false;
        if (c.rest.length() == 0) return true;
        for (int i = 0; i < tok.length; i++) if (Records.amountOfWord(tok[i]) > 0) return true;
        return false;
    }

    /**
     * Read the correction. {@code lastTwo} is the last record or two in his own words, used only for the one
     * question when the sentence does not say what it is fixing.
     */
    public static Out read(String said, String lastTwo) {
        String n = Normalize.of(said == null ? "" : said);
        if (n.length() == 0) return Out.none();
        String[] tok = n.split("\\s+");

        int mish = -1;
        for (int i = 0; i < tok.length; i++) if ("مش".equals(tok[i])) { mish = i; break; }

        // --- take it away: «شيل اللي سجلته» / «امسح آخر واحد»
        for (int i = 0; i < tok.length; i++) if (in(REMOVE_WORDS, tok[i])) return new Out(REMOVE, 0, "", "", "");
        for (int i = 0; i < REMOVE_TAIL.length; i++) if (n.contains(REMOVE_TAIL[i])) return new Out(REMOVE, 0, "", "", "");

        if (mish < 0) {
            Correction.Said c = Correction.parse(said);
            if (c.correction) return new Out(UNSURE, 0, "", "", ask(lastTwo));
            return Out.none();
        }

        // --- the amount: «لأ، ١٥ مش ٥٠» - the number in front of «مش» is the one he wants
        for (int i = mish - 1; i >= 0; i--) {
            long a = Records.amountOfWord(tok[i]);
            if (a > 0) return new Out(AMOUNT, a, "", "", "");
        }

        // --- the day: «امبارح مش النهاردة» - both are days, and the one in front of «مش» is the right one
        String before = mish > 0 ? tok[mish - 1] : "";
        String after = mish + 1 < tok.length ? tok[mish + 1] : "";
        if (isDay(before) && isDay(after)) return new Out(WHEN, 0, "", before, "");

        // --- «مش عارف» and «مش فاهم» are him saying he does not know, not a new name for the record
        if (isUnsure(after)) return new Out(UNSURE, 0, "", "", ask(lastTwo));

        // --- the name: «مش مواصلات، أكل» - the break he dictated is what separates the wrong name from the right
        // one, and the normaliser takes the comma out, so the raw sentence is where the break is still visible
        String afterBreak = afterLastBreak(said);
        if (afterBreak.length() > 0) {
            String fresh = Normalize.of(afterBreak).trim();
            if (fresh.length() > 0 && !isDay(fresh)) return new Out(WHAT, 0, fresh, "", "");
        }
        StringBuilder name = new StringBuilder();
        for (int i = mish + 1; i < tok.length; i++) {
            if (Records.isGlue(tok[i])) continue;
            if (name.length() > 0) name.append(' ');
            name.append(tok[i]);
        }
        String said2 = name.toString().trim();
        if (said2.length() > 0 && !isDay(said2)) return new Out(WHAT, 0, said2, "", "");
        return new Out(UNSURE, 0, "", "", ask(lastTwo));
    }

    /** The part after the last break he dictated: «مش مواصلات، أكل» ends in «أكل». */
    static String afterLastBreak(String said) {
        String raw = said == null ? "" : said;
        int at = Math.max(raw.lastIndexOf('،'), raw.lastIndexOf(','));
        return at < 0 ? "" : raw.substring(at + 1).trim();
    }

    /** A day word, including «امبارح», which the record parser keeps in its own list of day words. */
    static boolean isDay(String w) {
        if (w == null || w.length() == 0) return false;
        return Records.isWhenWord(w) || "امبارح".equals(w) || "امبارحة".equals(w) || "النهاردة".equals(w);
    }

    /** «مش عارف» / «مش فاهم» / «مش متأكد»: he is saying he does not know, and the app has to ask. */
    static boolean isUnsure(String w) {
        return "عارف".equals(w) || "فاهم".equals(w) || "متأكد".equals(w) || "متاكد".equals(w) || "فاكر".equals(w);
    }

    /** What a landed correction leaves: the row as it now reads, and the line he hears. */
    public static final class Landed {
        public final RecordRow row;   // null after a removal
        public final String said;
        public final boolean ok;
        Landed(RecordRow row, String said, boolean ok) { this.row = row; this.said = said; this.ok = ok; }
    }

    /**
     * Land the correction on the row it belongs to (main, 23 December): the row he hears named afterwards is the
     * row that changed, and a second correction lands on THIS row, not on the one before it. The sentence names
     * the row, because without it he cannot tell whether the fix hit the right row - and cannot fix it again if
     * it did not.
     */
    public static Landed land(RecordRow current, Out fix) {
        if (current == null) return new Landed(null, "مفيش حركة تصححها. قول المصروف الأول.", false);
        if (fix == null || NONE.equals(fix.kind)) return new Landed(current, "", false);
        if (UNSURE.equals(fix.kind)) return new Landed(current, fix.question, false);
        if (REMOVE.equals(fix.kind)) return new Landed(null, "شلت آخر واحد: " + current.text() + ".", true);
        if (AMOUNT.equals(fix.kind)) {
            if (fix.piastres <= 0) return new Landed(current, "المبلغ لازم يبقى أكبر من صفر — مفيش حاجة اتغيرت", false);
            RecordRow now = current.with(fix.piastres, current.category);
            return new Landed(now, "ظبطتها: " + now.text() + ".", true);
        }
        if (WHAT.equals(fix.kind)) {
            String cat = fix.category == null ? "" : fix.category.trim();
            if (cat.length() == 0) return new Landed(current, "اسم إيه؟ مفيش حاجة اتغيرت", false);
            if (current.piastres <= 0) {
                return new Landed(current.with(0, cat), "ظبطتها: " + cat + "، بس المبلغ لسه ناقص.", true);
            }
            RecordRow now = current.with(current.piastres, cat);
            return new Landed(now, "ظبطتها: " + now.text() + ".", true);
        }
        if (WHEN.equals(fix.kind)) {
            RecordRow now = current.withWhen(fix.when);
            return new Landed(now, "ظبطتها: " + now.text() + (now.when.length() > 0 ? " " + now.when : "") + ".", true);
        }
        return new Landed(current, "", false);
    }

    /** One question, with the last two records by name - not a list of everything he ever recorded. */
    static String ask(String lastTwo) {
        String t = lastTwo == null ? "" : lastTwo.trim();
        if (t.length() == 0) return "تصحح إيه؟ قول مثلًا «لأ، ١٥ مش ٥٠» أو «مش مواصلات، أكل».";
        return "تصحح إيه؟ آخر حاجتين: " + t + ".";
    }

    static boolean in(String[] list, String w) {
        for (int i = 0; i < list.length; i++) if (list[i].equals(w)) return true;
        return false;
    }
}
