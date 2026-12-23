package ai.ingobia.voice;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * «احسب ٢٥ في ٤» answered in words, without opening any app. A small safe parser, never eval: it reads
 * Arabic and Latin digits, the spoken operators, percentages and parentheses, and says «مش فاهم العملية»
 * rather than guessing when it cannot read the sentence.
 *
 * The arithmetic is decimal, not binary floating point: «٠٫١ زايد ٠٫٢» is ٠٫٣, and «١٩٫٩٩ في ٣» is ٥٩٫٩٧ to
 * the fils, because this is used for money. Division keeps ten places and rounds half up; a root is the one
 * place that still uses floating point, because a square root is never a price and BigDecimal's own sqrt
 * needs an Android version his phone does not have.
 */
public final class Calc {

    private Calc() { }

    public static final String UNSURE = "مش فاهم العملية";

    /**
     * The phone's contact book, as much of it as an operation needs: is this word a person?
     *
     * <p>«زايد» is a name in Egypt, and the rule that decides a name is the phone's address book and not the language
     * is the owner's own (decision-1063, «معاد»). The app sets this from Contacts; the mirror sets it from its own
     * name pool, so the measurement and the phone decide the same way.
     */
    public interface People { boolean isPerson(String word); }

    private static People people = null;

    public static void people(People p) { people = p; }

    /** Whether this word is somebody in the phone's book, with or without its article or its «ل». */
    public static boolean named(String w) {
        if (w == null || w.length() < 2) return false;
        People p = people;
        if (p == null) return false;
        if (p.isPerson(w)) return true;
        if (w.length() > 2 && w.startsWith("ال") && p.isPerson(w.substring(2))) return true;
        if (w.length() > 2 && w.startsWith("ل") && p.isPerson(w.substring(1))) return true;
        if (w.length() > 3 && w.startsWith("لل") && p.isPerson(w.substring(2))) return true;
        return false;
    }

    /**
     * The verbs that make a sentence an order to somebody, not a sum: «ابعت ٢ رسايل لزايد ٣ مرات» is a message, and
     * reading it as arithmetic would send nothing and answer «٥» (the release gate, 21 December).
     */
    static final String[] ORDER_VERBS = {
        "ابعت", "بعت", "ابعتها", "رساله", "رسالة", "رسايل", "رسائل", "كلم", "كلمه", "اتصل", "اتصلب", "رن",
        "قول", "قوله", "بلغ", "اسال", "اسأل", "ساله", "جاوب", "رد", "واتس", "واتساب", "ماسنجر", "مسج", "sms"
    };

    /** Whether the sentence asks him to send or say something to somebody. */
    static boolean ordersSomeone(String said) {
        if (said == null) return false;
        String n = " " + NameSlot.norm(Normalize.of(said)) + " ";
        for (int i = 0; i < ORDER_VERBS.length; i++) {
            if (n.indexOf(" " + ORDER_VERBS[i]) >= 0) return true;
        }
        return false;
    }

    /** Division keeps this many places; more is noise for a spoken answer. */
    static final int SCALE = 10;

