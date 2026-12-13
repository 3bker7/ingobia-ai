package ai.ingobia.voice;

import java.util.List;

/**
 * The number on a bill, read twice and only taken when the two readings agree.
 *
 * The Arabic engine knows where every word sits on the page, so it can say which number belongs to «الإجمالي».
 * It is not good at Arabic-Indic digits. The small digit reader is good at digits and knows nothing about meaning.
 * Neither of them is trusted with money on its own: when they agree the number is taken and the record says both
 * readings produced it; when they disagree, or only one of them found anything, the number is not taken and he is
 * asked. That is the rule he stated, and it is the reason this class exists instead of one reader calling the other.
 */
public final class DigitBind {

    /** One word the engine placed on the page. Coordinates are pixels in the picture it read. */
    public static final class Word {
        public final String text;
        public final int left;
        public final int top;
        public final int right;
        public final int bottom;

        public Word(String text, int left, int top, int right, int bottom) {
            this.text = text == null ? "" : text;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        int height() {
            return Math.max(1, bottom - top + 1);
        }

        @Override public String toString() {
            return text + "[" + left + "," + top + "," + right + "," + bottom + "]";
        }
    }

    /** What came of the two readings. */
    public static final class Read {
        public final boolean ok;
        public final String western;   // the amount both agreed on, or "" when they did not
        public final String engine;    // the engine's own reading of that number, as it wrote it
        public final String digits;    // the digit reader's reading of the same place
        public final String source;    // "both" when it was taken, otherwise why it was not
        public final String ask;       // the sentence to put in front of him when it was not taken

        Read(boolean ok, String western, String engine, String digits, String source, String ask) {
            this.ok = ok;
            this.western = western == null ? "" : western;
            this.engine = engine == null ? "" : engine;
            this.digits = digits == null ? "" : digits;
            this.source = source;
            this.ask = ask == null ? "" : ask;
        }

        @Override public String toString() {
            return ok ? western + " (both readers)" : "ask: " + ask;
        }
    }

    /** The words a bill prints beside the number that matters. */
    private static final String[] TOTAL_WORDS = {
        "الإجمالي", "الاجمالي", "الإجمالى", "الاجمالى", "المجموع", "اجمالي", "إجمالي", "total", "amount due"
    };

    private DigitBind() {
    }

    /**
     * @param gray  the picture the engine read, one byte per pixel, so the digit reader can look at the same place
     * @param words the engine's words with their boxes, in any order
     */
    public static Read bind(DigitNet net, byte[] gray, int w, int h, List<Word> words) {
        if (words == null || words.isEmpty()) {
            return new Read(false, "", "", "", "ask-none", "مش لاقي رقم الإجمالي في الصورة. اكتبه لي.");
        }
        Word anchor = null;
        for (Word word : words) {
            if (isTotal(word.text)) {
                anchor = word;
                break;
            }
        }
        if (anchor == null) {
            return new Read(false, "", "", "", "ask-none", "مش لاقي كلمة الإجمالي في الصورة. اكتب الرقم اللي شايفه.");
        }
        Word beside = nearestNumber(anchor, words);
        if (beside == null) {
            return new Read(false, "", "", "", "ask-none", "مش لاقي رقم جنب «الإجمالي». اكتبه لي.");
        }
        String engine = amount(beside.text);
        String digits = "";
        if (net != null && gray != null && w > 0 && h > 0) {
            int x0 = Math.max(0, beside.left);
            int y0 = Math.max(0, beside.top);
            int x1 = Math.min(w - 1, beside.right);
            int y1 = Math.min(h - 1, beside.bottom);
            if (x1 >= x0 && y1 >= y0) {
                int cw = x1 - x0 + 1;
                int ch = y1 - y0 + 1;
                byte[] crop = new byte[cw * ch];
                for (int y = 0; y < ch; y++) {
                    System.arraycopy(gray, (y0 + y) * w + x0, crop, y * cw, cw);
                }
                DigitLine.Read read = DigitLine.read(net, crop, cw, ch);
                if (!read.refused) {
                    digits = amount(read.text);
                }
            }
        }
        return judge(engine, digits, beside.text);
    }

