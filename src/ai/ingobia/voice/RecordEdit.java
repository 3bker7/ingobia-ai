package ai.ingobia.voice;

/**
 * Changing or removing one saved record, decided before anything is touched.
 *
 * The rules are the ones the recording engine already holds: an amount is never invented, and nothing is written
 * without his press. What is new here is only that a record he already saved can be corrected, and that the
 * correction keeps the sentence it came from - so three weeks later the record still answers «what did he say,
 * and what did we change».
 */
public final class RecordEdit {

    /** Either the new line and the sentence to confirm it, or the reason nothing will change. */
    public static final class Out {
        public final String line;
        public final String said;
        public final boolean ok;
        Out(String line, String said, boolean ok) { this.line = line; this.said = said; this.ok = ok; }
    }

    private RecordEdit() { }

    /** The record with a corrected amount and name, plus the sentence he confirms before it is written. */
    public static Out change(RecordRow old, long piastres, String category) {
        if (old == null) return no("مش لاقي الحركة دي");
        if (piastres <= 0) return no("المبلغ لازم يبقى أكبر من صفر — مفيش حاجة اتغيرت");
        String cat = category == null ? "" : category.trim();
        if (cat.length() == 0) return no("اكتب اسم الحاجة الأول — مفيش حاجة اتغيرت");
        if (cat.length() > 40) return no("الاسم طويل أوي — مفيش حاجة اتغيرت");
        RecordRow now = old.with(piastres, cat);
        return new Out(now.line(),
                "هخليها " + Records.money(piastres) + " جنيه " + cat + " بدل " + old.text() + "؟", true);
    }

    /** The sentence he confirms before one record is removed, or the reason nothing will be removed. */
    public static Out remove(RecordRow old) {
        if (old == null) return no("مش لاقي الحركة دي");
        return new Out("", "همسح " + named(old) + " من السجل، ومش هينفع أرجّعها؟", true);
    }

    /**
     * The row as he would name it to someone else: what it was, and the day.
     *
     * «همسح ٢٠ جنيه مواصلات؟» is not enough on a screen with thirty rows, because he says «٢٠ مواصلات» three
     * times a week. The day is what makes it one row rather than a kind of row, and it is the difference between
     * him knowing what he is about to lose and hoping.
     */
    static String named(RecordRow old) {
        if (old == null) return "";
        return old.at > 0 ? old.text() + " بتاع " + Records.day(old.at) : old.text();
    }

    /**
     * What he typed in the amount box, in piastres, or -1 when it is not an amount.
     *
     * The box is filled with the record's own amount, and a fractional one is printed with the separator he reads
     * («٢٥٫٥٠»). Reading it back with a digits-only rule turned 25.50 into 255.00, so the engine's own parser is
     * used, and its -1 is the refusal.
     */
    public static long amount(String typed) {
        if (typed == null) return -1;
        /* التحويل في مكان واحد (Digits)، والقرار في محلل المحرك (Records.amount): نسخة واحدة من القاعدة */
        return Records.amount(Digits.toWestern(typed).replace(" ", ""));
    }

    private static Out no(String why) { return new Out("", why, false); }
}