    /** The answer as an exact decimal, or null when the sentence is not an arithmetic it can do. */
    public static BigDecimal value(String said) {
        if (said == null) return null;
        if (ordersSomeone(said)) return null;
        String s = words(said);
        try {
            P p = new P(s);
            Val v = p.expr();
            p.ws();
            if (!p.done()) return null;
            if (v == null || v.pct) return null;      // a bare percentage is not an answer
            return v.v;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * A sentence that is only numbers and operators, so it is a calculation even with no verb in it: «٥٢ زايد ٣٨» and
     * «٣ في ٧» and «٢٥٠٠ على ٥» were refused for having no verb while the answer was sitting right there. Money is
     * never a sum: «فاتورة الكهربا ٣٠٠ في شهر ١٢» is a bill, not a multiplication.
     */
    public static boolean isSum(String said) {
        if (said == null || said.length() == 0) return false;
        // the cheap gate first: this runs on every sentence that reaches the frame, and the normalising pass below
        // cost the basics 30 ms a sentence (OfflineTest, 16 December: 532 ms against a 500 ms ceiling)
        // two digits at least, counted on the sentence as it is: most commands have none and stop here
        int digits = 0;
        for (int i = 0; i < said.length(); i++) {
            char c = said.charAt(i);
            if ((c >= '0' && c <= '9') || (c >= 0x0660 && c <= 0x0669)) digits++;
        }
        // one number is a sum when the operation is written on it: «الجذر التربيعي ٨١»
        if (digits < 2) return said.indexOf("جذر") >= 0;
        // an order to somebody is not a sum, whatever numbers are in it: «ابعت ٢ رسايل لزايد ٣ مرات» must not come
        // back as ٥ (the release gate, 21 December)
        if (ordersSomeone(said)) return false;
        // the operator itself may have lost or doubled a letter, and the gate has to see it repaired or it turns the
        // sentence away before the sum is ever read (21 December, the fourth held-out seed)
        said = repairPlus(said);
        // «علي» is how the normaliser writes «على», and it was missing: «١ على ٨» and «٢٥٠٠ على ٥» were refused
        // while «٥٢ زايد ٣٨» passed (16 December)
        // «زاييد» and «زاد» are how the recogniser hands back «زايد»: a letter doubled or dropped, and the answer
        // was sitting in the sentence while the app asked «أحسب إيه؟» (found 21 December on the second held-out set,
        // three rows). A bounded table, not a general corrector: only inside a sentence that already has two numbers.
        String[] quick = {"في ", "على ", "علي ", "زايد", "زاييد", "زاد", "ناقص", "زائد", "ضرب", "قسم", "+", "-", "×", "÷"};
        boolean hasOp = false;
        for (int i = 0; i < quick.length; i++) if (said.indexOf(quick[i]) >= 0) { hasOp = true; break; }
        if (!hasOp) return false;
        String s = Numbers.digits(said);
        String[] money = {"جنيه", "جنية", "فاتوره", "فاتورة", "دفعت", "سعر", "بكام", "قرض", "قسط", "مرتب", "ايراد"};
        for (int i = 0; i < money.length; i++) if (s.indexOf(money[i]) >= 0) return false;
        int nums = 0;
        String[] tok = s.trim().split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            String t = tok[i].replaceAll("[^0-9.]", "");
            if (t.length() > 0 && t.matches("[0-9.]+")) nums++;
        }
        if (nums < 2 && s.indexOf("جذر") < 0) return false;
        String[] ops = {" في ", " على ", " علي ", " زايد ", " ناقص ", " زائد ", "ضرب", "قسمه", "قسمة", "جذر",
                "+", "-", "×", "÷"};
        for (int i = 0; i < ops.length; i++) if (s.indexOf(ops[i]) >= 0) return true;
        return false;
    }

    /** The sentence to say: the number in Arabic digits, or that it did not understand. */
    public static String answer(String said) {
        BigDecimal v = value(said);
        if (v == null) return UNSURE;
        return trim(v);
    }

    /**
     * The answer to a sum with a filler word in front: «خلاص كام ٤ زايد ٤»، «معلش احسبلي ٤ على ٤»، «طيب كام ٤ زايد ٤»
     * all said «مش فاهم العملية» while the same sums without the word in front came to eight (found 23 December,
     * measuring the detail instead of the label). The lead rule already runs in front of every other request; this is
     * the one reading it never reached. The sentence as heard is read first, and the word comes off only when that
     * reading leads nowhere - so a sum that already worked cannot change.
     */
    public static String answerAfterLead(String said) {
        String a = answer(said);
        if (!UNSURE.equals(a)) return a;
        String bare = Lead.strip(said);
        if (bare.length() > 0 && !bare.equals(said)) {
            String b = answer(bare);
            if (b != null && b.length() > 0 && !UNSURE.equals(b)) return b;
        }
        // a word in front that no list knows: «كويس كام ٤ زايد ٤»، «تمام كام ٤ زايد ٤». One word off, then two, and
        // only when what is left is a sum - the answer itself is the proof that the rest reads as a command
        String[] cut = Lead.peeled(said, 2);
        for (int i = 0; i < cut.length; i++) {
            // and what is left has to be a sum, not a number on its own: «احسب في ٤» - a misheard sentence - was
            // peeled down to «٤» and answered four (caught by the suite's verb sweep, 24 December)
            if (!isSum(cut[i])) continue;
            String c = answer(cut[i]);
            if (c != null && c.length() > 0 && !UNSURE.equals(c)) return c;
        }
        return a;
    }

    /** A number as he would say it: no trailing zeros, no exponent, Arabic-Indic digits. */
    public static String trim(BigDecimal v) {
        BigDecimal s = v.stripTrailingZeros();
        if (s.scale() < 0) s = s.setScale(0);
        return toArabicDigits(s.toPlainString());
    }

    public static String trim(double v) {
        return trim(new BigDecimal(String.valueOf(v)));
    }

    public static String toArabicDigits(String s) {
        char[] a = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') sb.append(a[ch - '0']);
            else if (ch == '.') sb.append('٫');
            else sb.append(ch);
        }
        return sb.toString();
    }

