package ai.ingobia.voice;

/**
 * Rung two of the bill ladder: a picture, read by an engine on the phone, and only ever as a candidate.
 *
 * What was measured on 13 December 2026 (docs/BILL-READING-COMPARISON.md): the Arabic engine reads Arabic words
 * and Western digits correctly, and gets Arabic-Indic numerals wrong — both models, and with a digits-only pass
 * too. So this class refuses a page whose numbers are Arabic-Indic instead of turning a garbled number into a
 * record. That is the whole point of it: a route that helps on some bills and asks on the rest, never one that
 * guesses.
 *
 * The engine is a download he chooses, never something that arrives with the app.
 */
public final class PictureRead {

    /** The Arabic model, pinned by hash: a download that does not match this is thrown away, not used. */
    public static final String MODEL_URL =
            "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/ara.traineddata";
    public static final String MODEL_SHA256 =
            "e3206d3dc87fd50c24a0fb9f01838615911d25168f4e64415244b67d2bb3e729";
    public static final long MODEL_BYTES = 1432056L;

    /**
     * Said only when neither reader is there.
     *
     * It used to read «قارئ الصور مش متسطّب — نزّله الأول», which promised a download nothing in this app can
     * perform: the OCR data is pinned and declared but no code fetches it, and the pack downloader knows only
     * the speech packs. The picture reader that ships inside the app is the one that works, so the sentence
     * names the truth instead of sending him to look for a button that is not there.
     */
    public static final String NO_ENGINE = "قارئ الصور مش شغال على التليفون ده — افتح الصورة من بره أو اكتب المبلغ";
    /**
     * The attribution Apache 2.0 requires, shown where the data it covers is first offered.
     *
     * <p>The Arabic OCR model is the one thing in this app we did not make. The licence text ships in
     * docs/THIRD-PARTY-APACHE-2.0.txt and docs/THIRD-PARTY-NOTICES.md; this is the line he sees, because a notice that
     * only exists in the repository is not a notice to the person holding the phone.
     */
    public static final String OCR_ATTRIBUTION =
            "بيانات قراءة الصور من مشروع Tesseract (رخصة Apache 2.0)";
    public static final String INDIC = "الفاتورة دي بأرقام عربية — مش قادر أقراها بثقة، اكتب المبلغ";
    public static final String NOTHING = "مفيش كلام مقروء في الصورة";
    public static final String NO_AMOUNT = "قريت الصورة بس مفيش مبلغ واضح";

    /** The route that produced a reading, so a wrong number can be traced to the rung that made it. */
    public static final String ROUTE_PICTURE = "صورة";

    private PictureRead() { }

    /**
     * Does this text carry Arabic-Indic numerals? If it does, the reading is not trusted: the engine is measured
     * wrong on exactly these, and a wrong amount is worse than asking.
     */
    public static boolean hasIndicDigits(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') return true;   // ٠-٩
            if (c >= '\u06F0' && c <= '\u06F9') return true;   // ۰-۹, the same digits in Persian shape
        }
        return false;
    }

    /** Is this the model the app pinned? Size and hash, because a download is not trusted for being a download. */
    public static boolean modelOk(byte[] bytes) {
        if (bytes == null || bytes.length != MODEL_BYTES) return false;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(bytes);
            StringBuilder hex = new StringBuilder();
            for (byte b : d) {
                String h = Integer.toHexString(b & 0xff);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return MODEL_SHA256.equals(hex.toString());
        } catch (Throwable t) {
            return false;
        }
    }

    /** What the picture reader found, as a value: the text, the plan, the route, and why when there is none. */
    public static final class Result {
        public final String text;
        public final Records.Plan plan;
        public final String reason;
        public final String route;
        /** Which reading produced the amount: "both", "engine", or "" when nothing was taken. */
        public final String read;

        Result(String text, Records.Plan plan, String reason, String route) {
            this(text, plan, reason, route, plan == null ? "" : plan.read);
        }

        Result(String text, Records.Plan plan, String reason, String route, String read) {
            this.text = text == null ? "" : text;
            this.plan = plan;
            this.reason = reason == null ? "" : reason;
            this.route = route == null ? "" : route;
            this.read = read == null ? "" : read;
        }

        public boolean ok() { return plan != null && !plan.empty() && reason.length() == 0; }
    }

    /** What to say when the two readers agree on a number the text did not turn into a record. */
    public static final String ASK_BOUND = "قريت المبلغ من الصورة بس مش عارف أسميه إيه. أكده وأنت بتختار النوع";

    /**
     * The picture route when both readers were run.
     *
     * The engine's text still decides what the bill is: its word for the total, its category, its date. The digit
     * reader's agreement is used for one thing only, and only this way: it can confirm the amount the text already
     * produced. When the two agree on a number the text did not turn into a record, nothing is invented, because a
     * line with an amount and no kind is not something he can confirm; he is asked instead.
     */
    public static Result readBound(String ocrText, DigitBind.Read bound, long now) {
        Result plain = read(ocrText, now);
        if (bound == null) {
            // no second reading at all: the text alone produced this amount, and the record says so
            if (plain.plan == null) return plain;
            return new Result(plain.text, plain.plan.withRead("engine"), plain.reason, ROUTE_PICTURE, "engine");
        }
        if (!bound.ok) return new Result(plain.text, null, bound.ask, ROUTE_PICTURE, bound.source);
        if (!"both".equals(bound.source)) {
            // a reading that came from one reader is not an agreement, whatever the caller called it
            return new Result(plain.text, null, ASK_BOUND, ROUTE_PICTURE, bound.source);
        }
        long piastres = piastresOf(bound.western);
        if (piastres <= 0) return new Result(plain.text, null, NO_AMOUNT, ROUTE_PICTURE, bound.source);
        if (plain.plan != null) {
            for (Records.Line l : plain.plan.lines) {
                if (l.piastres == piastres) {
                    // both readers named the same number: that agreement is what is recorded with it
                    return new Result(plain.text, plain.plan.withRead(bound.source), "", ROUTE_PICTURE, bound.source);
                }
            }
        }
        return new Result(plain.text, null, ASK_BOUND, ROUTE_PICTURE, bound.source);
    }

    /** "240.50" as piastres, the unit the records use. Zero when it is not a number he could be shown. */
    public static long piastresOf(String western) {
        if (western == null || western.length() == 0) return 0;
        int dot = western.indexOf('.');
        String whole = dot < 0 ? western : western.substring(0, dot);
        String frac = dot < 0 ? "" : western.substring(dot + 1);
        while (frac.length() < 2) frac = frac + "0";
        if (frac.length() > 2) frac = frac.substring(0, 2);
        try {
            return Long.parseLong(whole) * 100L + Long.parseLong(frac);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Reads what the engine produced. The engine itself is not trusted; the amount is his to confirm. */
    public static Result read(String ocrText, long now) {
        String text = ocrText == null ? "" : ocrText;
        if (!ScreenText.enough(text)) return new Result(text, null, NOTHING, ROUTE_PICTURE);
        if (hasIndicDigits(text)) return new Result(text, null, INDIC, ROUTE_PICTURE);
        Records.Plan plan = BillText.plan(text, now);
        boolean anyAmount = false;
        if (plan != null) {
            for (Records.Line l : plan.lines) if (l.piastres > 0) { anyAmount = true; break; }
        }
        if (plan == null || plan.empty() || !anyAmount) return new Result(text, plan, NO_AMOUNT, ROUTE_PICTURE);
        return new Result(text, plan, "", ROUTE_PICTURE);
    }
}
