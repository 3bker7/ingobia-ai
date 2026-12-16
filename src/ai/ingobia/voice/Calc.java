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

    /** Division keeps this many places; more is noise for a spoken answer. */
    static final int SCALE = 10;

    /** The answer as an exact decimal, or null when the sentence is not an arithmetic it can do. */
    public static BigDecimal value(String said) {
        if (said == null) return null;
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
        // «علي» is how the normaliser writes «على», and it was missing: «١ على ٨» and «٢٥٠٠ على ٥» were refused
        // while «٥٢ زايد ٣٨» passed (16 December)
        String[] quick = {"في ", "على ", "علي ", "زايد", "ناقص", "زائد", "ضرب", "قسم", "+", "-", "×", "÷"};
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
    public static String words(String said) {
        String s = NameSlot.norm(said);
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
        // percentages first, and «بالمية من» is a multiplication by a hundredth: «٢٠ بالمية من ٣٠٠»
        String[][] pct = {
                {" بالميه من ", " % * "}, {" في الميه من ", " % * "}, {" بالمية من ", " % * "},
                {" في المية من ", " % * "}, {" بالميه ", " % "}, {" في الميه ", " % "},
                {" بالمية ", " % "}, {" في المية ", " % "}, {" % من ", " % * "}, {" % ", " % "}
        };
        for (int i = 0; i < pct.length; i++) s = s.replace(pct[i][0], pct[i][1]);
        String[][] ops = {
                {" زايد ", " + "}, {" زياده ", " + "}, {" و ", " + "}, {" بالاضافه الي ", " + "}, {" جمع ", " + "},
                {" ناقص ", " - "}, {" ناقصه ", " - "}, {" سالب ", " - "}, {" طرح ", " - "},
                {" في ", " * "}, {" ضرب ", " * "}, {" مضروب في ", " * "}, {" × ", " * "},
                {" علي ", " / "}, {" تقسيم ", " / "}, {" مقسوم علي ", " / "}, {" ÷ ", " / "},
                {" قسمه ", " / "}, {" قسمة ", " / "},
                {" تربيع ", " ^ 2 "}, {" اس 2 ", " ^ 2 "}, {" ^ ", " ^ "},
                {" جذر ", " sqrt "}, {" الجذر التربيعي ", " sqrt "}
        };
        for (int i = 0; i < ops.length; i++) s = s.replace(ops[i][0], ops[i][1]);
        // the verb he opens with is not part of the sum, and neither is the softening around it: «اضرب ١٢ في ١٢» and
        // «عايز أعرف ١٥ في المية من ٤٠٠» were refused while the arithmetic was sitting in them (16 December)
        String[] drop = {" احسب ", " كام ", " يساوي ", " كم ", " الناتج ", " = ", " باين ", " ايه ",
                " اضرب ", " اقسم ", " اطرح ", " اجمع ", " احسبلي ", " احسبلى ", " قولي ", " قوللي ",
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