    /** Arabic-Indic digits to Latin, then the spoken operators to symbols, then drop the filler words. */
    /** The numbers he says as words, the way a shop writes them. */
    private static final String[][] SPOKEN = {
            {"واحد", "1"}, {"اتنين", "2"}, {"اثنين", "2"}, {"تلاته", "3"}, {"تلاتة", "3"}, {"ثلاثة", "3"},
            {"اربعه", "4"}, {"أربعة", "4"}, {"اربع", "4"}, {"خمسه", "5"}, {"خمسة", "5"}, {"سته", "6"}, {"ستة", "6"},
            {"سبعه", "7"}, {"سبعة", "7"}, {"تمانيه", "8"}, {"تمانية", "8"}, {"ثمانيه", "8"}, {"ثمانية", "8"}, {"تسعه", "9"}, {"تسعة", "9"},
            {"عشره", "10"}, {"عشرة", "10"},
            {"حداشر", "11"}, {"اتناشر", "12"}, {"تلتاشر", "13"}, {"اربعتاشر", "14"}, {"خمستاشر", "15"},
            {"ستاشر", "16"}, {"سبعتاشر", "17"}, {"تمنتاشر", "18"}, {"تسعتاشر", "19"},
            {"عشرين", "20"}, {"تلاتين", "30"}, {"اربعين", "40"}, {"خمسين", "50"}, {"خمسينه", "50"}, {"ستين", "60"},
            {"سبعين", "70"}, {"تمانين", "80"}, {"تسعين", "90"},
            {"ميه", "100"}, {"مية", "100"}, {"مائة", "100"}, {"ميتين", "200"}, {"متين", "200"},
            {"تلتميه", "300"}, {"ربعميه", "400"}, {"خمسميه", "500"}, {"ستميه", "600"}, {"سبعميه", "700"},
            {"تمنميه", "800"}, {"تسعميه", "900"}, {"الف", "1000"}, {"ألف", "1000"}
    };

    private static final java.util.Map<String, Long> SPOKEN_MAP = buildSpoken();

    private static java.util.Map<String, Long> buildSpoken() {
        java.util.Map<String, Long> m = new java.util.HashMap<String, Long>();
        for (int i = 0; i < SPOKEN.length; i++) {
            m.put(NameSlot.norm(Normalize.of(SPOKEN[i][0])), Long.valueOf(SPOKEN[i][1]));
        }
        return m;
    }

