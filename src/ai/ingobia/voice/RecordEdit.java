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
        return new Out("", "همسح " + old.text() + " من السجل، ومش هينفع أرجّعها؟", true);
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
        StringBuilder kept = new StringBuilder();
        String ar = "٠١٢٣٤٥٦٧٨٩";
        for (int i = 0; i < typed.length(); i++) {
            char c = typed.charAt(i);
            int a = ar.indexOf(c);
            if (c >= '0' && c <= '9') kept.append(c);
            else if (a >= 0) kept.append((char) ('0' + a));
            else if (c == '.' || c == '٫' || c == ',' || c == ' ') kept.append(c);
        }
        return Records.amount(kept.toString());
    }

    private static Out no(String why) { return new Out("", why, false); }
}