    /**
     * The rule itself, once both readings exist: the same amount twice is taken, and anything else is a question.
     *
     * It is its own method so the rule can be put in front of a dozen receipts without a picture and without a
     * network. The locating and the reading are the parts that need a phone; this is the part that decides whether
     * money is touched. One reader alone never reaches "taken": a missing second reading is an ask, not a pass.
     */
    public static Read judge(String engine, String digits, String beside) {
        String seen = beside == null ? "" : beside;
        if (engine == null && digits == null) {
            return new Read(false, "", seen, "", "ask-none",
                    "الرقم اللي جنب «الإجمالي» مش واضح. اكتبه لي وأنت بتأكد.");
        }
        if (engine == null) {
            return new Read(false, "", "", digits, "ask-digits",
                    "قريت رقم «" + digits + "» ومش متأكد منه. الإجمالي كام؟");
        }
        if (digits == null) {
            return new Read(false, "", engine, "", "ask-engine",
                    "قريت رقم «" + engine + "» ومش متأكد منه. الإجمالي كام؟");
        }
        if (engine.equals(digits)) {
            return new Read(true, engine, engine, digits, "both", "");
        }
        return new Read(false, "", engine, digits, "ask-both",
                "الرقم مش واضح عندي: قريته «" + engine + "» مرة و«" + digits + "» مرة تانية. الإجمالي كام؟");
    }

    /**
     * A reading the digit reader produced on its own, with no word to tie it to.
     *
     * It is never an agreement and never a taken amount: the reader knows digits and nothing about meaning, so the
     * most it can do is put a number in front of him and ask. This exists because a caller used to build an
     * agreeing Read out of one reader, which is the one thing the rule forbids.
     */
    public static Read digitsOnly(String western, String digits) {
        String shown = digits == null || digits.length() == 0 ? western : digits;
        String text = shown == null ? "" : shown;
        return new Read(false, "", "", text, "ask-digits",
                "قريت رقم «" + text + "» من الصورة بس مش عارف أسميه إيه. أكده وأنت بتختار النوع");
    }

    static boolean isTotal(String text) {
        String bare = bare(text);
        for (String word : TOTAL_WORDS) {
            if (bare.equals(bare(word))) {
                return true;
            }
        }
        return false;
    }

    /** The nearest word on the anchor's own line that carries a digit. */
    static Word nearestNumber(Word anchor, List<Word> words) {
        Word best = null;
        int bestGap = Integer.MAX_VALUE;
        int reach = anchor.height() * 4;
        for (Word word : words) {
            if (word == anchor || !hasDigit(word.text)) {
                continue;
            }
            int overlap = Math.min(anchor.bottom, word.bottom) - Math.max(anchor.top, word.top) + 1;
            if (overlap < Math.min(anchor.height(), word.height()) / 2) {
                continue;
            }
            int gap;
            if (word.right < anchor.left) {
                gap = anchor.left - word.right;
            } else if (word.left > anchor.right) {
                gap = word.left - anchor.right;
            } else {
                gap = 0;
            }
            if (gap > reach) {
                continue;
            }
            if (gap < bestGap) {
                bestGap = gap;
                best = word;
            }
        }
        return best;
    }

    static boolean hasDigit(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (Digits.isDigit(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * A printed amount, or nothing. Only shapes a bill actually prints are accepted: digits with an optional
     * thousands grouping and at most two decimals. Anything else is not guessed at, because the next step for a
     * number this app is not sure of is a question, never a stored amount.
     */
    public static String amount(String text) {
        if (text == null) {
            return null;
        }
        StringBuilder keep = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Digits.isDigit(c) || c == '.' || c == ',' || c == Digits.DECIMAL_AR || c == Digits.THOUSANDS_AR) {
                keep.append(c);
            }
        }
        String s = keep.toString();
        if (s.length() == 0) {
            return null;
        }
        if (Digits.ambiguous(s)) {
            return null;
        }
        s = Digits.toWestern(s);
        if (!s.matches("[0-9]{1,3}(,[0-9]{3})+(\\.[0-9]{1,2})?") && !s.matches("[0-9]+(\\.[0-9]{1,2})?")) {
            return null;
        }
        // a leading zero is how a misread looks, not how a total is printed: «0.50» is fine, «0240» is not
        if (s.length() > 1 && s.charAt(0) == '0' && s.charAt(1) >= '0' && s.charAt(1) <= '9') {
            return null;
        }
        return s.replace(",", "");
    }

    /** The letters of a word, without diacritics, tatweel, punctuation or the alef variants a print plays with. */
    static String bare(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u064B' && c <= '\u0652') {
                continue;                       // diacritics
            }
            if (c == '\u0640' || c == ':' || c == '.' || c == '\u060C' || c == '\u061B') {
                continue;                       // tatweel, colon, comma, semicolon
            }
            if (c == '\u0623' || c == '\u0625' || c == '\u0622') {
                out.append('\u0627');           // alef with hamza reads as alef
            } else if (c == '\u0649') {
                out.append('\u064A');           // alef maqsura reads as ya
            } else if (c == '\u0629') {
                out.append('\u0647');           // ta marbuta reads as ha
            } else if (c != ' ') {
                out.append(Character.toLowerCase(c));
            }
        }
        return out.toString();
    }
}