    /**
     * The numbers he says in words, as digits, before anything else reads the sentence.
     *
     * <p>«ميه وستين على أربعة» was not a sum at all: the calculator only knew digits, so every spoken number made
     * the sentence unreadable and it asked (Muse's forty lines, 17 December: eight calculation rows, the largest
     * single cluster that asked instead of acting). The parts of a spoken number are added the way he says them -
     * «مية وستين» is 160 and «خمسه وأربعين» is 45 - and only a run of number words joined by «و» is joined; every
     * other «و» stays the addition it was.
     */
    /**
     * Whether one word is a number he says («مية»، «تمانين»، «ستميه»), with the «و» the recogniser glues in front
     * of it («وعشرين») counted as part of the number.
     *
     * <p>Two other rules ask this: the signal, so a sentence whose numbers are all words is still a sum, and the
     * splitter, so the «و» inside a number is not read as a second request (Muse's forty lines, 17 December).
     */
    /** The value of one spoken number («ميه» is 100), or -1 when the word is not one. */
    public static long spokenValue(String w) {
        if (w == null) return -1;
        String t = NameSlot.norm(Normalize.of(w));
        if (t.length() == 0) return -1;
        Long v = SPOKEN_MAP.get(t);
        if (v != null) return v.longValue();
        if (t.length() > 1 && t.charAt(0) == 'و') {
            v = SPOKEN_MAP.get(t.substring(1));
            if (v != null) return v.longValue();
        }
        return -1;
    }

    public static boolean isSpoken(String w) {
        if (w == null) return false;
        String t = NameSlot.norm(Normalize.of(w));
        if (t.length() == 0) return false;
        if (SPOKEN_MAP.containsKey(t)) return true;
        return t.length() > 1 && t.charAt(0) == 'و' && SPOKEN_MAP.containsKey(t.substring(1));
    }

    static String spoken(String s) {
        if (s == null || s.length() == 0) return s;
        String[] t = s.split(" ");
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < t.length) {
            Long v = SPOKEN_MAP.get(t[i]);
            if (v == null) {
                if (out.length() > 0) out.append(' ');
                out.append(t[i]);
                i++;
                continue;
            }
            long total = v.longValue();
            int j = i + 1;
            // «خمسه عشر» و«ثمانية عشر»: the teens are written as a unit and the word «عشر» after it, and the
            // recogniser writes them that way as often as «خمستاشر» (Muse's forty lines: «ثمانية عشر»)
            if (j < t.length && ("عشر".equals(t[j]) || "عشرة".equals(t[j])) && total >= 3 && total <= 9) {
                total += 10;
                j++;
            }
            // «مية وستين»: the «و» joins two parts of one number. The recogniser writes it both ways - a word of
            // its own («مية و ستين») and glued to the next one («مية وستين» is «وستين») - so both are read, and
            // only while what follows is a number too. «واحد» is a number by itself, so it is never split.
            while (j < t.length) {
                if ("و".equals(t[j]) && j + 1 < t.length && SPOKEN_MAP.get(t[j + 1]) != null) {
                    total += SPOKEN_MAP.get(t[j + 1]).longValue();
                    j += 2;
                    continue;
                }
                Long glued = null;
                if (t[j].length() > 1 && t[j].charAt(0) == 'و' && SPOKEN_MAP.get(t[j]) == null) {
                    glued = SPOKEN_MAP.get(t[j].substring(1));
                }
                if (glued == null) break;
                total += glued.longValue();
                j += 1;
            }
            if (out.length() > 0) out.append(' ');
            out.append(total);
            i = j;
        }
        return out.toString();
    }

    /**
     * «زايد» with one letter damaged is still plus.
     *
     * <p>8.29 learned two spellings, «زاييد» and «زاد». The recogniser's four faults produce more of them, and every
     * one of them left the answer sitting in the sentence while the app said «مش فاهم العملية»: «كام ١٨ زاايد ١٨»
     * (doubled), «كام ١٨ زيد ١٨» (dropped), «كام ١٨ زاظيد ١٨» (inserted) and «كام ١٨ زادي ١٨» (swapped), all four
     * rows of the fourth held-out seed (21 December). One rule instead of two spellings: a word one fault from «زايد»
     * is «زايد», and only inside a sentence that already has two numbers - the same condition the sum gate uses, so a
     * name that happens to sit one letter from «زايد» in a sentence with one number is left alone.
     */
    static String repairPlus(String said) {
        if (said == null || said.length() == 0) return said;
        int digits = 0;
        for (int i = 0; i < said.length(); i++) {
            char c = said.charAt(i);
            if ((c >= '0' && c <= '9') || (c >= 0x0660 && c <= 0x0669)) digits++;
        }
        if (digits < 2) return said;
        String[] tok = said.trim().split("\\s+");
        boolean changed = false;
        for (int i = 0; i < tok.length; i++) {
            if (tok[i].equals("زايد") || tok[i].length() < 3) continue;
            // the name beats the operation: a word the phone's book knows as a person is a person, and «لزايد» is
            // that name with its «ل» (the release gate, 21 December - «زايد» is a name in Egypt, and the ruling on
            // «معاد» was that the address book decides, not the language, decision-1063)
            if (named(tok[i])) continue;
            if (Repair.oneEdit(tok[i], "زايد")) { tok[i] = "زايد"; changed = true; }
        }
        if (!changed) return said;
        StringBuilder out = new StringBuilder(" ");
        for (int i = 0; i < tok.length; i++) {
            if (i > 0) out.append(' ');
            out.append(tok[i]);
        }
        return out.append(' ').toString();
    }

    public static String words(String said) {
        String s = spoken(NameSlot.norm(said));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 0x0660 && ch <= 0x0669) sb.append((char) ('0' + (ch - 0x0660)));
            else if (ch >= 0x06F0 && ch <= 0x06F9) sb.append((char) ('0' + (ch - 0x06F0)));
            else if (ch == '٫') sb.append('.');
            else sb.append(ch);
        }
        // the sign may be glued to the number («25%»), so it gets its own spaces before anything else
        s = " " + sb.toString().replace("%", " % ") + " ";
        s = s.replaceAll("\\s+", " ");
        s = repairPlus(s);
        // percentages first, and «بالمية من» is a multiplication by a hundredth: «٢٠ بالمية من ٣٠٠»
        String[][] pct = {
                {" بالميه من ", " % * "}, {" في الميه من ", " % * "}, {" بالمية من ", " % * "},
                {" في المية من ", " % * "}, {" بالميه ", " % "}, {" في الميه ", " % "},
                {" بالمية ", " % "}, {" في المية ", " % "}, {" % من ", " % * "}, {" % ", " % "}
        };
        for (int i = 0; i < pct.length; i++) s = s.replace(pct[i][0], pct[i][1]);
        String[][] ops = {
                {" زايد ", " + "}, {" زاييد ", " + "}, {" زاد ", " + "}, {" زياده ", " + "}, {" و ", " + "},
                {" بالاضافه الي ", " + "}, {" جمع ", " + "},
                {" ناقص ", " - "}, {" ناقصه ", " - "}, {" سالب ", " - "}, {" طرح ", " - "},
                {" في ", " * "}, {" ضرب ", " * "}, {" مضروب في ", " * "}, {" × ", " * "},
                {" علي ", " / "}, {" تقسيم ", " / "}, {" مقسوم علي ", " / "}, {" ÷ ", " / "},
                {" قسمه ", " / "}, {" قسمة ", " / "},
                {" تربيع ", " ^ 2 "}, {" اس 2 ", " ^ 2 "}, {" ^ ", " ^ "},
                {" جذر ", " sqrt "}, {" الجذر التربيعي ", " sqrt "}
        };
        for (int i = 0; i < ops.length; i++) s = s.replace(ops[i][0], ops[i][1]);
        // «اطرح ٤٥ من ١٠٠»: «من» is the subtraction when the verb he opened with is a subtraction, and «من» on its
        // own stays what it is in «٥٠ بالمية من ٦٠٠» - the percentage took it first, above
        if (s.startsWith(" اطرح ") || s.startsWith(" ناقص ") || s.startsWith(" طرح ")) s = s.replace(" من ", " - ");
        // the verb he opens with is not part of the sum, and neither is the softening around it: «اضرب ١٢ في ١٢» and
        // «عايز أعرف ١٥ في المية من ٤٠٠» were refused while the arithmetic was sitting in them (16 December)
        String[] drop = {" احسب ", " كام ", " يساوي ", " كم ", " الناتج ", " = ", " باين ", " ايه ",
                " اضرب ", " اقسم ", " اطرح ", " اجمع ", " احسبلي ", " احسبلى ", " قولي ", " قوللي ",
                " حسبة ", " حسبه ", " حساب ",
                " عايز اعرف ", " عايز أعرف ", " تقريبا ", " تقريبًا ", " من فضلك ", " لو سمحت ",
                " لو ", " يبقي ", " يبقى ", " يعني "};
        for (int i = 0; i < drop.length; i++) s = s.replace(drop[i], " ");
        return s.trim().replaceAll("\\s+", " ");
    }

    /** A value, and whether it was written as a percentage («١٠ %»), which changes what a plus means. */
    private static final class Val {
        final BigDecimal v;
        final boolean pct;
        Val(BigDecimal v, boolean pct) { this.v = v; this.pct = pct; }
    }

    /** A recursive-descent reader over the cleaned sentence: + - , * / , ^ , parentheses, sqrt, %. */
    private static final class P {
        private final String s;
        private int i;
        P(String s) { this.s = s; }
        void ws() { while (i < s.length() && s.charAt(i) == ' ') i++; }
        boolean done() { return i >= s.length(); }

        Val expr() {
            Val v = term();
            while (true) {
                ws();
                if (i >= s.length() || (s.charAt(i) != '+' && s.charAt(i) != '-')) return v;
                char op = s.charAt(i++);
                Val r = term();
                // «٣٠٠ زايد ١٠ %» means ten percent of what is on the left, not ten
                BigDecimal rr = r.pct ? v.v.multiply(r.v).divide(HUNDRED, SCALE, RoundingMode.HALF_UP) : r.v;
                v = new Val(op == '+' ? v.v.add(rr) : v.v.subtract(rr), false);
            }
        }

        Val term() {
            Val v = unary();
            while (true) {
                ws();
                if (i >= s.length() || (s.charAt(i) != '*' && s.charAt(i) != '/')) return v;
                char op = s.charAt(i++);
                Val r = unary();
                BigDecimal a = v.pct ? v.v.divide(HUNDRED, SCALE, RoundingMode.HALF_UP) : v.v;
                BigDecimal b = r.pct ? r.v.divide(HUNDRED, SCALE, RoundingMode.HALF_UP) : r.v;
                if (op == '/') {
                    if (b.signum() == 0) throw new ArithmeticException("zero");
                    v = new Val(a.divide(b, SCALE, RoundingMode.HALF_UP), false);
                } else {
                    v = new Val(a.multiply(b), false);
                }
            }
        }

        Val unary() {
            ws();
            if (i < s.length() && s.charAt(i) == '-') { i++; Val v = unary(); return new Val(v.v.negate(), v.pct); }
            if (i < s.length() && s.charAt(i) == '+') { i++; return unary(); }
            return power();
        }

        Val power() {
            Val v = atom();
            ws();
            if (i < s.length() && s.charAt(i) == '^') {
                i++;
                Val e = unary();
                int n = e.v.intValueExact();          // an exponent that is not a whole number is refused
                if (n < 0 || n > 64) throw new IllegalArgumentException("exponent");
                BigDecimal out = BigDecimal.ONE;
                for (int k = 0; k < n; k++) out = out.multiply(v.v);
                return new Val(out, false);
            }
            return v;
        }

        Val atom() {
            ws();
            if (i >= s.length()) throw new IllegalArgumentException("end");
            char ch = s.charAt(i);
            if (ch == '(') {
                i++;
                Val v = expr();
                ws();
                if (i >= s.length() || s.charAt(i) != ')') throw new IllegalArgumentException("paren");
                i++;
                return v;
            }
            if (s.startsWith("sqrt", i)) {
                i += 4;
                Val v = atom();
                double d = v.v.doubleValue();
                if (d < 0) throw new ArithmeticException("negative root");
                return new Val(new BigDecimal(Math.sqrt(d), MathContext.DECIMAL64).setScale(SCALE, RoundingMode.HALF_UP), false);
            }
            int start = i;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
            if (start == i) throw new IllegalArgumentException("no number");
            BigDecimal n = new BigDecimal(s.substring(start, i));
            ws();
            if (i < s.length() && s.charAt(i) == '%') { i++; return new Val(n, true); }
            return new Val(n, false);
        }
    }

    private static final BigDecimal HUNDRED = new BigDecimal("100");
}
